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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pregunta 100% autocalificable (Seleccion unica, multiple o Verdadero/Falso) (RQ12).
 */
@Entity
@Table(name = "preguntas")
public class Pregunta {

    public static final String TIPO_UNICA = "SINGLE_CHOICE";
    public static final String TIPO_MULTIPLE = "MULTI_CHOICE";
    public static final String TIPO_VF = "TRUE_FALSE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evaluacion_id", nullable = false)
    private EvaluacionBase evaluacion;

    @Column(name = "enunciado", nullable = false, length = 1000)
    private String enunciado;

    @Column(name = "tipo_autocalificable", nullable = false, length = 30)
    private String tipoAutocalificable;

    @OneToMany(mappedBy = "pregunta", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OpcionRespuesta> opciones = new ArrayList<>();

    protected Pregunta() {
    }

    public Pregunta(String enunciado, String tipoAutocalificable, List<OpcionRespuesta> opcionesIniciales) {
        if (enunciado == null || enunciado.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El enunciado de la pregunta es obligatorio");
        }
        if (!TIPO_UNICA.equals(tipoAutocalificable)
                && !TIPO_MULTIPLE.equals(tipoAutocalificable)
                && !TIPO_VF.equals(tipoAutocalificable)) {
            throw new ExcepcionDominio("TIPO_PREGUNTA_INVALIDO", "Tipo de pregunta no soportado: " + tipoAutocalificable);
        }
        if (opcionesIniciales == null || opcionesIniciales.size() < 2) {
            throw new ExcepcionDominio("OPCIONES_INSUFICIENTES", "Cada pregunta debe tener al menos 2 opciones");
        }
        long cantidadCorrectas = opcionesIniciales.stream().filter(OpcionRespuesta::esCorrecta).count();
        if (cantidadCorrectas == 0) {
            throw new ExcepcionDominio("SIN_RESPUESTA_CORRECTA",
                    "La pregunta debe tener al menos una opcion marcada como correcta");
        }
        if ((TIPO_UNICA.equals(tipoAutocalificable) || TIPO_VF.equals(tipoAutocalificable))
                && cantidadCorrectas > 1) {
            throw new ExcepcionDominio("RESPUESTA_UNICA_REQUERIDA",
                    "Las preguntas de unica respuesta o Verdadero/Falso solo pueden tener 1 opcion correcta");
        }
        this.enunciado = enunciado.trim();
        this.tipoAutocalificable = tipoAutocalificable;
        for (OpcionRespuesta op : opcionesIniciales) {
            op.vincularPregunta(this);
            this.opciones.add(op);
        }
    }

    void vincularEvaluacion(EvaluacionBase evaluacion) {
        this.evaluacion = evaluacion;
    }

    public boolean esRespuestaCorrecta(List<Long> idsSeleccionados) {
        if (idsSeleccionados == null || idsSeleccionados.isEmpty()) {
            return false;
        }
        Set<Long> correctas = opciones.stream()
                .filter(OpcionRespuesta::esCorrecta)
                .map(OpcionRespuesta::getId)
                .collect(Collectors.toSet());
        Set<Long> seleccion = new HashSet<>(idsSeleccionados);
        return !correctas.isEmpty() && correctas.equals(seleccion);
    }

    public Long getId() {
        return id;
    }

    public String getEnunciado() {
        return enunciado;
    }

    public String getTipoAutocalificable() {
        return tipoAutocalificable;
    }

    public List<OpcionRespuesta> getOpciones() {
        return Collections.unmodifiableList(opciones);
    }
}
