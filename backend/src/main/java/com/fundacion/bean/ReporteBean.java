package com.fundacion.bean;

import com.fundacion.logica.ReporteCtrl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

/**
 * Bean de reportes administrativos exclusivo para Superusuario (CU27 / HU27).
 * Protegido por SecurityConfig: /api/v1/reportes/** requiere rol SUPERADMIN.
 */
@RestController
@RequestMapping("/api/v1/reportes")
public class ReporteBean {

    private final ReporteCtrl reporteCtrl;

    public ReporteBean(ReporteCtrl reporteCtrl) {
        this.reporteCtrl = reporteCtrl;
    }

    @GetMapping("/resumen")
    public ResponseEntity<Map<String, Object>> consultarMetricas() {
        return ResponseEntity.ok(reporteCtrl.obtenerResumenGeneral());
    }

    @GetMapping("/{tipo}/csv")
    public ResponseEntity<byte[]> exportarCsv(@PathVariable String tipo) {
        byte[] csv = reporteCtrl.exportarCsv(tipo);
        String nombre = "reporte-" + tipo.toLowerCase() + "-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
