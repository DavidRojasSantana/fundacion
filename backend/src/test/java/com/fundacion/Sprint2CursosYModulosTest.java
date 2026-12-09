package com.fundacion;

import com.fundacion.logica.CursoCtrl;
import com.fundacion.modelo.ClaseVideoYouTube;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Modulo;
import com.fundacion.modelo.Superusuario;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.InscripcionDao;
import com.fundacion.persistencia.LogAuditoriaDao;
import com.fundacion.persistencia.UsuarioDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de las historias HU07..HU11 del Sprint 2.
 */
class Sprint2CursosYModulosTest {

    private CursoDao cursoDao;
    private InscripcionDao inscripcionDao;
    private CursoCtrl cursoCtrl;

    @BeforeEach
    void preparar() {
        cursoDao = Mockito.mock(CursoDao.class);
        inscripcionDao = Mockito.mock(InscripcionDao.class);
        UsuarioDao usuarioDao = Mockito.mock(UsuarioDao.class);
        LogAuditoriaDao auditoriaDao = Mockito.mock(LogAuditoriaDao.class);
        cursoCtrl = new CursoCtrl(cursoDao, inscripcionDao, usuarioDao, auditoriaDao);
    }

    @Test
    void docenteNoPuedeEliminarCursoConEstudiantesInscritos() throws Exception {
        Docente docente = new Docente("profe@fundacion.org", "hash", "Laura", "Soto", "Lenguaje");
        asignarId(docente, 5L);
        Curso curso = new Curso(5L, "Fonologia Infantil", "Contenido", "Fonoaudiologia", Curso.MODALIDAD_VIDEO);
        asignarId(curso, 40L);

        when(cursoDao.buscarPorId(40L)).thenReturn(Optional.of(curso));
        when(inscripcionDao.listarPorCurso(40L)).thenReturn(List.of(Mockito.mock(Inscripcion.class)));

        ExcepcionDominio ex = assertThrows(ExcepcionDominio.class,
                () -> cursoCtrl.eliminarCurso(docente, 40L));
        assertEquals("CURSO_CON_INSCRITOS", ex.getCodigoError());
    }

    @Test
    void superusuarioNoPuedePublicarCursoSinModulosPeroSiConModulos() throws Exception {
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Uno");
        asignarId(admin, 1L);
        Curso curso = new Curso(5L, "Curso Voz Saludable", "Contenido", "Salud", Curso.MODALIDAD_VIDEO);
        asignarId(curso, 55L);

        when(cursoDao.buscarPorId(55L)).thenReturn(Optional.of(curso));
        when(cursoDao.guardar(any())).thenAnswer(inv -> inv.getArgument(0));

        ExcepcionDominio ex = assertThrows(ExcepcionDominio.class,
                () -> cursoCtrl.clasificarYPublicar(admin, 55L, Curso.ACCESO_PREMIUM, Curso.ESTADO_PUBLICADO));
        assertEquals("CURSO_INCOMPLETO", ex.getCodigoError());

        Modulo m1 = new Modulo(1, "Intro", "Base",
                new ClaseVideoYouTube("https://youtu.be/dQw4w9WgXcQ", 12));
        asignarId(m1, 101L);
        curso.agregarModulo(m1);

        Curso publicado = cursoCtrl.clasificarYPublicar(admin, 55L, Curso.ACCESO_PREMIUM, Curso.ESTADO_PUBLICADO);
        assertTrue(publicado.estaPublicado());
        assertTrue(publicado.esPremium());
    }

    @Test
    void inscripcionEstudianteGeneralBloqueaPremiumYDesbloqueaModulo1EnGratuito() throws Exception {
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Uno");
        Estudiante general = new Estudiante("est@correo.com", "hash", "Pedro", "Marin");
        asignarId(general, 88L);
        general.marcarCorreoVerificado();

        Curso cursoGratis = new Curso(5L, "Curso Gratuito Habla", "Desc", "Habla", Curso.MODALIDAD_VIDEO);
        asignarId(cursoGratis, 70L);
        Modulo m1 = new Modulo(1, "M1", "D1", new ClaseVideoYouTube("https://youtu.be/dQw4w9WgXcQ", 10));
        Modulo m2 = new Modulo(2, "M2", "D2", new ClaseVideoYouTube("https://youtu.be/dQw4w9WgXcQ", 15));
        asignarId(m1, 1L);
        asignarId(m2, 2L);
        cursoGratis.agregarModulo(m1);
        cursoGratis.agregarModulo(m2);
        cursoGratis.cambiarEstadoPublicacion(Curso.ESTADO_PUBLICADO, admin);

        when(cursoDao.buscarPorId(70L)).thenReturn(Optional.of(cursoGratis));
        when(inscripcionDao.buscarPorEstudianteYCurso(88L, 70L)).thenReturn(Optional.empty());
        when(inscripcionDao.guardar(any())).thenAnswer(inv -> inv.getArgument(0));

        Inscripcion ins = cursoCtrl.inscribirEstudiante(general, 70L);
        assertTrue(ins.puedeAbrirModulo(1));
        assertFalse(ins.puedeAbrirModulo(2));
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
