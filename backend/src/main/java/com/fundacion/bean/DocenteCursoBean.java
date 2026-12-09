package com.fundacion.bean;

import com.fundacion.logica.AlmacenamientoPortadaServicio;
import com.fundacion.logica.CursoCtrl;
import com.fundacion.logica.ProgresoEvaluacionCtrl;
import com.fundacion.modelo.ClaseEnVivo;
import com.fundacion.modelo.ClaseVideoYouTube;
import com.fundacion.modelo.ContenidoModulo;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.EvaluacionModulo;
import com.fundacion.modelo.ExamenFinal;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Modulo;
import com.fundacion.modelo.Pregunta;
import com.fundacion.modelo.Usuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Endpoints REST para Docentes (y Superusuario): CRUD de cursos propios, subida de portada y modulos (CU07..CU09).
 */
@RestController
@RequestMapping("/api/v1/docente/cursos")
public class DocenteCursoBean {

    private final CursoCtrl cursoCtrl;
    private final AlmacenamientoPortadaServicio portadaServicio;
    private final ProgresoEvaluacionCtrl progresoCtrl;

    public DocenteCursoBean(CursoCtrl cursoCtrl,
                            AlmacenamientoPortadaServicio portadaServicio,
                            ProgresoEvaluacionCtrl progresoCtrl) {
        this.cursoCtrl = cursoCtrl;
        this.portadaServicio = portadaServicio;
        this.progresoCtrl = progresoCtrl;
    }

    public record GuardarCursoReq(
            @NotBlank String titulo,
            @NotBlank String descripcion,
            @NotBlank String categoria,
            @NotBlank String modalidad,
            String portadaUrl
    ) {}

    public record GuardarModuloReq(
            @Min(1) int numeroOrden,
            @NotBlank String titulo,
            @NotBlank String descripcion,
            @NotBlank String tipoClase,
            Integer duracionMinutos,
            String urlYoutube,
            String plataforma,
            String enlaceReunion,
            LocalDateTime fechaHoraInicio,
            String zonaHoraria
    ) {
        public ContenidoModulo construirContenido() {
            if ("YOUTUBE".equalsIgnoreCase(tipoClase)) {
                return new ClaseVideoYouTube(urlYoutube, duracionMinutos);
            }
            if ("LIVE_MEETING".equalsIgnoreCase(tipoClase)) {
                return new ClaseEnVivo(plataforma, enlaceReunion, fechaHoraInicio, zonaHoraria, duracionMinutos);
            }
            throw new ExcepcionDominio("TIPO_CLASE_INVALIDO", "El tipo de clase debe ser YOUTUBE o LIVE_MEETING");
        }
    }

    @GetMapping
    public ResponseEntity<List<CursoVistaDto.CursoDetalle>> listarMisCursos(
            @AuthenticationPrincipal Usuario actor) {
        List<CursoVistaDto.CursoDetalle> respuesta = cursoCtrl.listarCursosPropios(actor).stream()
                .map(c -> CursoVistaDto.CursoDetalle.desdeEntidad(c, actor.getNombreCompleto(), true))
                .toList();
        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/{cursoId}")
    public ResponseEntity<CursoVistaDto.CursoDetalle> obtenerCurso(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId) {
        Curso c = cursoCtrl.obtenerCursoParaGestion(actor, cursoId);
        String docenteNombre = cursoCtrl.obtenerNombreDocente(c.getDocenteId());
        return ResponseEntity.ok(CursoVistaDto.CursoDetalle.desdeEntidad(c, docenteNombre, true));
    }

    @PostMapping("/portada")
    public ResponseEntity<Map<String, String>> subirPortada(@RequestParam("archivo") MultipartFile archivo) {
        String url = portadaServicio.guardarPortada(archivo);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("portadaUrl", url));
    }

