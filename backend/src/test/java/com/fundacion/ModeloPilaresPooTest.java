package com.fundacion;

import com.fundacion.modelo.ClaseEnVivo;
import com.fundacion.modelo.ClaseVideoYouTube;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Donacion;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.EvaluacionModulo;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Modulo;
import com.fundacion.modelo.OpcionRespuesta;
import com.fundacion.modelo.Pregunta;
import com.fundacion.modelo.Superusuario;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas unitarias de los 4 pilares POO e invariantes de negocio (Sprint 0).
 */
class ModeloPilaresPooTest {

    @Test
    void soloSuperusuarioPuedeClasificarCursoGratuitoOPremium() {
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Uno");
        Docente docente = new Docente("profe@fundacion.org", "hash", "Ana", "Gomez", "Fonoaudiologia");
        Curso curso = new Curso(10L, "Curso Inicial Lenguaje", "Descripcion valida", "Salud", Curso.MODALIDAD_VIDEO);

        // Docente NO puede cambiar el tipo de acceso (RQ10)
        assertThrows(ExcepcionDominio.class,
                () -> curso.asignarTipoAcceso(Curso.ACCESO_PREMIUM, docente));

        // Superusuario SI puede clasificarlo
        admin.clasificarCurso(curso, Curso.ACCESO_PREMIUM);
        assertTrue(curso.esPremium());
    }

    @Test
    void polimorfismoDeAccesoACursoSegunMembresiaEstudiante() throws Exception {
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Uno");
        Curso cursoPremium = new Curso(10L, "Taller Avanzado Voz", "Descripcion", "Fonoaudiologia", Curso.MODALIDAD_VIDEO);
        cursoPremium.agregarModulo(new Modulo(1, "Intro", "Base",
                new ClaseVideoYouTube("https://www.youtube.com/watch?v=dQw4w9WgXcQ", 15)));
        cursoPremium.asignarTipoAcceso(Curso.ACCESO_PREMIUM, admin);
        cursoPremium.cambiarEstadoPublicacion(Curso.ESTADO_PUBLICADO, admin);

        Estudiante est = new Estudiante("alumno@correo.com", "hash", "Luis", "Perez");
        est.marcarCorreoVerificado();

        // Como Estudiante General no puede acceder a curso Premium
        assertFalse(est.puedeAccederCurso(cursoPremium));

        // Al activar Premium por 30 dias ya tiene acceso
        est.activarPremium(Estudiante.DURACION_PREMIUM_DIAS);
        assertTrue(est.puedeAccederCurso(cursoPremium));
    }

    @Test
    void bloqueoSecuencialEstrictoDeModulosYAutocalificacion() throws Exception {
        Curso curso = new Curso(10L, "Curso 3 Modulos", "Descripcion", "Educacion", Curso.MODALIDAD_MIXTO);
        setId(curso, 100L);

        Modulo m1 = new Modulo(1, "Modulo 1", "Intro",
                new ClaseVideoYouTube("https://youtu.be/dQw4w9WgXcQ", 10));
        Modulo m2 = new Modulo(2, "Modulo 2", "Sesion Meet",
                new ClaseEnVivo(ClaseEnVivo.PLATAFORMA_MEET, "https://meet.google.com/abc-defg-hij",
                        LocalDateTime.now().plusDays(2), "America/Bogota", 60));
        setId(m1, 1L);
        setId(m2, 2L);
        curso.agregarModulo(m1);
        curso.agregarModulo(m2);

        Inscripcion inscripcion = new Inscripcion(50L, curso);
        assertTrue(inscripcion.puedeAbrirModulo(1));
        assertFalse(inscripcion.puedeAbrirModulo(2));

        // Evaluacion autocalificable del Modulo 1
        EvaluacionModulo eval1 = new EvaluacionModulo(100.0);
        Pregunta p1 = new Pregunta("¿El lenguaje receptivo precede al expresivo?", Pregunta.TIPO_VF, List.of(
                new OpcionRespuesta(11L, "Verdadero", true),
                new OpcionRespuesta(12L, "Falso", false)
        ));
        setId(p1, 500L);
        eval1.agregarPregunta(p1);

        double nota = eval1.calificar(Map.of(500L, List.of(11L)));
        assertEquals(100.0, nota);
        assertTrue(eval1.desbloqueaSiguiente(nota));

        inscripcion.getProgresoModulos().get(0).registrarResultado(nota, true);
        inscripcion.desbloquearSiguiente(1);
        assertTrue(inscripcion.puedeAbrirModulo(2));
    }

    @Test
    void donacionCalculaMontoFijoMasAdicionalYRechazaNegativos() {
        Donacion donacion = new Donacion(
                7L, 25.00, 10.50, "PASARELA",
                "Maria Lopez", "CC", "123456789", "maria@correo.com"
        );
        assertEquals(35.50, donacion.getMontoTotal());

        assertThrows(ExcepcionDominio.class, () -> new Donacion(
                7L, 25.00, -5.00, "PASARELA",
                "Maria Lopez", "CC", "123456789", "maria@correo.com"
        ));
    }

    private static void setId(Object entidad, Long id) throws Exception {
        Class<?> actual = entidad.getClass();
        while (actual != null) {
            try {
                Field f = actual.getDeclaredField("id");
                f.setAccessible(true);
                f.set(entidad, id);
                return;
            } catch (NoSuchFieldException ignored) {
                actual = actual.getSuperclass();
            }
        }
    }
}
