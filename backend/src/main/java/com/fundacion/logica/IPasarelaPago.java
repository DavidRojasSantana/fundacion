package com.fundacion.logica;

import com.fundacion.modelo.Donacion;

/**
 * Contrato polimorfico para procesar pagos y verificar webhooks (RQ14, RQ15).
 */
public interface IPasarelaPago {

    String procesarPago(Donacion donacion);

    boolean verificarWebhook(String payload, String firma);
}
