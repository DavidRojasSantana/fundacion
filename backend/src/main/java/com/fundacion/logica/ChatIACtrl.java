package com.fundacion.logica;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fundacion.modelo.ChatIA;
import com.fundacion.modelo.ConfiguracionSistema;
import com.fundacion.modelo.DocumentoIA;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.LogAuditoria;
import com.fundacion.modelo.Superusuario;
import com.fundacion.modelo.Usuario;
import com.fundacion.persistencia.ChatIADao;
import com.fundacion.persistencia.ConfiguracionSistemaDao;
import com.fundacion.persistencia.DocumentoIADao;
import com.fundacion.persistencia.LogAuditoriaDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Controlador de logica para gestion multi-chat IA por el Superusuario,
 * indexacion documental RAG (pgvector), triaje ML (RandomForest) y
 * conversacion hibrida (Gemini API + motor conversacional local de respaldo).
 */
@Service
public class ChatIACtrl {

    private static final Logger log = LoggerFactory.getLogger(ChatIACtrl.class);

    private final ChatIADao chatIADao;
    private final DocumentoIADao documentoIADao;
    private final LogAuditoriaDao auditoriaDao;
    private final ConfiguracionSistemaDao configuracionDao;
    private final String geminiApiKeyEnv;
    private final String geminiModelEnv;
    private final RestClient clienteIa;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public record RespuestaOrientacionIA(
            String nivelPrioridad,
            int fragmentosConsultados,
            String orientacion,
            String disclaimer
    ) {}

    public record MensajeChat(
            String rol,
            String contenido
    ) {}

    public record RespuestaConversacionIA(
            String respuesta,
            String nivelPrioridad,
            String areaDetectada,
            String rangoEdadDetectado,
            String tiempoDetectado,
            int fragmentosConsultados,
            List<String> fuentesResumen,
            List<String> sugerencias,
            String motorConversacional,
            String disclaimer
    ) {}

    public record EstadoMotorIA(
            boolean tieneApiKey,
            String apiKeyEnmascarada,
            String modeloGemini,
            String fuenteConfiguracion
    ) {}

    /** Constructor de compatibilidad para pruebas unitarias aisladas. */
    public ChatIACtrl(ChatIADao chatIADao,
                      DocumentoIADao documentoIADao,
                      LogAuditoriaDao auditoriaDao,
                      String urlServicioIa) {
        this(chatIADao, documentoIADao, auditoriaDao, null, urlServicioIa, "", "gemini-2.5-flash");
    }

    @Autowired
    public ChatIACtrl(ChatIADao chatIADao,
                      DocumentoIADao documentoIADao,
                      LogAuditoriaDao auditoriaDao,
                      ConfiguracionSistemaDao configuracionDao,
                      @Value("${APP_AI_SERVICE_URL:http://ai-service:8000}") String urlServicioIa,
                      @Value("${APP_GEMINI_API_KEY:}") String geminiApiKeyEnv,
                      @Value("${APP_GEMINI_MODEL:gemini-2.5-flash}") String geminiModelEnv) {
        this.chatIADao = chatIADao;
        this.documentoIADao = documentoIADao;
        this.auditoriaDao = auditoriaDao;
        this.configuracionDao = configuracionDao;
        this.geminiApiKeyEnv = geminiApiKeyEnv == null ? "" : geminiApiKeyEnv.trim();
        this.geminiModelEnv = (geminiModelEnv == null || geminiModelEnv.isBlank())
                ? "gemini-2.5-flash" : geminiModelEnv.trim();

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(60_000);
        this.clienteIa = RestClient.builder()
                .baseUrl(urlServicioIa)
                .requestFactory(factory)
                .build();
    }

