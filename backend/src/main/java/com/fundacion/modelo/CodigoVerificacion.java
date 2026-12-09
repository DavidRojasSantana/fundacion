package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Codigo OTP de 6 digitos para verificacion de correo y recuperacion de clave (RQ02, RQ21).
 */
@Entity
@Table(name = "codigos_verificacion")
public class CodigoVerificacion {

    public static final int LONGITUD_OTP = 6;
    public static final int MINUTOS_VIGENCIA = 15;
    public static final int SEGUNDOS_ENFRIAMIENTO_REENVIO = 60;
    public static final int MAX_INTENTOS_FALLIDOS = 5;
    public static final String PROPOSITO_REGISTRO = "REGISTRO";
    public static final String PROPOSITO_RECUPERACION = "RECUPERACION";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "codigo", nullable = false, length = 6)
    private String codigo;

    @Column(name = "proposito", nullable = false, length = 30)
    private String proposito;

    @Column(name = "fecha_expiracion", nullable = false)
    private LocalDateTime fechaExpiracion;

    @Column(name = "usado", nullable = false)
    private boolean usado;

    @Column(name = "intentos_fallidos", nullable = false)
    private int intentosFallidos;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    protected CodigoVerificacion() {
    }

    public CodigoVerificacion(Long usuarioId, String codigo, String proposito) {
        if (usuarioId == null) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El usuario asociado al codigo es obligatorio");
        }
        if (codigo == null || !codigo.matches("^\\d{" + LONGITUD_OTP + "}$")) {
            throw new ExcepcionDominio("OTP_INVALIDO", "El codigo OTP debe tener exactamente 6 digitos numericos");
        }
        this.usuarioId = usuarioId;
        this.codigo = codigo;
        this.proposito = (proposito == null || proposito.isBlank()) ? PROPOSITO_REGISTRO : proposito;
        this.fechaCreacion = LocalDateTime.now();
        this.fechaExpiracion = this.fechaCreacion.plusMinutes(MINUTOS_VIGENCIA);
        this.usado = false;
        this.intentosFallidos = 0;
    }

    public boolean esValido(String codigoIngresado) {
        if (usado || intentosFallidos >= MAX_INTENTOS_FALLIDOS) {
            return false;
        }
        if (LocalDateTime.now().isAfter(fechaExpiracion)) {
            return false;
        }
        return codigo.equals(codigoIngresado);
    }

    public void marcarUsado() {
        this.usado = true;
    }

    public void registrarIntentoFallido() {
        this.intentosFallidos++;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getProposito() {
        return proposito;
    }

    public LocalDateTime getFechaExpiracion() {
        return fechaExpiracion;
    }

    public boolean isUsado() {
        return usado;
    }

    public int getIntentosFallidos() {
        return intentosFallidos;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public boolean enPeriodoEnfriamiento() {
        return fechaCreacion != null
                && LocalDateTime.now().isBefore(fechaCreacion.plusSeconds(SEGUNDOS_ENFRIAMIENTO_REENVIO));
    }
}
