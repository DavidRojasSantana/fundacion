package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.time.LocalDateTime;

/**
 * Estudiante (General o Premium) que toma cursos y realiza donaciones mensuales (RQ01, RQ04, RQ11, RQ13, RQ14).
 */
@Entity
@DiscriminatorValue(Estudiante.ROL)
public class Estudiante extends Usuario {

    public static final String ROL = "ESTUDIANTE";
    public static final String MEMBRESIA_GENERAL = "GENERAL";
    public static final String MEMBRESIA_PREMIUM = "PREMIUM";
    public static final int DURACION_PREMIUM_DIAS = 30;

    @Column(name = "tipo_membresia", length = 20)
    private String tipoMembresia;

    @Column(name = "fecha_fin_premium")
    private LocalDateTime fechaFinPremium;

    protected Estudiante() {
        super();
    }

    public Estudiante(String correo, String contrasenaHash, String nombres, String apellidos) {
        super(correo, contrasenaHash, nombres, apellidos);
        this.tipoMembresia = MEMBRESIA_GENERAL;
        this.fechaFinPremium = null;
    }

    @Override
    public String obtenerRol() {
        return ROL;
    }

    @Override
    public boolean puedeAccederCurso(Curso curso) {
        if (curso == null || !estaActivo() || !curso.estaPublicado()) {
            return false;
        }
        if (!curso.esPremium()) {
            return true;
        }
        return esPremiumVigente();
    }

    public boolean esPremiumVigente() {
        return MEMBRESIA_PREMIUM.equals(this.tipoMembresia)
                && this.fechaFinPremium != null
                && this.fechaFinPremium.isAfter(LocalDateTime.now());
    }

    public void activarPremium(int dias) {
        if (dias <= 0) {
            throw new ExcepcionDominio("DIAS_INVALIDOS", "Los dias de vigencia Premium deben ser mayores a cero");
        }
        LocalDateTime base = esPremiumVigente() ? this.fechaFinPremium : LocalDateTime.now();
        this.tipoMembresia = MEMBRESIA_PREMIUM;
        this.fechaFinPremium = base.plusDays(dias);
    }

    public void revertirAGeneral() {
        this.tipoMembresia = MEMBRESIA_GENERAL;
        this.fechaFinPremium = null;
    }

    /**
     * Verifica si tenia membresia PREMIUM pero la fecha ya expiro; en ese caso revierte a GENERAL
     * y retorna true para notificar al estudiante en la ventana de bienvenida (CU04 Excepcion 2).
     */
    public boolean verificarYRevertirSiVencio() {
        if (MEMBRESIA_PREMIUM.equals(this.tipoMembresia)
                && (this.fechaFinPremium == null || !this.fechaFinPremium.isAfter(LocalDateTime.now()))) {
            revertirAGeneral();
            return true;
        }
        return false;
    }

    public void configurarMembresiaPorAdmin(String nuevaMembresia, LocalDateTime nuevaFechaFin, Superusuario admin) {
        if (admin == null) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Solo el Superusuario puede asignar membresia manualmente");
        }
        if (MEMBRESIA_GENERAL.equals(nuevaMembresia)) {
            revertirAGeneral();
            return;
        }
        if (!MEMBRESIA_PREMIUM.equals(nuevaMembresia)) {
            throw new ExcepcionDominio("MEMBRESIA_INVALIDA", "Tipo de membresia no valido: " + nuevaMembresia);
        }
        LocalDateTime vigencia = (nuevaFechaFin != null)
                ? nuevaFechaFin
                : LocalDateTime.now().plusDays(DURACION_PREMIUM_DIAS);
        if (!vigencia.isAfter(LocalDateTime.now())) {
            throw new ExcepcionDominio("FECHA_INVALIDA",
                    "La fecha de vencimiento Premium debe ser posterior a la fecha actual");
        }
        this.tipoMembresia = MEMBRESIA_PREMIUM;
        this.fechaFinPremium = vigencia;
    }

    public String getTipoMembresia() {
        return esPremiumVigente() ? MEMBRESIA_PREMIUM : MEMBRESIA_GENERAL;
    }

    public LocalDateTime getFechaFinPremium() {
        return fechaFinPremium;
    }
}
