package com.fundacion.modelo;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Modulo numerado en orden ascendente dentro de un Curso (RQ09, RQ13).
 */
@Entity
@Table(name = "modulos")
public class Modulo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "curso_id", nullable = false)
    private Curso curso;

    @Column(name = "numero_orden", nullable = false)
    private int numeroOrden;

    @Column(name = "titulo", nullable = false, length = 150)
    private String titulo;

    @Column(name = "descripcion", nullable = false, length = 2000)
    private String descripcion;

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "contenido_id", nullable = false, unique = true)
    private ContenidoModulo contenido;

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "evaluacion_id", unique = true)
    private EvaluacionModulo evaluacion;

    protected Modulo() {
    }

    public Modulo(int numeroOrden, String titulo, String descripcion, ContenidoModulo contenido) {
        if (numeroOrden <= 0) {
            throw new ExcepcionDominio("ORDEN_INVALIDO", "El numero de orden del modulo debe ser mayor o igual a 1");
        }
        if (titulo == null || titulo.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El titulo del modulo es obligatorio");
        }
        if (descripcion == null || descripcion.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "La descripcion del modulo es obligatoria");
        }
        if (contenido == null || !contenido.validarEnlace()) {
            throw new ExcepcionDominio("ENLACE_INVALIDO", "El contenido del modulo tiene un enlace invalido");
        }
        this.numeroOrden = numeroOrden;
        this.titulo = titulo.trim();
        this.descripcion = descripcion.trim();
        this.contenido = contenido;
    }

    public void actualizarDatos(int nuevoOrden, String nuevoTitulo, String nuevaDescripcion, ContenidoModulo nuevoContenido) {
        if (nuevoOrden <= 0) {
            throw new ExcepcionDominio("ORDEN_INVALIDO", "El numero de orden del modulo debe ser mayor o igual a 1");
        }
        if (nuevoTitulo == null || nuevoTitulo.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El titulo del modulo es obligatorio");
        }
        if (nuevaDescripcion == null || nuevaDescripcion.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "La descripcion del modulo es obligatoria");
        }
        if (nuevoContenido == null || !nuevoContenido.validarEnlace()) {
            throw new ExcepcionDominio("ENLACE_INVALIDO", "El enlace ingresado no corresponde a una URL valida de la plataforma seleccionada");
        }
        this.numeroOrden = nuevoOrden;
        this.titulo = nuevoTitulo.trim();
        this.descripcion = nuevaDescripcion.trim();
        this.contenido = nuevoContenido;
    }

    void vincularCurso(Curso curso) {
        this.curso = curso;
    }

    public void asignarEvaluacion(EvaluacionModulo evaluacion) {
        if (evaluacion == null) {
            throw new ExcepcionDominio("EVALUACION_NULA", "La evaluacion del modulo no puede ser nula");
        }
        this.evaluacion = evaluacion;
    }

    public Long getId() {
        return id;
    }

    public Curso getCurso() {
        return curso;
    }

    public int getNumeroOrden() {
        return numeroOrden;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public ContenidoModulo getContenido() {
        return contenido;
    }

    public EvaluacionModulo getEvaluacion() {
        return evaluacion;
    }
}
