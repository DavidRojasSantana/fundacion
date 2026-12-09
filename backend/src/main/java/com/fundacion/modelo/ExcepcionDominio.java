package com.fundacion.modelo;

/**
 * Excepcion controlada de reglas de negocio e invariantes POO.
 * Capturada de forma segura por GlobalExceptionHandler en la capa bean.
 */
public class ExcepcionDominio extends RuntimeException {

    private final String codigoError;

    public ExcepcionDominio(String mensaje) {
        super(mensaje);
        this.codigoError = "REGLA_DOMINIO";
    }

    public ExcepcionDominio(String codigoError, String mensaje) {
        super(mensaje);
        this.codigoError = (codigoError == null || codigoError.isBlank()) ? "REGLA_DOMINIO" : codigoError;
    }

    public String getCodigoError() {
        return codigoError;
    }
}
