package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Examen final del curso habilitado solo tras aprobar todos los modulos previos (RQ12, RQ13).
 */
@Entity
@DiscriminatorValue("EXAMEN_FINAL")
public class ExamenFinal extends EvaluacionBase {

    @Column(name = "curso_id")
    private Long cursoId;

    @Column(name = "titulo", length = 150)
    private String titulo;

    @Column(name = "instrucciones", length = 1000)
    private String instrucciones;

    @Column(name = "intentos_permitidos")
    private Integer intentosPermitidos;

    protected ExamenFinal() {
        super();
    }

    public ExamenFinal(Long cursoId, String titulo, String instrucciones,
                       double puntajeMinimo, Integer intentosPermitidos) {
        super(puntajeMinimo);
        if (cursoId == null || titulo == null || titulo.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Curso y titulo del examen final son obligatorios");
        }
        if (intentosPermitidos != null && intentosPermitidos <= 0) {
            throw new ExcepcionDominio("INTENTOS_INVALIDOS", "El numero de intentos permitidos debe ser positivo");
        }
        this.cursoId = cursoId;
        this.titulo = titulo.trim();
        this.instrucciones = (instrucciones == null || instrucciones.isBlank()) ? null : instrucciones.trim();
        this.intentosPermitidos = intentosPermitidos;
    }

    public boolean permiteNuevoIntento(int intentosRealizados) {
        return intentosPermitidos == null || intentosRealizados < intentosPermitidos;
    }

    public void actualizarMetadatos(String nuevoTitulo, String nuevasInstrucciones, Integer nuevosIntentos) {
        if (nuevoTitulo == null || nuevoTitulo.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El titulo del examen final es obligatorio");
        }
        if (nuevosIntentos != null && nuevosIntentos <= 0) {
            throw new ExcepcionDominio("INTENTOS_INVALIDOS", "El numero de intentos permitidos debe ser positivo");
        }
        this.titulo = nuevoTitulo.trim();
        this.instrucciones = (nuevasInstrucciones == null || nuevasInstrucciones.isBlank())
                ? null
                : nuevasInstrucciones.trim();
        this.intentosPermitidos = nuevosIntentos;
    }

    public Long getCursoId() {
        return cursoId;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getInstrucciones() {
        return instrucciones;
    }

    public Integer getIntentosPermitidos() {
        return intentosPermitidos;
    }
}
