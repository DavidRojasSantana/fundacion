package com.fundacion.bean;

import com.fundacion.logica.AlmacenamientoDocumentoIAServicio;
import com.fundacion.logica.ChatIACtrl;
import com.fundacion.modelo.ChatIA;
import com.fundacion.modelo.DocumentoIA;
import com.fundacion.modelo.Superusuario;
import com.fundacion.modelo.Usuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * Bean REST de asistentes IA/ML: administracion por Superusuario, configuracion hibrida Gemini
 * y conversacion interactiva para los usuarios (CU23..CU25).
 */
@RestController
@RequestMapping("/api/v1")
public class ChatIABean {

    private final ChatIACtrl chatIACtrl;
    private final AlmacenamientoDocumentoIAServicio documentoServicio;

    public ChatIABean(ChatIACtrl chatIACtrl,
                      AlmacenamientoDocumentoIAServicio documentoServicio) {
        this.chatIACtrl = chatIACtrl;
        this.documentoServicio = documentoServicio;
    }

    public record GuardarChatIAReq(
            @NotBlank String nombre,
            @NotBlank String especialidad,
            @NotBlank String descripcion,
            @NotBlank String tipoAcceso,
            @NotBlank String textoDisclaimer,
            boolean activo
    ) {}

    public record ConsultaIAReq(
            boolean aceptoDisclaimer,
            @NotBlank String rangoEdad,
            @NotBlank String areaConsulta,
            @NotBlank String sintomas,
            @NotBlank String tiempoEvolucion,
            String preguntaAdicional
    ) {}

    public record ConversarIAReq(
            boolean aceptoDisclaimer,
            @NotEmpty List<ChatIACtrl.MensajeChat> mensajes
    ) {}

    public record ConfigurarMotorIAReq(
            String geminiApiKey,
            String modeloGemini
    ) {}

    // --- Endpoints para Usuarios (Estudiantes, Docentes, Superusuario) ---
    @GetMapping("/chats-ia")
    public ResponseEntity<List<ChatIA>> listarChatsActivos() {
        return ResponseEntity.ok(chatIACtrl.listarChatsActivos());
    }

    @PostMapping("/chats-ia/{chatId}/conversar")
    public ResponseEntity<ChatIACtrl.RespuestaConversacionIA> conversarConAsistente(
            @AuthenticationPrincipal Usuario usuario,
            @PathVariable Long chatId,
            @Valid @RequestBody ConversarIAReq req) {
        return ResponseEntity.ok(chatIACtrl.conversarConAsistente(
                usuario, chatId, req.aceptoDisclaimer(), req.mensajes()
        ));
    }

    @PostMapping("/chats-ia/{chatId}/consultar")
    public ResponseEntity<ChatIACtrl.RespuestaOrientacionIA> consultarAsistente(
            @AuthenticationPrincipal Usuario usuario,
            @PathVariable Long chatId,
            @Valid @RequestBody ConsultaIAReq req) {
        return ResponseEntity.ok(chatIACtrl.solicitarOrientacion(
                usuario, chatId, req.aceptoDisclaimer(),
                req.rangoEdad(), req.areaConsulta(), req.sintomas(),
                req.tiempoEvolucion(), req.preguntaAdicional()
        ));
    }

    // --- Endpoints exclusivos para Superusuario (ROLE_SUPERADMIN en SecurityConfig) ---
    @GetMapping("/superadmin/chats-ia/motor")
    public ResponseEntity<ChatIACtrl.EstadoMotorIA> obtenerEstadoMotor(@AuthenticationPrincipal Superusuario admin) {
        return ResponseEntity.ok(chatIACtrl.obtenerEstadoMotorIa(admin));
    }

    @PutMapping("/superadmin/chats-ia/motor")
    public ResponseEntity<ChatIACtrl.EstadoMotorIA> configurarMotor(
            @AuthenticationPrincipal Superusuario admin,
            @RequestBody ConfigurarMotorIAReq req) {
        return ResponseEntity.ok(chatIACtrl.guardarConfiguracionMotorIa(
                admin, req.geminiApiKey(), req.modeloGemini()
        ));
    }

    @GetMapping("/superadmin/chats-ia")
    public ResponseEntity<List<ChatIA>> listarTodosAdmin(@AuthenticationPrincipal Superusuario admin) {
        return ResponseEntity.ok(chatIACtrl.listarTodosSuperadmin(admin));
    }

    @PostMapping("/superadmin/chats-ia")
    public ResponseEntity<ChatIA> crearChat(
            @AuthenticationPrincipal Superusuario admin,
            @Valid @RequestBody GuardarChatIAReq req) {
        ChatIA creado = chatIACtrl.crearChat(
                admin, req.nombre(), req.especialidad(),
                req.descripcion(), req.tipoAcceso(), req.textoDisclaimer()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @PutMapping("/superadmin/chats-ia/{chatId}")
    public ResponseEntity<ChatIA> editarChat(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long chatId,
            @Valid @RequestBody GuardarChatIAReq req) {
        return ResponseEntity.ok(chatIACtrl.editarChat(
                admin, chatId, req.nombre(), req.especialidad(),
                req.descripcion(), req.tipoAcceso(), req.textoDisclaimer(), req.activo()
        ));
    }

    @DeleteMapping("/superadmin/chats-ia/{chatId}")
    public ResponseEntity<Map<String, String>> eliminarChat(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long chatId) {
        chatIACtrl.eliminarChat(admin, chatId);
        return ResponseEntity.ok(Map.of("mensaje", "Chat de IA eliminado correctamente"));
    }

    @GetMapping("/superadmin/chats-ia/{chatId}/documentos")
    public ResponseEntity<List<DocumentoIA>> listarDocumentos(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long chatId) {
        return ResponseEntity.ok(chatIACtrl.listarDocumentosChat(admin, chatId));
    }

    @PostMapping("/superadmin/chats-ia/{chatId}/documentos")
    public ResponseEntity<DocumentoIA> subirEIndexarDocumento(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long chatId,
            @RequestParam("archivo") MultipartFile archivo) {
        var guardado = documentoServicio.guardarDocumento(archivo);
        DocumentoIA indexado = chatIACtrl.registrarEIndexarDocumento(admin, chatId, guardado);
        return ResponseEntity.status(HttpStatus.CREATED).body(indexado);
    }

    @DeleteMapping("/superadmin/chats-ia/{chatId}/documentos/{documentoId}")
    public ResponseEntity<Map<String, String>> eliminarDocumento(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long chatId,
            @PathVariable Long documentoId) {
        chatIACtrl.eliminarDocumentoChat(admin, chatId, documentoId);
        return ResponseEntity.ok(Map.of("mensaje", "Documento eliminado correctamente del asistente"));
    }

    @PostMapping("/superadmin/chats-ia/{chatId}/reindexar")
    public ResponseEntity<List<DocumentoIA>> reindexarDocumentacion(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long chatId) {
        return ResponseEntity.ok(chatIACtrl.reindexarTodosLosDocumentos(admin, chatId));
    }
}
