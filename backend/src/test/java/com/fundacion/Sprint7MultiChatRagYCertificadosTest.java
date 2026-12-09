package com.fundacion;

import com.fundacion.logica.ChatIACtrl;
import com.fundacion.logica.GeneradorPdf;
import com.fundacion.logica.ProgresoEvaluacionCtrl;
import com.fundacion.modelo.ChatIA;
import com.fundacion.modelo.ClaseVideoYouTube;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.DocumentoIA;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Modulo;
import com.fundacion.modelo.Superusuario;
import com.fundacion.persistencia.ChatIADao;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.DocumentoIADao;
import com.fundacion.persistencia.EvaluacionDao;
import com.fundacion.persistencia.InscripcionDao;
import com.fundacion.persistencia.LogAuditoriaDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de Sprint 7 (HU23, HU25 RAG, HU26):
 * certificados PDF al completar cursos, validacion de formatos DocumentoIA
 * y administracion / control de acceso multi-chat IA por el Superusuario.
 */
class Sprint7MultiChatRagYCertificadosTest {

    private InscripcionDao inscripcionDao;
    private CursoDao cursoDao;
    private EvaluacionDao evaluacionDao;
    private ProgresoEvaluacionCtrl progresoCtrl;

    private ChatIADao chatIADao;
    private DocumentoIADao documentoIADao;
    private LogAuditoriaDao auditoriaDao;
    private ChatIACtrl chatIACtrl;

    @BeforeEach
    void preparar() {
        inscripcionDao = Mockito.mock(InscripcionDao.class);
        cursoDao = Mockito.mock(CursoDao.class);
        evaluacionDao = Mockito.mock(EvaluacionDao.class);
        progresoCtrl = new ProgresoEvaluacionCtrl(inscripcionDao, cursoDao, evaluacionDao, new GeneradorPdf());

        chatIADao = Mockito.mock(ChatIADao.class);
        documentoIADao = Mockito.mock(DocumentoIADao.class);
        auditoriaDao = Mockito.mock(LogAuditoriaDao.class);
        chatIACtrl = new ChatIACtrl(chatIADao, documentoIADao, auditoriaDao, "http://127.0.0.1:59999");
    }

    @Test
    void certificadoPdfBloqueaCursosIncompletosYGeneraPdfValidoAlCompletar() throws Exception {
        Estudiante est = new Estudiante("est@fundacion.org", "hash", "Lucia", "Gomez");
        asignarId(est, 15L);
        est.marcarCorreoVerificado();

        Curso curso = new Curso(5L, "Estimulacion Temprana del Lenguaje", "Desc", "Fonoaudiologia", Curso.MODALIDAD_VIDEO);
        asignarId(curso, 90L);
        Modulo mod1 = new Modulo(1, "Modulo 1", "Intro", new ClaseVideoYouTube("https://youtu.be/dQw4w9WgXcQ", 15));
        asignarId(mod1, 901L);
        curso.agregarModulo(mod1);

        Inscripcion ins = new Inscripcion(15L, curso);
        when(cursoDao.buscarPorId(90L)).thenReturn(Optional.of(curso));
        when(inscripcionDao.buscarPorEstudianteYCurso(15L, 90L)).thenReturn(Optional.of(ins));

        // Curso aun en progreso -> CERTIFICADO_NO_DISPONIBLE
        ExcepcionDominio ex = assertThrows(ExcepcionDominio.class,
                () -> progresoCtrl.generarCertificadoPdfEstudiante(est, 90L));
        assertEquals("CERTIFICADO_NO_DISPONIBLE", ex.getCodigoError());

        // Aprueba modulo 1 y examen final -> estado COMPLETED con codigo de verificacion
        ins.getProgresoModulos().get(0).registrarResultado(95.0, true);
        ins.registrarIntentoExamen(92.0, true);

        byte[] pdf = progresoCtrl.generarCertificadoPdfEstudiante(est, 90L);
        String textoPdf = new String(pdf, StandardCharsets.ISO_8859_1);
        assertTrue(textoPdf.startsWith("%PDF-1.4\n"));
        assertTrue(textoPdf.contains("CERTIFICADO OFICIAL DE APROBACION"));
        assertTrue(textoPdf.contains("Lucia Gomez"));
        assertTrue(textoPdf.contains(ins.getCodigoCertificado()));
    }

