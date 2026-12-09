package com.fundacion.bean;

import com.fundacion.logica.AlmacenamientoAdjuntoMensajeServicio;
import com.fundacion.logica.MensajeCtrl;
import com.fundacion.modelo.Usuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * Bean REST de mensajeria interna asincrona por curso con soporte de adjuntos (CU17 / HU17).
 */
@RestController
@RequestMapping("/api/v1/mensajes")
public class MensajeBean {

    private final MensajeCtrl mensajeCtrl;
    private final AlmacenamientoAdjuntoMensajeServicio adjuntoServicio;

    public MensajeBean(MensajeCtrl mensajeCtrl,
                       AlmacenamientoAdjuntoMensajeServicio adjuntoServicio) {
        this.mensajeCtrl = mensajeCtrl;
        this.adjuntoServicio = adjuntoServicio;
    }

    public record EnviarMensajeSolicitud(
            @NotNull Long cursoId,
            @NotNull Long destinatarioId,
            @NotBlank String asunto,
            @NotBlank String contenido,
            String adjuntoUrl
    ) {}

    @GetMapping("/contactos")
    public ResponseEntity<List<MensajeCtrl.ContactoMensajeria>> listarContactos(
            @AuthenticationPrincipal Usuario actual) {
        return ResponseEntity.ok(mensajeCtrl.listarContactosPermitidos(actual));
    }

    @PostMapping("/adjunto")
    public ResponseEntity<Map<String, String>> subirAdjunto(@RequestParam("archivo") MultipartFile archivo) {
        String url = adjuntoServicio.guardarAdjunto(archivo);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("adjuntoUrl", url));
    }

    @GetMapping("/adjuntos/{nombreArchivo}")
    public ResponseEntity<byte[]> verAdjunto(@PathVariable String nombreArchivo) {
        byte[] bytes = adjuntoServicio.leerAdjunto(nombreArchivo);
        MediaType tipo = MediaType.APPLICATION_PDF;
        if (nombreArchivo.endsWith(".jpg")) {
            tipo = MediaType.IMAGE_JPEG;
        } else if (nombreArchivo.endsWith(".png")) {
            tipo = MediaType.IMAGE_PNG;
        }
        return ResponseEntity.ok().contentType(tipo).body(bytes);
    }

    @PostMapping
    public ResponseEntity<MensajeCtrl.MensajeEnriquecido> enviarMensaje(
            @AuthenticationPrincipal Usuario remitente,
            @Valid @RequestBody EnviarMensajeSolicitud req) {
        var enviado = mensajeCtrl.enviarMensaje(
                remitente, req.cursoId(), req.destinatarioId(),
                req.asunto(), req.contenido(), req.adjuntoUrl()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(enviado);
    }

    @GetMapping("/curso/{cursoId}")
    public ResponseEntity<List<MensajeCtrl.MensajeEnriquecido>> listarHilosPorCurso(
            @AuthenticationPrincipal Usuario actual,
            @PathVariable Long cursoId) {
        return ResponseEntity.ok(mensajeCtrl.listarHilosYMarcarLeidos(cursoId, actual));
    }
}
