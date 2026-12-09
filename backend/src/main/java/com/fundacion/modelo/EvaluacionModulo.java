package com.fundacion.modelo;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Evaluacion corta de verificacion asociada a un Modulo para desbloquear el siguiente (RQ12, RQ13).
 */
@Entity
@DiscriminatorValue("MODULO")
public class EvaluacionModulo extends EvaluacionBase {

    protected EvaluacionModulo() {
        super();
    }

    public EvaluacionModulo(double puntajeMinimo) {
        super(puntajeMinimo);
    }

    public boolean desbloqueaSiguiente(double puntajeObtenido) {
        return aprobo(puntajeObtenido);
    }
}