    @Transactional(readOnly = true)
    public EstadoMotorIA obtenerEstadoMotorIa(Superusuario admin) {
        validarSuperadmin(admin);
        String keyBd = obtenerValorConfig(ConfiguracionSistema.CLAVE_GEMINI_API_KEY);
        String modeloBd = obtenerValorConfig(ConfiguracionSistema.CLAVE_GEMINI_MODEL);
        String modeloEfectivo = !modeloBd.isBlank() ? modeloBd : geminiModelEnv;

        if (!keyBd.isBlank()) {
            return new EstadoMotorIA(true, enmascararClave(keyBd), modeloEfectivo, "PANEL_SUPERADMIN");
        }
        if (!geminiApiKeyEnv.isBlank()) {
            return new EstadoMotorIA(true, enmascararClave(geminiApiKeyEnv), modeloEfectivo, "ARCHIVO_ENV");
        }
        return new EstadoMotorIA(false, "", modeloEfectivo, "RESPALDO_LOCAL");
    }

    @Transactional
    public EstadoMotorIA guardarConfiguracionMotorIa(Superusuario admin, String nuevaApiKey, String modeloGemini) {
        validarSuperadmin(admin);
        if (configuracionDao == null) {
            throw new ExcepcionDominio("CONFIG_NO_DISPONIBLE", "Repositorio de configuracion no inicializado");
        }
        String modeloLimpio = (modeloGemini == null || modeloGemini.isBlank())
                ? "gemini-2.5-flash" : modeloGemini.trim();
        guardarOActualizarConfig(ConfiguracionSistema.CLAVE_GEMINI_MODEL, modeloLimpio, admin);

        if (nuevaApiKey != null) {
            String keyLimpia = nuevaApiKey.trim();
            if (keyLimpia.isEmpty()) {
                configuracionDao.eliminarPorId(ConfiguracionSistema.CLAVE_GEMINI_API_KEY);
                auditoriaDao.guardar(new LogAuditoria(
                        admin.getId(), "LIMPIAR_GEMINI_API_KEY", "ConfiguracionSistema", "Modo respaldo local activo"));
            } else {
                guardarOActualizarConfig(ConfiguracionSistema.CLAVE_GEMINI_API_KEY, keyLimpia, admin);
                auditoriaDao.guardar(new LogAuditoria(
                        admin.getId(), "CONFIGURAR_GEMINI_API_KEY", "ConfiguracionSistema",
                        "Modelo=" + modeloLimpio + " | Key=" + enmascararClave(keyLimpia)));
            }
        }
        return obtenerEstadoMotorIa(admin);
    }

    @Transactional(readOnly = true)
    public List<ChatIA> listarTodosSuperadmin(Superusuario admin) {
        validarSuperadmin(admin);
        return enriquecerConteoDocumentos(chatIADao.listarTodos());
    }

    @Transactional(readOnly = true)
    public List<ChatIA> listarChatsActivos() {
        return enriquecerConteoDocumentos(chatIADao.listarActivos());
    }

