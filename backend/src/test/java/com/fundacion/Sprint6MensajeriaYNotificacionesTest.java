package com.fundacion;

import com.fundacion.logica.INotificable;
import com.fundacion.logica.MensajeCtrl;
import com.fundacion.logica.RecordatoriosProgramadosCtrl;
import com.fundacion.modelo.ClaseEnVivo;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Mensaje;
import com.fundacion.modelo.Modulo;
import com.fundacion.modelo.Superusuario;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.InscripcionDao;
import com.fundacion.persistencia.MensajeDao;
import com.fundacion.persistencia.UsuarioDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de Sprint 6 (Cierre Fase 2 - HU17, HU20, HU21):
 * mensajeria asincrona validada por curso y recordatorios automaticos por correo.
 */
class Sprint6MensajeriaYNotificacionesTest {

    private MensajeDao mensajeDao;
    private CursoDao cursoDao;
    private InscripcionDao inscripcionDao;
    private UsuarioDao usuarioDao;
    private INotificable notificador;
    private MensajeCtrl mensajeCtrl;
    private RecordatoriosProgramadosCtrl recordatoriosCtrl;

    @BeforeEach
    void preparar() {
        mensajeDao = Mockito.mock(MensajeDao.class);
        cursoDao = Mockito.mock(CursoDao.class);
        inscripcionDao = Mockito.mock(InscripcionDao.class);
        usuarioDao = Mockito.mock(UsuarioDao.class);
        notificador = Mockito.mock(INotificable.class);
        mensajeCtrl = new MensajeCtrl(mensajeDao, cursoDao, inscripcionDao, usuarioDao, notificador);
        recordatoriosCtrl = new RecordatoriosProgramadosCtrl(usuarioDao, cursoDao, inscripcionDao, notificador);
    }

    @Test
    void estudianteSoloEnviaMensajesSiEstaInscritoYSeMarcaLeidoAlConsultar() throws Exception {
        Docente doc = new Docente("profe@fundacion.org", "hash", "Carlos", "Velez", "Habla");
        asignarId(doc, 10L);
        Estudiante est = new Estudiante("est@correo.com", "hash", "Elena", "Mora");
        asignarId(est, 20L);
        est.marcarCorreoVerificado();

        Curso curso = new Curso(10L, "Curso Habla Fluida", "Desc", "Habla", Curso.MODALIDAD_VIDEO);
        asignarId(curso, 300L);

        when(cursoDao.buscarPorId(300L)).thenReturn(Optional.of(curso));
        when(usuarioDao.buscarPorId(10L)).thenReturn(Optional.of(doc));
        when(usuarioDao.buscarPorId(20L)).thenReturn(Optional.of(est));
        when(inscripcionDao.buscarPorEstudianteYCurso(20L, 300L)).thenReturn(Optional.empty());

        // Sin inscripcion -> NO_INSCRITO
        ExcepcionDominio ex = assertThrows(ExcepcionDominio.class,
                () -> mensajeCtrl.enviarMensaje(est, 300L, 10L, "Duda", "Contenido", null));
        assertEquals("NO_INSCRITO", ex.getCodigoError());

        // Con inscripcion -> envia, guarda y dispara correo
        when(inscripcionDao.buscarPorEstudianteYCurso(20L, 300L))
                .thenReturn(Optional.of(Mockito.mock(Inscripcion.class)));
        when(mensajeDao.guardar(any())).thenAnswer(inv -> {
            Mensaje m = inv.getArgument(0);
            asignarId(m, 901L);
            return m;
        });

        var enviado = mensajeCtrl.enviarMensaje(est, 300L, 10L, "Duda M1", "Texto consulta", null);
        assertEquals("Duda M1", enviado.asunto());
        verify(notificador).enviarCorreo(any(), any(), any());

        // Cuando el docente consulta el hilo, el mensaje se marca como Leido
        Mensaje recibido = new Mensaje(300L, 20L, 10L, "Duda M1", "Texto consulta", null);
        asignarId(recibido, 901L);
        when(mensajeDao.listarPorCursoYUsuario(300L, 10L)).thenReturn(List.of(recibido));

        var hilos = mensajeCtrl.listarHilosYMarcarLeidos(300L, doc);
        assertTrue(hilos.get(0).leido());
    }

    @Test
    void recordatorioAutomaticoDeClaseEnVivoProximaEnviaCorreoAInscritos() throws Exception {
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Uno");
        Estudiante est = new Estudiante("alumno@correo.com", "hash", "Mario", "Rios");
        asignarId(est, 77L);
        est.marcarCorreoVerificado();

        Curso curso = new Curso(10L, "Taller Zoom Voz", "Desc", "Voz", Curso.MODALIDAD_VIVO);
        asignarId(curso, 400L);
        Modulo modVivo = new Modulo(1, "Sesion 1", "En vivo",
                new ClaseEnVivo(ClaseEnVivo.PLATAFORMA_ZOOM, "https://zoom.us/j/987654321",
                        LocalDateTime.now().plusHours(6), "America/Bogota", 60));
        asignarId(modVivo, 401L);
        curso.agregarModulo(modVivo);
        curso.cambiarEstadoPublicacion(Curso.ESTADO_PUBLICADO, admin);

        Inscripcion ins = new Inscripcion(77L, curso);
        when(cursoDao.listarPublicados()).thenReturn(List.of(curso));
        when(inscripcionDao.listarPorCurso(400L)).thenReturn(List.of(ins));
        when(usuarioDao.buscarPorId(77L)).thenReturn(Optional.of(est));

        int totalEnviados = recordatoriosCtrl.enviarRecordatoriosClasesEnVivo24h();
        assertEquals(1, totalEnviados);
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
