package com.fundacion.bean;

import com.fundacion.modelo.EvaluacionBase;
import com.fundacion.modelo.ExamenFinal;
import com.fundacion.modelo.OpcionRespuesta;
import com.fundacion.modelo.Pregunta;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * DTOs de Evaluaciones: separa estrictamente la vista del Docente (con respuestas correctas)
 * de la vista publica del Estudiante (sin filtrar cual opcion es correcta).
 */
public final class EvaluacionVistaDto {

    private EvaluacionVistaDto() {}

    // --- Solicitudes de entrada (Docente / Superusuario) ---
    public record OpcionGuardarReq(
            @NotBlank String texto,
            boolean correcta
    ) {
        public OpcionRespuesta aEntidad() {
            return new OpcionRespuesta(texto, correcta);
        }
    }

    public record PreguntaGuardarReq(
            @NotBlank String enunciado,
            @NotBlank String tipoAutocalificable,
            @NotEmpty @Valid List<OpcionGuardarReq> opciones
    ) {
        public Pregunta aEntidad() {
            List<OpcionRespuesta> ops = opciones.stream().map(OpcionGuardarReq::aEntidad).toList();
            return new Pregunta(enunciado, tipoAutocalificable, ops);
        }
    }

    public record GuardarEvaluacionModuloReq(
            @Min(1) @Max(100) double puntajeMinimo,
            @NotEmpty @Valid List<PreguntaGuardarReq> preguntas
    ) {}

    public record GuardarExamenFinalReq(
            @NotBlank String titulo,
            String instrucciones,
            @Min(1) @Max(100) double puntajeMinimo,
            Integer intentosPermitidos,
            @NotEmpty @Valid List<PreguntaGuardarReq> preguntas
    ) {}

    // --- Vista de Gestion (Docente / Superusuario: incluye 'correcta') ---
    public record OpcionDocente(Long id, String texto, boolean correcta) {}

    public record PreguntaDocente(
            Long id,
            String enunciado,
            String tipoAutocalificable,
            List<OpcionDocente> opciones
    ) {}

    public record EvaluacionGestion(
            Long id,
            String titulo,
            String instrucciones,
            double puntajeMinimo,
            Integer intentosPermitidos,
            List<PreguntaDocente> preguntas
    ) {
        public static EvaluacionGestion desdeEntidad(EvaluacionBase eval) {
            String tit = null;
            String inst = null;
            Integer intentos = null;
            if (eval instanceof ExamenFinal ef) {
                tit = ef.getTitulo();
                inst = ef.getInstrucciones();
                intentos = ef.getIntentosPermitidos();
            }
            List<PreguntaDocente> pregs = eval.getPreguntas().stream()
                    .map(p -> new PreguntaDocente(
                            p.getId(),
                            p.getEnunciado(),
                            p.getTipoAutocalificable(),
                            p.getOpciones().stream()
                                    .map(o -> new OpcionDocente(o.getId(), o.getTexto(), o.esCorrecta()))
                                    .toList()
                    ))
                    .toList();
            return new EvaluacionGestion(eval.getId(), tit, inst, eval.getPuntajeMinimo(), intentos, pregs);
        }
    }

    // --- Vista del Estudiante (NUNCA incluye 'correcta') ---
    public record OpcionEstudiante(Long id, String texto) {}

    public record PreguntaEstudiante(
            Long id,
            String enunciado,
            String tipoAutocalificable,
            List<OpcionEstudiante> opciones
    ) {}

    public record EvaluacionParaResolver(
            Long id,
            String titulo,
            String instrucciones,
            double puntajeMinimo,
            Integer intentosPermitidos,
            List<PreguntaEstudiante> preguntas
    ) {
        public static EvaluacionParaResolver desdeEntidad(EvaluacionBase eval) {
            String tit = "Evaluación de Verificación del Módulo";
            String inst = "Responde correctamente para desbloquear el siguiente contenido.";
            Integer intentos = null;
            if (eval instanceof ExamenFinal ef) {
                tit = ef.getTitulo();
                inst = ef.getInstrucciones();
                intentos = ef.getIntentosPermitidos();
            }
            List<PreguntaEstudiante> pregs = eval.getPreguntas().stream()
                    .map(p -> new PreguntaEstudiante(
                            p.getId(),
                            p.getEnunciado(),
                            p.getTipoAutocalificable(),
                            p.getOpciones().stream()
                                    .map(o -> new OpcionEstudiante(o.getId(), o.getTexto()))
                                    .toList()
                    ))
                    .toList();
            return new EvaluacionParaResolver(eval.getId(), tit, inst, eval.getPuntajeMinimo(), intentos, pregs);
        }
    }
}
