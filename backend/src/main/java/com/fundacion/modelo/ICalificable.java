package com.fundacion.modelo;

import java.util.List;
import java.util.Map;

/**
 * Contrato de abstraccion para evaluaciones 100% autocalificables (RQ12, RQ13).
 */
public interface ICalificable {

    double calificar(Map<Long, List<Long>> respuestasSeleccionadas);

    boolean aprobo(double puntajeObtenido);
}
