package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Docente que crea y gestiona sus cursos, modulos y evaluaciones (RQ07, RQ08, RQ09, RQ12).
 * No puede definir si un curso es gratuito o de pago.
 */
@Entity
@DiscriminatorValue(Docente.ROL)
public class Docente extends Usuario {

    public static final String ROL = "DOCENTE";

    @Column(name = "especialidad", length = 120)
    private String especialidad;

    @Column(name = "biografia", length = 500)
    private String biografia;

    protected Docente() {
        super();
    }

    public Docente(String correo, String contrasenaHash, String nombres, String apellidos, String especialidad) {
        super(correo, contrasenaHash, nombres, apellidos);
        setEspecialidad(especialidad);
        this.correoVerificado = true;
        this.estado = ESTADO_ACTIVO;
    }

    @Override
    public String obtenerRol() {
        return ROL;
    }

    @Override
    public boolean puedeAccederCurso(Curso curso) {
        if (curso == null || !estaActivo()) {
            return false;
        }
        return (this.id != null && this.id.equals(curso.getDocenteId())) || !curso.esPremium();
    }

    public String getEspecialidad() {
        return especialidad;
    }

    public final void setEspecialidad(String especialidad) {
        if (especialidad == null || especialidad.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "La especialidad del docente es obligatoria");
        }
        this.especialidad = especialidad.trim();
    }

    public String getBiografia() {
        return biografia;
    }

    public void setBiografia(String biografia) {
        if (biografia != null && biografia.length() > 500) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "La biografia no puede superar 500 caracteres");
        }
        this.biografia = (biografia == null || biografia.isBlank()) ? null : biografia.trim();
    }
}