    @Test
    void documentoIaSoloAceptaPdfDocxTxtCsvYRechazaEjecutables() {
        ExcepcionDominio rechazo = assertThrows(ExcepcionDominio.class,
                () -> new DocumentoIA(1L, "malware.exe", "EXE", "/tmp/malware.exe"));
        assertEquals("FORMATO_NO_SOPORTADO", rechazo.getCodigoError());

        DocumentoIA docPdf = new DocumentoIA(1L, "guia_fonoaudiologia.pdf", "pdf", "/data/ia/guia.pdf");
        assertEquals("PDF", docPdf.getFormato());
        assertEquals(DocumentoIA.ESTADO_PENDIENTE, docPdf.getEstadoIndexacion());
        docPdf.marcarIndexado(14);
        assertEquals(DocumentoIA.ESTADO_INDEXADO, docPdf.getEstadoIndexacion());
        assertEquals(14, docPdf.getFragmentosGenerados());
    }

    @Test
    void chatIaExigeDisclaimerYValidaAccesoGratuitoVsPremium() throws Exception {
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Principal");
        asignarId(admin, 1L);

        when(chatIADao.guardar(any())).thenAnswer(inv -> {
            ChatIA c = inv.getArgument(0);
            if (c.getId() == null) {
                asignarId(c, 50L);
            }
            return c;
        });

        ChatIA chat = chatIACtrl.crearChat(
                admin,
                "Asistente Psicopedagogia",
                "Psicologia",
                "Orientacion preventiva",
                Curso.ACCESO_PREMIUM,
                "AVISO: No reemplaza valoracion profesional."
        );
        when(chatIADao.buscarPorId(50L)).thenReturn(Optional.of(chat));

        Estudiante estGeneral = new Estudiante("alumna@correo.com", "hash", "Paula", "Diaz");
        asignarId(estGeneral, 33L);
        estGeneral.marcarCorreoVerificado();

        // 1. Sin aceptar disclaimer -> DISCLAIMER_REQUERIDO
        ExcepcionDominio sinDisclaimer = assertThrows(ExcepcionDominio.class, () ->
                chatIACtrl.solicitarOrientacion(estGeneral, 50L, false, "3-5 años", "Atencion", "Inquietud", "2 meses", null));
        assertEquals("DISCLAIMER_REQUERIDO", sinDisclaimer.getCodigoError());

        // 2. Estudiante General intentando usar chat PREMIUM -> REQUIERE_PREMIUM
        ExcepcionDominio sinPremium = assertThrows(ExcepcionDominio.class, () ->
                chatIACtrl.solicitarOrientacion(estGeneral, 50L, true, "3-5 años", "Atencion", "Inquietud", "2 meses", null));
        assertEquals("REQUIERE_PREMIUM", sinPremium.getCodigoError());

        // 3. Superusuario cambia chat a GRATUITO -> Estudiante General recibe orientacion con respaldo resiliente
        chatIACtrl.editarChat(admin, 50L, chat.getNombre(), chat.getEspecialidad(),
                chat.getDescripcion(), Curso.ACCESO_GRATUITO, chat.getTextoDisclaimer(), true);

        var respuesta = chatIACtrl.solicitarOrientacion(
                estGeneral, 50L, true, "3-5 años", "Atencion", "Dificultad para concentrarse", "2 meses", null);
        assertEquals("AVISO: No reemplaza valoracion profesional.", respuesta.disclaimer());
        assertEquals("SIN_DOCUMENTOS_RAG", respuesta.nivelPrioridad());
        assertEquals(0, respuesta.fragmentosConsultados());
        assertTrue(respuesta.orientacion().contains("Psicologia"));

        // 4. En modo conversacional (conversarConAsistente), sin documentos RAG tampoco inventa respuestas
        var convSinDocs = chatIACtrl.conversarConAsistente(
                estGeneral, 50L, true,
                java.util.List.of(new ChatIACtrl.MensajeChat("user", "Noto ansiedad o cambios de ánimo")));
        assertEquals("SIN_DOCUMENTOS_RAG", convSinDocs.motorConversacional());
        assertEquals(0, convSinDocs.fragmentosConsultados());
        assertTrue(convSinDocs.sugerencias().isEmpty());
        assertTrue(convSinDocs.respuesta().contains("0 documentos indexados"));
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
