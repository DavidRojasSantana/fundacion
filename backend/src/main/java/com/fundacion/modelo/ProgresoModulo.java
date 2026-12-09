package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Estado de avance de un estudiante en un modulo especifico (RQ13).
 */
@Entity
@Table(name = "progreso_modulos")
public class ProgresoModulo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inscripcion_id", nullable = false)
    private Inscripcion inscripcion;

    @Column(name = "modulo_id", nullable = false)
    private Long moduloId;

    @Column(name = "numero_orden", nullable = false)
    private int numeroOrden;

    @Column(name = "desbloqueado", nullable = false)
    private boolean desbloqueado;

    @Column(name = "contenido_visto", nullable = false)
    private boolean contenidoVisto;

    @Column(name = "evaluacion_aprobada", nullable = false)
    private boolean evaluacionAprobada;

    @Column(name = "puntaje_obtenido")
    private Double puntajeObtenido;

    protected ProgresoModulo() {
    }

    public ProgresoModulo(Inscripcion inscripcion, Long moduloId, int numeroOrden, boolean desbloqueado) {
        this.inscripcion = inscripcion;
        this.moduloId = moduloId;
        this.numeroOrden = numeroOrden;
        this.desbloqueado = desbloqueado;
        this.contenidoVisto = false;
        this.evaluacionAprobada = false;
    }

    public void marcarContenidoVisto() {
        if (!this.desbloqueado) {
            throw new ExcepcionDominio("MODULO_BLOQUEADO", "No puede visualizar un modulo bloqueado");
        }
        this.contenidoVisto = true;
    }

    public void registrarResultado(double puntaje, boolean aprobado) {
        if (!this.desbloqueado) {
            throw new ExcepcionDominio("MODULO_BLOQUEADO", "No puede presentar evaluacion de un modulo bloqueado");
        }
        this.puntajeObtenido = puntaje;
        if (aprobado) {
            this.contenidoVisto = true;
            this.evaluacionAprobada = true;
        }
    }

    void desbloquear() {
        this.desbloqueado = true;
    }

    public boolean estaAprobado() {
        return evaluacionAprobada;
    }

    public Long getId() {
        return id;
    }

    public Long getModuloId() {
        return moduloId;
    }

    public int getNumeroOrden() {
        return numeroOrden;
    }

    public boolean isDesbloqueado() {
        return desbloqueado;
    }

    public boolean isContenidoVisto() {
        return contenidoVisto;
    }

    public Double getPuntajeObtenido() {
        return puntajeObtenido;
    }
}
