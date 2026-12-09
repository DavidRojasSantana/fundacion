package com.fundacion.bean;

import com.fundacion.logica.AlmacenamientoPortadaServicio;
import com.fundacion.logica.CursoCtrl;
import com.fundacion.logica.ProgresoEvaluacionCtrl;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Modulo;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bean de navegacion del Estudiante: portada publica, catalogo, inscripcion y modulos (CU04, CU11, CU13).
 */
@RestController
@RequestMapping("/api/v1")
public class EstudianteCursoBean {

    private final CursoCtrl cursoCtrl;
    private final ProgresoEvaluacionCtrl progresoCtrl;
    private final AlmacenamientoPortadaServicio portadaServicio;

    public EstudianteCursoBean(CursoCtrl cursoCtrl,
                               ProgresoEvaluacionCtrl progresoCtrl,
                               AlmacenamientoPortadaServicio portadaServicio) {
        this.cursoCtrl = cursoCtrl;
        this.progresoCtrl = progresoCtrl;
        this.portadaServicio = portadaServicio;
    }

    @GetMapping("/cursos/portadas/{nombreArchivo}")
    public ResponseEntity<byte[]> obtenerPortada(@PathVariable String nombreArchivo) {
        byte[] bytes = portadaServicio.leerPortada(nombreArchivo);
        MediaType tipo = MediaType.IMAGE_JPEG;
        if (nombreArchivo.endsWith(".png")) {
            tipo = MediaType.IMAGE_PNG;
        } else if (nombreArchivo.endsWith(".webp")) {
            tipo = MediaType.parseMediaType("image/webp");
        }
        return ResponseEntity.ok().contentType(tipo).body(bytes);
    }

    @GetMapping("/cursos/catalogo")
    public ResponseEntity<List<CursoVistaDto.CursoDetalle>> listarCatalogo() {
        List<CursoVistaDto.CursoDetalle> catalogo = cursoCtrl.listarCatalogoPublicado().stream()
                .map(c -> CursoVistaDto.CursoDetalle.desdeEntidad(
                        c, cursoCtrl.obtenerNombreDocente(c.getDocenteId()), false))
                .toList();
        return ResponseEntity.ok(catalogo);
    }

    @GetMapping("/cursos/publico/{cursoId}")
    public ResponseEntity<CursoVistaDto.CursoDetalle> obtenerDetalleCursoPublico(@PathVariable Long cursoId) {
        Curso c = cursoCtrl.obtenerCursoPublicadoPorId(cursoId);
        return ResponseEntity.ok(
                CursoVistaDto.CursoDetalle.desdeEntidad(c, cursoCtrl.obtenerNombreDocente(c.getDocenteId()), false)
        );
    }

    @GetMapping("/estudiante/membresia")
    public ResponseEntity<Map<String, Object>> verVentanaMembresia(
            @AuthenticationPrincipal Estudiante estudiante) {
        Map<String, Object> ventana = new LinkedHashMap<>();
        ventana.put("nombreCompleto", estudiante.getNombreCompleto());
        ventana.put("correo", estudiante.getCorreo());
        ventana.put("tipoMembresia", estudiante.getTipoMembresia());
        ventana.put("esPremium", estudiante.esPremiumVigente());
        ventana.put("fechaFinPremium", estudiante.getFechaFinPremium());
        return ResponseEntity.ok(ventana);
    }

    @GetMapping("/estudiante/inscripciones")
    public ResponseEntity<List<CursoVistaDto.InscripcionDetalle>> listarMisInscripciones(
            @AuthenticationPrincipal Estudiante estudiante) {
        List<CursoVistaDto.InscripcionDetalle> res = cursoCtrl.listarInscripcionesDeEstudiante(estudiante)
                .stream()
                .map(CursoVistaDto.InscripcionDetalle::desdeEntidad)
                .toList();
        return ResponseEntity.ok(res);
    }