    @PostMapping
    public ResponseEntity<CursoVistaDto.CursoDetalle> crearCurso(
            @AuthenticationPrincipal Usuario actor,
            @Valid @RequestBody GuardarCursoReq req) {
        Curso creado = cursoCtrl.crearCurso(
                actor, req.titulo(), req.descripcion(), req.categoria(), req.modalidad(), req.portadaUrl()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(CursoVistaDto.CursoDetalle.desdeEntidad(creado, actor.getNombreCompleto(), true));
    }

    @PutMapping("/{cursoId}")
    public ResponseEntity<CursoVistaDto.CursoDetalle> editarCurso(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId,
            @Valid @RequestBody GuardarCursoReq req) {
        Curso editado = cursoCtrl.editarCurso(
                actor, cursoId, req.titulo(), req.descripcion(), req.categoria(), req.modalidad(), req.portadaUrl()
        );
        String docenteNombre = cursoCtrl.obtenerNombreDocente(editado.getDocenteId());
        return ResponseEntity.ok(CursoVistaDto.CursoDetalle.desdeEntidad(editado, docenteNombre, true));
    }

    @DeleteMapping("/{cursoId}")
    public ResponseEntity<Map<String, String>> eliminarCurso(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId) {
        cursoCtrl.eliminarCurso(actor, cursoId);
        return ResponseEntity.ok(Map.of("mensaje", "Curso eliminado correctamente"));
    }

    @PostMapping("/{cursoId}/modulos")
    public ResponseEntity<CursoVistaDto.CursoDetalle> guardarModulo(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId,
            @Valid @RequestBody GuardarModuloReq req) {
        Modulo nuevo = new Modulo(req.numeroOrden(), req.titulo(), req.descripcion(), req.construirContenido());
        Curso actualizado = cursoCtrl.agregarModulo(actor, cursoId, nuevo);
        String docenteNombre = cursoCtrl.obtenerNombreDocente(actualizado.getDocenteId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(CursoVistaDto.CursoDetalle.desdeEntidad(actualizado, docenteNombre, true));
    }

    @PutMapping("/{cursoId}/modulos/{moduloId}")
    public ResponseEntity<CursoVistaDto.CursoDetalle> editarModulo(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId,
            @PathVariable Long moduloId,
            @Valid @RequestBody GuardarModuloReq req) {
        Curso actualizado = cursoCtrl.editarModulo(
                actor, cursoId, moduloId,
                req.numeroOrden(), req.titulo(), req.descripcion(), req.construirContenido()
        );
        String docenteNombre = cursoCtrl.obtenerNombreDocente(actualizado.getDocenteId());
        return ResponseEntity.ok(CursoVistaDto.CursoDetalle.desdeEntidad(actualizado, docenteNombre, true));
    }

    @DeleteMapping("/{cursoId}/modulos/{moduloId}")
    public ResponseEntity<CursoVistaDto.CursoDetalle> eliminarModulo(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId,
            @PathVariable Long moduloId) {
        Curso actualizado = cursoCtrl.eliminarModulo(actor, cursoId, moduloId);
        String docenteNombre = cursoCtrl.obtenerNombreDocente(actualizado.getDocenteId());
        return ResponseEntity.ok(CursoVistaDto.CursoDetalle.desdeEntidad(actualizado, docenteNombre, true));
    }

    @GetMapping("/{cursoId}/modulos/{moduloId}/evaluacion")
    public ResponseEntity<EvaluacionVistaDto.EvaluacionGestion> obtenerEvaluacionModulo(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId,
            @PathVariable Long moduloId) {
        return progresoCtrl.obtenerEvaluacionModuloGestion(actor, cursoId, moduloId)
                .map(EvaluacionVistaDto.EvaluacionGestion::desdeEntidad)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/{cursoId}/modulos/{moduloId}/evaluacion")
    public ResponseEntity<EvaluacionVistaDto.EvaluacionGestion> configurarEvaluacionModulo(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId,
            @PathVariable Long moduloId,
            @Valid @RequestBody EvaluacionVistaDto.GuardarEvaluacionModuloReq req) {
        List<Pregunta> preguntas = req.preguntas().stream()
                .map(EvaluacionVistaDto.PreguntaGuardarReq::aEntidad)
                .toList();
        EvaluacionModulo guardada = progresoCtrl.guardarEvaluacionModulo(
                actor, cursoId, moduloId, req.puntajeMinimo(), preguntas
        );
        return ResponseEntity.ok(EvaluacionVistaDto.EvaluacionGestion.desdeEntidad(guardada));
    }

    @GetMapping("/{cursoId}/examen-final")
    public ResponseEntity<EvaluacionVistaDto.EvaluacionGestion> obtenerExamenFinal(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId) {
        return progresoCtrl.obtenerExamenFinalGestion(actor, cursoId)
                .map(EvaluacionVistaDto.EvaluacionGestion::desdeEntidad)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/{cursoId}/examen-final")
    public ResponseEntity<EvaluacionVistaDto.EvaluacionGestion> configurarExamenFinal(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId,
            @Valid @RequestBody EvaluacionVistaDto.GuardarExamenFinalReq req) {
        List<Pregunta> preguntas = req.preguntas().stream()
                .map(EvaluacionVistaDto.PreguntaGuardarReq::aEntidad)
                .toList();
        ExamenFinal guardado = progresoCtrl.guardarExamenFinal(
                actor, cursoId, req.titulo(), req.instrucciones(),
                req.puntajeMinimo(), req.intentosPermitidos(), preguntas
        );
        return ResponseEntity.ok(EvaluacionVistaDto.EvaluacionGestion.desdeEntidad(guardado));
    }

    public record SeguimientoAlumnoDto(
            Long inscripcionId,
            Long estudianteId,
            String nombreEstudiante,
            String correoEstudiante,
            String tipoMembresia,
            String estadoCurso,
            int modulosAprobados,
            int totalModulos,
            int moduloActual,
            double porcentajeAvance,
            Double calificacionFinal,
            int intentosExamen,
            List<CursoVistaDto.ProgresoModuloResumen> desgloseModulos
    ) {}

    @GetMapping("/{cursoId}/seguimiento")
    public ResponseEntity<List<SeguimientoAlumnoDto>> consultarSeguimientoCurso(
            @AuthenticationPrincipal Usuario actor,
            @PathVariable Long cursoId) {
        List<SeguimientoAlumnoDto> respuesta = cursoCtrl
                .obtenerSeguimientoEstudiantesCurso(actor, cursoId)
                .stream()
                .map(s -> new SeguimientoAlumnoDto(
                        s.inscripcionId(), s.estudianteId(), s.nombreEstudiante(), s.correoEstudiante(),
                        s.tipoMembresia(), s.estadoCurso(), s.modulosAprobados(), s.totalModulos(),
                        s.moduloActual(), s.porcentajeAvance(), s.calificacionFinal(), s.intentosExamen(),
                        s.desgloseModulos().stream()
                                .map(CursoVistaDto.ProgresoModuloResumen::desdeEntidad)
                                .toList()
                ))
                .toList();
        return ResponseEntity.ok(respuesta);
    }
}
