package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Parametro global del sistema administrado por el Superusuario (RQ25).
 */
@Entity
@Table(name = "configuracion_sistema")
public class ConfiguracionSistema {

    public static final String CLAVE_MONTO_DONACION_BASE = "MONTHLY_DONATION_BASE_AMOUNT";
    public static final String CLAVE_CATEGORIAS_CURSOS = "COURSE_CATEGORIES";
    public static final String CLAVE_GEMINI_API_KEY = "GEMINI_API_KEY";
    public static final String CLAVE_GEMINI_MODEL = "GEMINI_MODEL";
    public static final String CLAVE_SEO_NOMBRE_SITIO = "SEO_NOMBRE_SITIO";
    public static final String CLAVE_SEO_DESCRIPCION = "SEO_DESCRIPCION";
    public static final String CLAVE_SEO_PALABRAS_CLAVE = "SEO_PALABRAS_CLAVE";
    public static final String CLAVE_SEO_CIUDAD_PAIS = "SEO_CIUDAD_PAIS";
    public static final String CLAVE_SEO_URL_PUBLICA = "SEO_URL_PUBLICA";
    public static final String CLAVE_SEO_GOOGLE_VERIFICACION = "SEO_GOOGLE_VERIFICACION";
    public static final String CLAVE_SMTP_HOST = "SMTP_HOST";
    public static final String CLAVE_SMTP_PORT = "SMTP_PORT";
    public static final String CLAVE_SMTP_USER = "SMTP_USER";
    public static final String CLAVE_SMTP_PASSWORD = "SMTP_PASSWORD";
    public static final String CLAVE_SMTP_FROM = "SMTP_FROM";
    public static final String CLAVE_SMTP_TLS = "SMTP_TLS";
    public static final String CLAVE_PAGO_MODO = "PAGO_MODO";
    public static final String CLAVE_PAGO_MONEDA = "PAGO_MONEDA";
    public static final String CLAVE_WOMPI_PUBLIC_KEY = "WOMPI_PUBLIC_KEY";
    public static final String CLAVE_WOMPI_INTEGRITY_SECRET = "WOMPI_INTEGRITY_SECRET";
    public static final String CLAVE_WOMPI_EVENTS_SECRET = "WOMPI_EVENTS_SECRET";
    public static final String CLAVE_BANCO_INSTRUCCIONES = "BANCO_INSTRUCCIONES";
    public static final String CATEGORIAS_POR_DEFECTO =
            "Fonoaudiología,Lenguaje y Habla,Psicopedagogía,Inclusión Educativa,Salud y Bienestar";

    @Id
    @Column(name = "clave", length = 80)
    private String clave;

    @Column(name = "valor", nullable = false, length = 500)
    private String valor;

    @Column(name = "actualizado_por")
    private Long actualizadoPor;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    protected ConfiguracionSistema() {
    }

    public ConfiguracionSistema(String clave, String valor, Long actualizadoPor) {
        if (clave == null || clave.isBlank() || valor == null || valor.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Clave y valor de configuracion son obligatorios");
        }
        this.clave = clave.trim();
        this.valor = valor.trim();
        this.actualizadoPor = actualizadoPor;
        this.fechaActualizacion = LocalDateTime.now();
    }

    public void actualizarValor(String nuevoValor, Superusuario admin) {
        if (admin == null) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Solo el Superusuario puede modificar la configuracion");
        }
        if (nuevoValor == null || nuevoValor.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El valor no puede estar vacio");
        }
        this.valor = nuevoValor.trim();
        this.actualizadoPor = admin.getId();
        this.fechaActualizacion = LocalDateTime.now();
    }

    public double obtenerDouble() {
        try {
            return Double.parseDouble(valor);
        } catch (NumberFormatException ex) {
            throw new ExcepcionDominio("CONFIG_NUMERICA_INVALIDA", "El parametro " + clave + " no contiene un numero valido");
        }
    }

    public String getClave() {
        return clave;
    }

    public String getValor() {
        return valor;
    }

    public Long getActualizadoPor() {
        return actualizadoPor;
    }

    public LocalDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }
}
