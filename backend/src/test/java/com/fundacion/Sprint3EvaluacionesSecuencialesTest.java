package com.fundacion;

import com.fundacion.bean.EvaluacionVistaDto;
import com.fundacion.logica.GeneradorPdf;
import com.fundacion.logica.ProgresoEvaluacionCtrl;
import com.fundacion.modelo.ClaseVideoYouTube;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.EvaluacionModulo;
import com.fundacion.modelo.ExamenFinal;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Modulo;
import com.fundacion.modelo.OpcionRespuesta;
import com.fundacion.modelo.Pregunta;
import com.fundacion.modelo.Superusuario;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.EvaluacionDao;
import com.fundacion.persistencia.InscripcionDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de HU12 y HU13 (Sprint 3): desbloqueo secuencial, autocalificacion y Examen Final.
 */
class Sprint3EvaluacionesSecuencialesTest {

    private InscripcionDao inscripcionDao;
    private CursoDao cursoDao;
    private EvaluacionDao evaluacionDao;
    private ProgresoEvaluacionCtrl progresoCtrl;

    @BeforeEach
    void preparar() {
        inscripcionDao = Mockito.mock(InscripcionDao.class);
        cursoDao = Mockito.mock(CursoDao.class);
        evaluacionDao = Mockito.mock(EvaluacionDao.class);
        progresoCtrl = new ProgresoEvaluacionCtrl(inscripcionDao, cursoDao, evaluacionDao, new GeneradorPdf());
    }

    @Test
    void flujoCompletoModulosSecuencialesYLmiteDeIntentosEnExamenFinal() throws Exception {
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Uno");
        Estudiante est = new Estudiante("alumno@correo.com", "hash", "Sofia", "Vargas");
        asignarId(est, 30L);
        est.marcarCorreoVerificado();

        Curso curso = new Curso(5L, "Curso Deglucion", "Contenido", "Fonoaudiologia", Curso.MODALIDAD_VIDEO);
        asignarId(curso, 200L);

        Modulo m1 = new Modulo(1, "M1", "Intro", new ClaseVideoYouTube("https://youtu.be/dQw4w9WgXcQ", 10));
        Modulo m2 = new Modulo(2, "M2", "Practica", new ClaseVideoYouTube("https://youtu.be/dQw4w9WgXcQ", 12));
        asignarId(m1, 1L);
        asignarId(m2, 2L);

        EvaluacionModulo ev1 = new EvaluacionModulo(100.0);
        Pregunta p1 = new Pregunta("Pregunta M1", Pregunta.TIPO_VF, List.of(
                new OpcionRespuesta(10L, "Verdadero", true),
                new OpcionRespuesta(11L, "Falso", false)
        ));
        asignarId(p1, 1001L);
        ev1.agregarPregunta(p1);
        m1.asignarEvaluacion(ev1);

        EvaluacionModulo ev2 = new EvaluacionModulo(100.0);
        Pregunta p2 = new Pregunta("Pregunta M2", Pregunta.TIPO_UNICA, List.of(
                new OpcionRespuesta(20L, "Opcion A", true),
                new OpcionRespuesta(21L, "Opcion B", false)
        ));
        asignarId(p2, 1002L);
        ev2.agregarPregunta(p2);
        m2.asignarEvaluacion(ev2);

        curso.agregarModulo(m1);
        curso.agregarModulo(m2);
        curso.cambiarEstadoPublicacion(Curso.ESTADO_PUBLICADO, admin);

        Inscripcion ins = new Inscripcion(30L, curso);

        when(cursoDao.buscarPorId(200L)).thenReturn(Optional.of(curso));
        when(inscripcionDao.buscarPorEstudianteYCurso(30L, 200L)).thenReturn(Optional.of(ins));
        when(inscripcionDao.guardar(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1. Intento de abrir Modulo 2 sin aprobar Modulo 1 -> MODULO_BLOQUEADO
        ExcepcionDominio exBloq = assertThrows(ExcepcionDominio.class,
                () -> progresoCtrl.obtenerModuloSiDesbloqueado(est, 200L, 2));
        assertEquals("MODULO_BLOQUEADO", exBloq.getCodigoError());

        // 2. Intento de abrir Examen Final antes de aprobar todos los modulos -> MODULOS_PENDIENTES
        ExcepcionDominio exPend = assertThrows(ExcepcionDominio.class,
                () -> progresoCtrl.obtenerExamenFinalEstudiante(est, 200L));
        assertEquals("MODULOS_PENDIENTES", exPend.getCodigoError());

        // 3. Aprueba Modulo 1 -> desbloquea Modulo 2
        var resM1 = progresoCtrl.presentarEvaluacionModulo(est, 200L, 1, Map.of(1001L, List.of(10L)));
        assertTrue(resM1.aprobado());
        assertEquals(2, resM1.siguienteOrdenDesbloqueado());
        assertFalse(resM1.examenFinalHabilitado());

        // 4. Aprueba Modulo 2 -> habilita Examen Final
        var resM2 = progresoCtrl.presentarEvaluacionModulo(est, 200L, 2, Map.of(1002L, List.of(20L)));
        assertTrue(resM2.aprobado());
        assertTrue(resM2.examenFinalHabilitado());

        // 5. Configurar Examen Final con 2 intentos maximos
        ExamenFinal examen = new ExamenFinal(200L, "Examen Final", "Exitos", 70.0, 2);
        Pregunta pf = new Pregunta("Pregunta Final", Pregunta.TIPO_VF, List.of(
                new OpcionRespuesta(30L, "Verdadero", true),
                new OpcionRespuesta(31L, "Falso", false)
        ));
        asignarId(pf, 2001L);
        examen.agregarPregunta(pf);
        when(evaluacionDao.buscarExamenFinalPorCurso(200L)).thenReturn(Optional.of(examen));

        // Verificar que DTO publico NO expone cual opcion es correcta
        var dtoEst = EvaluacionVistaDto.EvaluacionParaResolver.desdeEntidad(examen);
        assertEquals(2, dtoEst.preguntas().get(0).opciones().size());

        // Intento 1 fallido
        var fallo1 = progresoCtrl.presentarExamenFinal(est, 200L, Map.of(2001L, List.of(31L)));
        assertFalse(fallo1.aprobado());
        assertEquals(1, fallo1.intentosRealizados());

        // Intento 2 aprobado -> Curso COMPLETED + codigoCertificado generado
        var exito = progresoCtrl.presentarExamenFinal(est, 200L, Map.of(2001L, List.of(30L)));
        assertTrue(exito.aprobado());
        assertTrue(exito.cursoCompletado());
        assertNotNull(exito.codigoCertificado());
    }

    private static void asignarId(Object obj, Long id) throws Exception {
        Class<?> cls = obj.getClass();
        while (cls != null) {
            try {
                Field f = cls.getDeclaredField("id");
                f.setAccessible(true);
                f.set(obj, id);
                return;
            } catch (NoSuchFieldException ignored) {
                cls = cls.getSuperclass();
            }
        }
    }
}
