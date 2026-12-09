package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.time.LocalDateTime;

/**
 * Contenido de modulo basado en videollamada en vivo por Google Meet o Zoom (RQ09).
 */
@Entity
@DiscriminatorValue("LIVE_MEETING")
public class ClaseEnVivo extends ContenidoModulo {

    public static final String PLATAFORMA_MEET = "MEET";
    public static final String PLATAFORMA_ZOOM = "ZOOM";

    @Column(name = "plataforma", length = 20)
    private String plataforma;

    @Column(name = "enlace_reunion", length = 500)
    private String enlaceReunion;

    @Column(name = "fecha_hora_inicio")
    private LocalDateTime fechaHoraInicio;

    @Column(name = "zona_horaria", length = 60)
    private String zonaHoraria;

    protected ClaseEnVivo() {
        super();
    }

    public ClaseEnVivo(String plataforma, String enlaceReunion, LocalDateTime fechaHoraInicio,
                       String zonaHoraria, Integer duracionMinutos) {
        super(duracionMinutos);
        if (!PLATAFORMA_MEET.equals(plataforma) && !PLATAFORMA_ZOOM.equals(plataforma)) {
            throw new ExcepcionDominio("PLATAFORMA_INVALIDA", "La plataforma debe ser MEET o ZOOM");
        }
        if (fechaHoraInicio == null || duracionMinutos == null) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Fecha/hora de inicio y duracion son obligatorias");
        }
        this.plataforma = plataforma;
        this.enlaceReunion = (enlaceReunion == null) ? null : enlaceReunion.trim();
        this.fechaHoraInicio = fechaHoraInicio;
        this.zonaHoraria = (zonaHoraria == null || zonaHoraria.isBlank()) ? "America/Bogota" : zonaHoraria.trim();
        if (!validarEnlace()) {
            throw new ExcepcionDominio("REUNION_INVALIDA",
                    "El enlace no coincide con la plataforma seleccionada (" + plataforma + ")");
        }
    }

    @Override
    public final boolean validarEnlace() {
        if (enlaceReunion == null || !enlaceReunion.startsWith("https://")) {
            return false;
        }
        if (PLATAFORMA_MEET.equals(plataforma)) {
            return enlaceReunion.contains("meet.google.com/");
        }
        return enlaceReunion.contains("zoom.us/");
    }

    @Override
    public String obtenerRecurso() {
        return enlaceReunion;
    }

    public boolean esProxima() {
        return fechaHoraInicio != null && fechaHoraInicio.isAfter(LocalDateTime.now());
    }

    public String getPlataforma() {
        return plataforma;
    }

    public String getEnlaceReunion() {
        return enlaceReunion;
    }

    public LocalDateTime getFechaHoraInicio() {
        return fechaHoraInicio;
    }

    public String getZonaHoraria() {
        return zonaHoraria;
    }
}
