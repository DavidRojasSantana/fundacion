package com.fundacion.logica;

/**
 * Contrato de abstraccion para envio de notificaciones (RQ01, RQ24).
 */
public interface INotificable {

    void enviarCorreo(String destino, String asunto, String cuerpo);

    default void enviarCorreoPruebaDirecto(String destino) {
        enviarCorreo(destino, "Prueba SMTP — Plataforma Educativa Fundación", "Prueba de conectividad SMTP.");
    }
}
