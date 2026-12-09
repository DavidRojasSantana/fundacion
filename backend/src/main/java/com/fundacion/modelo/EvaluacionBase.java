package com.fundacion.modelo;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Clase abstracta base para evaluaciones por modulo y examenes finales (RQ12, RQ13).
 */
@Entity
@Table(name = "evaluaciones")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "tipo_evaluacion", discriminatorType = DiscriminatorType.STRING, length = 25)
public abstract class EvaluacionBase implements ICalificable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Long id;

    @Column(name = "puntaje_minimo", nullable = false)
    protected double puntajeMinimo;

    @OneToMany(mappedBy = "evaluacion", cascade = CascadeType.ALL, orphanRemoval = true)
    protected List<Pregunta> preguntas = new ArrayList<>();

    protected EvaluacionBase() {
    }

    protected EvaluacionBase(double puntajeMinimo) {
        if (puntajeMinimo <= 0 || puntajeMinimo > 100) {
            throw new ExcepcionDominio("PUNTAJE_INVALIDO", "El puntaje minimo debe estar entre 1 y 100");
        }
        this.puntajeMinimo = puntajeMinimo;
    }

    public void agregarPregunta(Pregunta pregunta) {
        if (pregunta == null) {
            throw new ExcepcionDominio("PREGUNTA_NULA", "La pregunta no puede ser nula");
        }
        pregunta.vincularEvaluacion(this);
        this.preguntas.add(pregunta);
    }

    public void reemplazarPreguntasYPuntaje(double nuevoPuntajeMinimo, List<Pregunta> nuevasPreguntas) {
        if (nuevoPuntajeMinimo <= 0 || nuevoPuntajeMinimo > 100) {
            throw new ExcepcionDominio("PUNTAJE_INVALIDO", "El puntaje minimo debe estar entre 1 y 100");
        }
        if (nuevasPreguntas == null || nuevasPreguntas.isEmpty()) {
            throw new ExcepcionDominio("EVALUACION_VACIA", "Debe configurar al menos 1 pregunta autocalificable");
        }
        this.puntajeMinimo = nuevoPuntajeMinimo;
        this.preguntas.clear();
        for (Pregunta p : nuevasPreguntas) {
            agregarPregunta(p);
        }
    }

    @Override
    public double calificar(Map<Long, List<Long>> respuestasSeleccionadas) {
        if (preguntas.isEmpty()) {
            throw new ExcepcionDominio("EVALUACION_VACIA", "La evaluacion no tiene preguntas configuradas");
        }
        Map<Long, List<Long>> respuestas = (respuestasSeleccionadas == null)
                ? Collections.emptyMap()
                : respuestasSeleccionadas;
        long aciertos = preguntas.stream()
                .filter(p -> p.esRespuestaCorrecta(respuestas.getOrDefault(p.getId(), Collections.emptyList())))
                .count();
        return Math.round(((double) aciertos / preguntas.size()) * 10000.0) / 100.0;
    }

    @Override
    public boolean aprobo(double puntajeObtenido) {
        return puntajeObtenido >= this.puntajeMinimo;
    }

    public Long getId() {
        return id;
    }

    public double getPuntajeMinimo() {
        return puntajeMinimo;
    }

    public List<Pregunta> getPreguntas() {
        return Collections.unmodifiableList(preguntas);
    }
}
