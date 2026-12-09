package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Superusuario con control administrativo total (RQ05, RQ06, RQ10, RQ28).
 * Unico rol autorizado para clasificar cursos y chats IA como Gratuitos o Premium.
 */
@Entity
@DiscriminatorValue(Superusuario.ROL)
public class Superusuario extends Usuario {

    public static final String ROL = "SUPERADMIN";

    @Column(name = "nivel_auditoria")
    private Integer nivelAuditoria = 1;

    protected Superusuario() {
        super();
    }

    public Superusuario(String correo, String contrasenaHash, String nombres, String apellidos) {
        super(correo, contrasenaHash, nombres, apellidos);
        this.correoVerificado = true;
        this.estado = ESTADO_ACTIVO;
        this.nivelAuditoria = 1;
    }

    @Override
    public String obtenerRol() {
        return ROL;
    }

    @Override
    public boolean puedeAccederCurso(Curso curso) {
        return curso != null && estaActivo();
    }

    public void clasificarCurso(Curso curso, String tipoAcceso) {
        if (curso == null) {
            throw new ExcepcionDominio("CURSO_NULO", "El curso a clasificar no puede ser nulo");
        }
        curso.asignarTipoAcceso(tipoAcceso, this);
    }

    public Integer getNivelAuditoria() {
        return nivelAuditoria;
    }
}