    @Transactional
    public ChatIA crearChat(Superusuario admin, String nombre, String especialidad,
                            String descripcion, String tipoAcceso, String textoDisclaimer) {
        validarSuperadmin(admin);
        ChatIA nuevo = new ChatIA(nombre, especialidad, descripcion, tipoAcceso, textoDisclaimer, admin);
        ChatIA guardado = chatIADao.guardar(nuevo);
        guardado.setDocumentosIndexados(0L);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "CREAR_CHAT_IA", "ChatIA:" + guardado.getId(), guardado.getNombre()));
        return guardado;
    }

    @Transactional
    public ChatIA editarChat(Superusuario admin, Long chatId, String nombre, String especialidad,
                             String descripcion, String tipoAcceso, String textoDisclaimer, boolean activo) {
        validarSuperadmin(admin);
        ChatIA chat = chatIADao.buscarPorId(chatId)
                .orElseThrow(() -> new ExcepcionDominio("CHAT_NO_ENCONTRADO", "El chat de IA no existe"));
        chat.actualizarConfiguracion(nombre, especialidad, descripcion, tipoAcceso, textoDisclaimer, activo, admin);
        ChatIA guardado = chatIADao.guardar(chat);
        enriquecerConteoDocumentos(guardado);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "EDITAR_CHAT_IA", "ChatIA:" + chatId, tipoAcceso + " / activo=" + activo));
        return guardado;
    }

    @Transactional
    public void eliminarChat(Superusuario admin, Long chatId) {
        validarSuperadmin(admin);
        if (chatIADao.buscarPorId(chatId).isEmpty()) {
            throw new ExcepcionDominio("CHAT_NO_ENCONTRADO", "El chat de IA no existe");
        }
        chatIADao.eliminarPorId(chatId);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "ELIMINAR_CHAT_IA", "ChatIA:" + chatId, "Eliminado por Superusuario"));
    }

    @Transactional(readOnly = true)
    public List<DocumentoIA> listarDocumentosChat(Superusuario admin, Long chatId) {
        validarSuperadmin(admin);
        return documentoIADao.findByChatIaIdOrderByIdDesc(chatId);
    }

    public DocumentoIA registrarEIndexarDocumento(
            Superusuario admin, Long chatId, AlmacenamientoDocumentoIAServicio.ArchivoGuardadoIA archivo) {
        validarSuperadmin(admin);
        if (chatIADao.buscarPorId(chatId).isEmpty()) {
            throw new ExcepcionDominio("CHAT_NO_ENCONTRADO", "El chat de IA no existe");
        }
        DocumentoIA doc = documentoIADao.guardar(new DocumentoIA(
                chatId, archivo.nombreOriginal(), archivo.formato(), archivo.rutaAbsoluta()
        ));
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "CARGAR_DOCUMENTO_IA", "DocumentoIA:" + doc.getId(), archivo.nombreOriginal()));
        invocarIndexacionEnPython(doc);
        return documentoIADao.buscarPorId(doc.getId()).orElse(doc);
    }

    @Transactional
    public void eliminarDocumentoChat(Superusuario admin, Long chatId, Long documentoId) {
        validarSuperadmin(admin);
        DocumentoIA doc = documentoIADao.buscarPorId(documentoId)
                .orElseThrow(() -> new ExcepcionDominio("DOCUMENTO_NO_ENCONTRADO", "El documento de IA no existe"));
        if (!doc.getChatIaId().equals(chatId)) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El documento no pertenece al asistente indicado");
        }
        try {
            if (doc.getRutaArchivo() != null && !doc.getRutaArchivo().isBlank()) {
                Files.deleteIfExists(Path.of(doc.getRutaArchivo()));
            }
        } catch (Exception ex) {
            log.warn("No se pudo eliminar el archivo fisico {}: {}", doc.getRutaArchivo(), ex.getMessage());
        }
        documentoIADao.eliminarPorId(documentoId);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "ELIMINAR_DOCUMENTO_IA", "DocumentoIA:" + documentoId, doc.getNombreArchivo()));
    }

    public List<DocumentoIA> reindexarTodosLosDocumentos(Superusuario admin, Long chatId) {
        validarSuperadmin(admin);
        List<DocumentoIA> docs = documentoIADao.findByChatIaIdOrderByIdDesc(chatId);
        for (DocumentoIA d : docs) {
            invocarIndexacionEnPython(d);
        }
        return documentoIADao.findByChatIaIdOrderByIdDesc(chatId);
    }

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public RespuestaConversacionIA conversarConAsistente(
            Usuario usuario, Long chatId, boolean aceptoDisclaimer, List<MensajeChat> mensajes) {
        if (!aceptoDisclaimer) {
            throw new ExcepcionDominio("DISCLAIMER_REQUERIDO",
                    "Debe aceptar el aviso informativo antes de iniciar la conversacion");
        }
        if (mensajes == null || mensajes.isEmpty()) {
            throw new ExcepcionDominio("MENSAJE_VACIO", "Escriba un mensaje o pregunta para el asistente");
        }

        ChatIA chat = chatIADao.buscarPorId(chatId)
                .orElseThrow(() -> new ExcepcionDominio("CHAT_NO_ENCONTRADO", "El asistente solicitado no existe"));
        if (!chat.permiteAcceso(usuario)) {
            throw new ExcepcionDominio("REQUIERE_PREMIUM",
                    "Este asistente es exclusivo para usuarios Premium");
        }

        long docsIndexados = documentoIADao.countByChatIaIdAndEstadoIndexacion(
                chat.getId(), DocumentoIA.ESTADO_INDEXADO);
        if (docsIndexados == 0L) {
            return new RespuestaConversacionIA(
                    "Este asistente (" + chat.getNombre() + " · " + chat.getEspecialidad()
                            + ") aún no tiene documentos cargados en su base de conocimiento RAG (0 documentos indexados).\n\n"
                            + "Cada asistente responde únicamente con su propia documentación verificada. "
                            + "Carga al menos un archivo PDF, DOCX, TXT o CSV en Superadmin → 6. Chats IA & RAG para habilitar sus respuestas.",
                    null,
                    null,
                    null,
                    null,
                    0,
                    List.of(),
                    List.of(),
                    "SIN_DOCUMENTOS_RAG",
                    chat.getTextoDisclaimer()
            );
        }

        String keyBd = obtenerValorConfig(ConfiguracionSistema.CLAVE_GEMINI_API_KEY);
        String modeloBd = obtenerValorConfig(ConfiguracionSistema.CLAVE_GEMINI_MODEL);
        String apiKeyEfectiva = !keyBd.isBlank() ? keyBd : geminiApiKeyEnv;
        String modeloEfectivo = !modeloBd.isBlank() ? modeloBd : geminiModelEnv;

        List<Map<String, String>> historialPayload = new ArrayList<>();
        for (MensajeChat m : mensajes) {
            if (m != null && m.contenido() != null && !m.contenido().isBlank()) {
                String rolNorm = "assistant".equalsIgnoreCase(m.rol()) ? "assistant" : "user";
                historialPayload.add(Map.of("rol", rolNorm, "contenido", m.contenido().trim()));
            }
        }
        if (historialPayload.isEmpty()) {
            throw new ExcepcionDominio("MENSAJE_VACIO", "Escriba un mensaje valido");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("chatIaId", chat.getId());
        payload.put("nombreChat", chat.getNombre());
        payload.put("especialidad", chat.getEspecialidad());
        payload.put("descripcionChat", chat.getDescripcion());
        payload.put("mensajes", historialPayload);
        payload.put("disclaimer", chat.getTextoDisclaimer());
        payload.put("geminiApiKey", apiKeyEfectiva);
        payload.put("geminiModel", modeloEfectivo);

        try {
            byte[] cuerpoJson = objectMapper.writeValueAsBytes(payload);
            Map<String, Object> res = clienteIa.post()
                    .uri("/internal/rag/conversar")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpoJson)
                    .retrieve()
                    .body(Map.class);

            if (res == null) {
                throw new ExcepcionDominio("IA_SIN_RESPUESTA", "El asistente no devolvio respuesta");
            }

            List<String> fuentes = convertirListaTexto(res.get("fuentesResumen"));
            List<String> sugerencias = convertirListaTexto(res.get("sugerencias"));

            return new RespuestaConversacionIA(
                    String.valueOf(res.getOrDefault("respuesta", "")),
                    res.get("nivelPrioridad") != null ? String.valueOf(res.get("nivelPrioridad")) : null,
                    res.get("areaDetectada") != null ? String.valueOf(res.get("areaDetectada")) : null,
                    res.get("rangoEdadDetectado") != null ? String.valueOf(res.get("rangoEdadDetectado")) : null,
                    res.get("tiempoDetectado") != null ? String.valueOf(res.get("tiempoDetectado")) : null,
                    ((Number) res.getOrDefault("fragmentosConsultados", 0)).intValue(),
                    fuentes,
                    sugerencias,
                    String.valueOf(res.getOrDefault("motorConversacional", "MOTOR_GUIADO_LOCAL")),
                    chat.getTextoDisclaimer()
            );
        } catch (ExcepcionDominio ed) {
            throw ed;
        } catch (Exception ex) {
            log.warn("Respaldo conversacional Java activado ({})", ex.getMessage());
            return new RespuestaConversacionIA(
                    "Entiendo tu consulta sobre " + chat.getEspecialidad()
                            + ". Para orientarte paso a paso, ¿podrías contarme la edad de la persona y desde hace cuánto tiempo notas esta situación?",
                    null,
                    null,
                    null,
                    null,
                    0,
                    List.of(),
                    List.of("Tiene entre 3 y 5 años", "Lo noto hace más de 6 meses", "¿Qué ejercicios puedo hacer en casa?"),
                    "RESPALDO_JAVA",
                    chat.getTextoDisclaimer()
            );
        }
    }

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public RespuestaOrientacionIA solicitarOrientacion(
            Usuario usuario, Long chatId, boolean aceptoDisclaimer,
            String rangoEdad, String areaConsulta, String sintomas,
            String tiempoEvolucion, String preguntaAdicional) {

        if (!aceptoDisclaimer) {
            throw new ExcepcionDominio("DISCLAIMER_REQUERIDO",
                    "Debe aceptar el aviso informativo antes de utilizar el asistente");
        }
        if (rangoEdad == null || rangoEdad.isBlank()
                || areaConsulta == null || areaConsulta.isBlank()
                || sintomas == null || sintomas.isBlank()
                || tiempoEvolucion == null || tiempoEvolucion.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS",
                    "Complete el rango de edad, area de consulta, sintomas y tiempo de evolucion");
        }

        ChatIA chat = chatIADao.buscarPorId(chatId)
                .orElseThrow(() -> new ExcepcionDominio("CHAT_NO_ENCONTRADO", "El asistente solicitado no existe"));
        if (!chat.permiteAcceso(usuario)) {
            throw new ExcepcionDominio("REQUIERE_PREMIUM",
                    "Este asistente es exclusivo para usuarios Premium");
        }

        long docsIndexados = documentoIADao.countByChatIaIdAndEstadoIndexacion(
                chat.getId(), DocumentoIA.ESTADO_INDEXADO);
        if (docsIndexados == 0L) {
            return new RespuestaOrientacionIA(
                    "SIN_DOCUMENTOS_RAG",
                    0,
                    "Este asistente (" + chat.getNombre() + " · " + chat.getEspecialidad()
                            + ") aún no tiene documentos cargados en su base de conocimiento RAG (0 documentos indexados). "
                            + "Carga al menos un archivo PDF, DOCX, TXT o CSV en Superadmin → 6. Chats IA & RAG para habilitar sus respuestas.",
                    chat.getTextoDisclaimer()
            );
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("chatIaId", chat.getId());
        payload.put("especialidad", chat.getEspecialidad());
        payload.put("rangoEdad", rangoEdad.trim());
        payload.put("areaConsulta", areaConsulta.trim());
        payload.put("sintomas", sintomas.trim());
        payload.put("tiempoEvolucion", tiempoEvolucion.trim());
        payload.put("preguntaAdicional", preguntaAdicional);
        payload.put("disclaimer", chat.getTextoDisclaimer());

        try {
            byte[] cuerpoJson = objectMapper.writeValueAsBytes(payload);
            Map<String, Object> res = clienteIa.post()
                    .uri("/internal/rag/consultar")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpoJson)
                    .retrieve()
                    .body(Map.class);

            if (res == null) {
                throw new ExcepcionDominio("IA_SIN_RESPUESTA",
                        "El asistente no esta disponible en este momento, intente nuevamente mas tarde");
            }
            return new RespuestaOrientacionIA(
                    String.valueOf(res.getOrDefault("nivelPrioridad", "Orientación preventiva")),
                    ((Number) res.getOrDefault("fragmentosConsultados", 0)).intValue(),
                    String.valueOf(res.getOrDefault("orientacion", "")),
                    chat.getTextoDisclaimer()
            );
        } catch (ExcepcionDominio ed) {
            throw ed;
        } catch (Exception ex) {
            log.warn("Microservicio Python IA no alcanzable ({}), aplicando orientacion local de respaldo", ex.getMessage());
            String respRespaldo = "Orientación preliminar informativa (" + chat.getEspecialidad() + " - "
                    + areaConsulta + "): Se recomienda observar la evolución (" + tiempoEvolucion
                    + ") y programar valoración presencial con un especialista de la fundación.";
            return new RespuestaOrientacionIA(
                    "Recomendable agendar valoración profesional",
                    0,
                    respRespaldo,
                    chat.getTextoDisclaimer()
            );
        }
    }

    private void invocarIndexacionEnPython(DocumentoIA doc) {
        try {
            Map<String, Object> req = Map.of(
                    "chatIaId", doc.getChatIaId(),
                    "documentoId", doc.getId(),
                    "rutaArchivo", doc.getRutaArchivo(),
                    "formato", doc.getFormato()
            );
            byte[] cuerpoJson = objectMapper.writeValueAsBytes(req);
            clienteIa.post()
                    .uri("/internal/rag/indexar")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpoJson)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Indexacion diferida o error al contactar ai-service para doc {}: {}",
                    doc.getId(), ex.getMessage());
            doc.marcarError("Pendiente de conexion con microservicio Python IA: " + ex.getMessage());
            documentoIADao.guardar(doc);
        }
    }

    private String obtenerValorConfig(String clave) {
        if (configuracionDao == null) {
            return "";
        }
        return configuracionDao.buscarPorId(clave)
                .map(ConfiguracionSistema::getValor)
                .map(String::trim)
                .orElse("");
    }

    private void guardarOActualizarConfig(String clave, String valor, Superusuario admin) {
        var existente = configuracionDao.buscarPorId(clave);
        if (existente.isPresent()) {
            ConfiguracionSistema cfg = existente.get();
            cfg.actualizarValor(valor, admin);
            configuracionDao.guardar(cfg);
        } else {
            configuracionDao.guardar(new ConfiguracionSistema(clave, valor, admin.getId()));
        }
    }

    private static String enmascararClave(String key) {
        if (key == null || key.length() < 8) {
            return "****";
        }
        return key.substring(0, 4) + "..." + key.substring(key.length() - 4);
    }

    private static List<String> convertirListaTexto(Object raw) {
        if (raw instanceof List<?> lista) {
            return lista.stream()
                    .filter(item -> item != null && !String.valueOf(item).isBlank())
                    .map(String::valueOf)
                    .toList();
        }
        return List.of();
    }

    private List<ChatIA> enriquecerConteoDocumentos(List<ChatIA> chats) {
        if (chats == null) {
            return List.of();
        }
        for (ChatIA chat : chats) {
            enriquecerConteoDocumentos(chat);
        }
        return chats;
    }

    private void enriquecerConteoDocumentos(ChatIA chat) {
        if (chat == null || chat.getId() == null || documentoIADao == null) {
            return;
        }
        long conteo = documentoIADao.countByChatIaIdAndEstadoIndexacion(
                chat.getId(), DocumentoIA.ESTADO_INDEXADO);
        chat.setDocumentosIndexados(conteo);
    }

    private void validarSuperadmin(Superusuario admin) {
        if (admin == null || !admin.estaActivo()) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Operacion exclusiva del Superusuario activo");
        }
    }
}
