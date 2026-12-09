package com.fundacion.bean;

import com.fundacion.logica.AlmacenamientoComprobanteServicio;
import com.fundacion.logica.DonacionCtrl;
import com.fundacion.modelo.Donacion;
import com.fundacion.modelo.Estudiante;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bean REST de donaciones mensuales (monto fijo + adicional voluntario), comprobantes y webhooks (CU14, CU15).
 */
@RestController
@RequestMapping("/api/v1/donaciones")
public class DonacionBean {

    private final DonacionCtrl donacionCtrl;
    private final AlmacenamientoComprobanteServicio comprobanteServicio;

    public DonacionBean(DonacionCtrl donacionCtrl,
                        AlmacenamientoComprobanteServicio comprobanteServicio) {
        this.donacionCtrl = donacionCtrl;
        this.comprobanteServicio = comprobanteServicio;
    }

    public record DonarOnlineReq(
            @Min(0) double montoAdicional,
            @NotBlank String nombreDonante,
            @NotBlank String tipoDocumento,
            @NotBlank String numeroDocumento,
            @NotBlank @Email String correoRecibo
    ) {}

    public record DonarManualReq(
            @Min(0) double montoAdicional,
            @NotBlank String nombreDonante,
            @NotBlank String tipoDocumento,
            @NotBlank String numeroDocumento,
            @NotBlank @Email String correoRecibo,
            @NotBlank String referenciaBanco,
            @NotNull LocalDate fechaPagoManual,
            @NotBlank String comprobanteUrl
    ) {}

    public record ConfirmarSandboxReq(boolean aprobar) {}

    @GetMapping("/parametros")
    public ResponseEntity<Map<String, Object>> obtenerParametros() {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("montoFijoBase", donacionCtrl.obtenerMontoFijoBaseActual());
        res.put("moneda", "USD");
        res.put("vigenciaDias", Estudiante.DURACION_PREMIUM_DIAS);
        return ResponseEntity.ok(res);
    }

    @GetMapping("/mis-donaciones")
    public ResponseEntity<Page<DonacionVistaDto>> listarMiHistorial(
            @AuthenticationPrincipal Estudiante estudiante,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "10") int tamano) {
        Page<DonacionVistaDto> historial = donacionCtrl
                .listarMisDonacionesPaginadas(estudiante, pagina, tamano)
                .map(d -> DonacionVistaDto.desdeEntidad(d, estudiante.getCorreo()));
        return ResponseEntity.ok(historial);
    }

    @GetMapping("/{donacionId}/recibo-pdf")
    public ResponseEntity<byte[]> descargarReciboPdf(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable Long donacionId) {
        byte[] pdf = donacionCtrl.generarReciboPdfEstudiante(estudiante, donacionId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"recibo-donacion-" + donacionId + ".pdf\"")
                .body(pdf);
    }

    @PostMapping("/online")
    public ResponseEntity<Map<String, Object>> iniciarDonacionOnline(
            @AuthenticationPrincipal Estudiante estudiante,
            @Valid @RequestBody DonarOnlineReq req) {
        var res = donacionCtrl.iniciarDonacionOnline(
                estudiante, req.montoAdicional(),
                req.nombreDonante(), req.tipoDocumento(), req.numeroDocumento(), req.correoRecibo()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "donacion", DonacionVistaDto.desdeEntidad(res.donacion(), estudiante.getCorreo()),
                "urlCheckout", res.urlCheckout()
        ));
    }

    @PostMapping("/comprobante")
    public ResponseEntity<Map<String, String>> subirComprobante(@RequestParam("archivo") MultipartFile archivo) {
        String url = comprobanteServicio.guardarComprobante(archivo);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("comprobanteUrl", url));
    }

    @PostMapping("/manual")
    public ResponseEntity<DonacionVistaDto> registrarDonacionManual(
            @AuthenticationPrincipal Estudiante estudiante,
            @Valid @RequestBody DonarManualReq req) {
        Donacion creada = donacionCtrl.registrarDonacionTransferenciaManual(
                estudiante, req.montoAdicional(),
                req.nombreDonante(), req.tipoDocumento(), req.numeroDocumento(), req.correoRecibo(),
                req.referenciaBanco(), req.fechaPagoManual(), req.comprobanteUrl()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(DonacionVistaDto.desdeEntidad(creada, estudiante.getCorreo()));
    }

    @GetMapping("/referencia/{referencia}")
    public ResponseEntity<DonacionVistaDto> obtenerPorReferencia(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable String referencia) {
        Donacion d = donacionCtrl.obtenerDonacionEstudiantePorReferencia(estudiante, referencia);
        return ResponseEntity.ok(DonacionVistaDto.desdeEntidad(d, estudiante.getCorreo()));
    }

    @PostMapping("/referencia/{referencia}/confirmar-sandbox")
    public ResponseEntity<DonacionVistaDto> confirmarEnCheckoutSandbox(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable String referencia,
            @RequestBody ConfirmarSandboxReq req) {
        Donacion procesada = donacionCtrl.simularResultadoCheckoutEstudiante(estudiante, referencia, req.aprobar());
        return ResponseEntity.ok(DonacionVistaDto.desdeEntidad(procesada, estudiante.getCorreo()));
    }

    @PostMapping("/webhook")
    public ResponseEntity<Map<String, String>> recibirWebhook(
            @RequestParam String referencia,
            @RequestParam(defaultValue = "APPROVED") String estado,
            @RequestBody String payload,
            @RequestHeader(name = "X-Webhook-Signature", required = false) String firma) {
        donacionCtrl.confirmarPagoWebhook(referencia, estado, payload, firma);
        return ResponseEntity.ok(Map.of("estado", "PROCESADO"));
    }
}
