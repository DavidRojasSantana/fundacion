package com.fundacion.bean;

import com.fundacion.modelo.ClaseEnVivo;
import com.fundacion.modelo.ClaseVideoYouTube;
import com.fundacion.modelo.ContenidoModulo;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Modulo;
import com.fundacion.modelo.ProgresoModulo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTOs inmutables de salida para Cursos, Modulos e Inscripciones (evitan ciclos JSON y LazyInitializationException).
 */
public final class CursoVistaDto {

    private CursoVistaDto() {}

    public record ModuloResumen(
            Long id,
            int numeroOrden,
            String titulo,
            String descripcion,
            String tipoClase,
            Integer duracionMinutos,
            String urlYoutube,
            String urlEmbed,
            String plataforma,
            String enlaceReunion,
            LocalDateTime fechaHoraInicio,
            String zonaHoraria,
            boolean tieneEvaluacion
    ) {
        public static ModuloResumen desdeEntidad(Modulo m, boolean incluirRecurso) {
            ContenidoModulo c = m.getContenido();
            String tipo = (c instanceof ClaseVideoYouTube) ? "YOUTUBE" : "LIVE_MEETING";
            String urlYt = null;
            String embed = null;
            String plat = null;
            String linkVivo = null;
            LocalDateTime inicio = null;
            String zona = null;

            if (c instanceof ClaseVideoYouTube yt) {
                if (incluirRecurso) {
                    urlYt = yt.getUrlYoutube();
                    embed = yt.obtenerRecurso();
                }
            } else if (c instanceof ClaseEnVivo vivo) {
                plat = vivo.getPlataforma();
                inicio = vivo.getFechaHoraInicio();
                zona = vivo.getZonaHoraria();
                if (incluirRecurso) {
                    linkVivo = vivo.getEnlaceReunion();
                }
            }

            return new ModuloResumen(
                    m.getId(),
                    m.getNumeroOrden(),
                    m.getTitulo(),
                    m.getDescripcion(),
                    tipo,
                    c != null ? c.getDuracionMinutos() : null,
                    urlYt,
                    embed,
                    plat,
                    linkVivo,
                    inicio,
                    zona,
                    m.getEvaluacion() != null
            );
        }
    }

    public record CursoDetalle(
            Long id,
            Long docenteId,
            String nombreDocente,
            String titulo,
            String descripcion,
            String categoria,
            String portadaUrl,
            String modalidad,
            String tipoAcceso,
            String estadoPublicacion,
            int cantidadModulos,
            LocalDateTime fechaCreacion,
            List<ModuloResumen> modulos
    ) {
        public static CursoDetalle desdeEntidad(Curso c, String nombreDocente, boolean incluirRecursosModulos) {
            List<ModuloResumen> mods = c.getModulosOrdenados().stream()
                    .map(m -> ModuloResumen.desdeEntidad(m, incluirRecursosModulos))
                    .toList();
            return new CursoDetalle(
                    c.getId(),
                    c.getDocenteId(),
                    nombreDocente,
                    c.getTitulo(),
                    c.getDescripcion(),
                    c.getCategoria(),
                    c.getPortadaUrl(),
                    c.getModalidad(),
                    c.getTipoAcceso(),
                    c.getEstadoPublicacion(),
                    mods.size(),
                    c.getFechaCreacion(),
                    mods
            );
        }
    }

    public record ProgresoModuloResumen(
            Long moduloId,
            int numeroOrden,
            boolean desbloqueado,
            boolean contenidoVisto,
            boolean aprobado,
            Double puntajeObtenido
    ) {
        public static ProgresoModuloResumen desdeEntidad(ProgresoModulo pm) {
            return new ProgresoModuloResumen(
                    pm.getModuloId(),
                    pm.getNumeroOrden(),
                    pm.isDesbloqueado(),
                    pm.isContenidoVisto(),
                    pm.estaAprobado(),
                    pm.getPuntajeObtenido()
            );
        }
    }

    public record InscripcionDetalle(
            Long id,
            Long cursoId,
            String estado,
            Double calificacionFinal,
            int intentosExamen,
            boolean todosModulosAprobados,
            String codigoCertificado,
            LocalDateTime fechaInscripcion,
            List<ProgresoModuloResumen> progresoModulos
    ) {
        public static InscripcionDetalle desdeEntidad(Inscripcion i) {
            return new InscripcionDetalle(
                    i.getId(),
                    i.getCursoId(),
                    i.getEstado(),
                    i.getCalificacionFinal(),
                    i.getIntentosExamen(),
                    i.todosLosModulosAprobados(),
                    i.getCodigoCertificado(),
                    i.getFechaInscripcion(),
                    i.getProgresoModulos().stream().map(ProgresoModuloResumen::desdeEntidad).toList()
            );
        }
    }
}
