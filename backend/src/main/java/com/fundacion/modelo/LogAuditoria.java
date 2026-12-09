package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Registro inmutable de auditoria para acciones administrativas criticas (RQ26).
 */
@Entity
@Table(name = "logs_auditoria")
public class LogAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "accion", nullable = false, length = 120)
    private String accion;

    @Column(name = "entidad_afectada", nullable = false, length = 120)
    private String entidadAfectada;

    @Column(name = "detalle", length = 1000)
    private String detalle;

    @Column(name = "fecha_hora", nullable = false, updatable = false)
    private LocalDateTime fechaHora;

    protected LogAuditoria() {
    }

    public LogAuditoria(Long actorId, String accion, String entidadAfectada, String detalle) {
        if (accion == null || accion.isBlank() || entidadAfectada == null || entidadAfectada.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Accion y entidad afectada son obligatorias en auditoria");
        }
        this.actorId = actorId;
        this.accion = accion.trim();
        this.entidadAfectada = entidadAfectada.trim();
        this.detalle = detalle;
        this.fechaHora = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getActorId() {
        return actorId;
    }

    public String getAccion() {
        return accion;
    }

    public String getEntidadAfectada() {
        return entidadAfectada;
    }

    public String getDetalle() {
        return detalle;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }
}