    @PostMapping("/estudiante/cursos/{cursoId}/inscribirse")
    public ResponseEntity<CursoVistaDto.InscripcionDetalle> inscribirse(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable Long cursoId) {
        Inscripcion ins = cursoCtrl.inscribirEstudiante(estudiante, cursoId);
        return ResponseEntity.ok(CursoVistaDto.InscripcionDetalle.desdeEntidad(ins));
    }

    @GetMapping("/estudiante/cursos/{cursoId}/aula")
    public ResponseEntity<Map<String, Object>> verAulaCurso(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable Long cursoId) {
        Curso curso = cursoCtrl.obtenerCursoPublicadoPorId(cursoId);
        Inscripcion ins = cursoCtrl.obtenerInscripcionEstudiante(estudiante, cursoId);
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("curso", CursoVistaDto.CursoDetalle.desdeEntidad(
                curso, cursoCtrl.obtenerNombreDocente(curso.getDocenteId()), false));
        datos.put("inscripcion", CursoVistaDto.InscripcionDetalle.desdeEntidad(ins));
        datos.put("tieneExamenFinal", progresoCtrl.cursoTieneExamenFinal(cursoId));
        return ResponseEntity.ok(datos);
    }

    @GetMapping("/estudiante/cursos/{cursoId}/modulos/{orden}")
    public ResponseEntity<CursoVistaDto.ModuloResumen> verModulo(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable Long cursoId,
            @PathVariable int orden) {
        Modulo mod = progresoCtrl.obtenerModuloSiDesbloqueado(estudiante, cursoId, orden);
        return ResponseEntity.ok(CursoVistaDto.ModuloResumen.desdeEntidad(mod, true));
    }

    @GetMapping("/estudiante/cursos/{cursoId}/modulos/{orden}/evaluacion")
    public ResponseEntity<EvaluacionVistaDto.EvaluacionParaResolver> verEvaluacionModulo(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable Long cursoId,
            @PathVariable int orden) {
        var eval = progresoCtrl.obtenerEvaluacionModuloEstudiante(estudiante, cursoId, orden);
        return ResponseEntity.ok(EvaluacionVistaDto.EvaluacionParaResolver.desdeEntidad(eval));
    }

    @PostMapping("/estudiante/cursos/{cursoId}/modulos/{orden}/evaluar")
    public ResponseEntity<ProgresoEvaluacionCtrl.ResultadoCalificacion> enviarRespuestasModulo(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable Long cursoId,
            @PathVariable int orden,
            @RequestBody Map<Long, List<Long>> respuestas) {
        return ResponseEntity.ok(
                progresoCtrl.presentarEvaluacionModulo(estudiante, cursoId, orden, respuestas)
        );
    }

    @GetMapping("/estudiante/cursos/{cursoId}/examen-final")
    public ResponseEntity<EvaluacionVistaDto.EvaluacionParaResolver> verExamenFinal(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable Long cursoId) {
        var examen = progresoCtrl.obtenerExamenFinalEstudiante(estudiante, cursoId);
        return ResponseEntity.ok(EvaluacionVistaDto.EvaluacionParaResolver.desdeEntidad(examen));
    }

    @PostMapping("/estudiante/cursos/{cursoId}/examen-final/evaluar")
    public ResponseEntity<ProgresoEvaluacionCtrl.ResultadoCalificacion> enviarExamenFinal(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable Long cursoId,
            @RequestBody Map<Long, List<Long>> respuestas) {
        return ResponseEntity.ok(
                progresoCtrl.presentarExamenFinal(estudiante, cursoId, respuestas)
        );
    }

    @GetMapping("/estudiante/cursos/{cursoId}/certificado-pdf")
    public ResponseEntity<byte[]> descargarCertificadoPdf(
            @AuthenticationPrincipal Estudiante estudiante,
            @PathVariable Long cursoId) {
        byte[] pdf = progresoCtrl.generarCertificadoPdfEstudiante(estudiante, cursoId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"certificado-curso-" + cursoId + ".pdf\"")
                .body(pdf);
    }
}
