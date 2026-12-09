package com.fundacion.bean;

import com.fundacion.modelo.Donacion;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO inmutable de salida para Donaciones (CU14, CU15, CU16).
 */
public record DonacionVistaDto(
        Long id,
        Long estudianteId,
        String correoEstudiante,
        String referenciaTransaccion,
        double montoFijoBase,
        double montoAdicional,
        double montoTotal,
        String moneda,
        String metodoPago,
        String nombreDonante,
        String tipoDocumento,
        String numeroDocumento,
        String correoRecibo,
        String referenciaBanco,
        LocalDate fechaPagoManual,
        String comprobanteUrl,
        String estado,
        LocalDate periodoInicio,
        LocalDate periodoFin,
        LocalDateTime fechaCreacion
) {
    public static DonacionVistaDto desdeEntidad(Donacion d, String correoEstudiante) {
        return new DonacionVistaDto(
                d.getId(),
                d.getEstudianteId(),
                correoEstudiante,
                d.getReferenciaTransaccion(),
                d.getMontoFijoBase(),
                d.getMontoAdicional(),
                d.getMontoTotal(),
                d.getMoneda(),
                d.getMetodoPago(),
                d.getNombreDonante(),
                d.getTipoDocumento(),
                d.getNumeroDocumento(),
                d.getCorreoRecibo(),
                d.getReferenciaBanco(),
                d.getFechaPagoManual(),
                d.getComprobanteUrl(),
                d.getEstado(),
                d.getPeriodoInicio(),
                d.getPeriodoFin(),
                d.getFechaCreacion()
        );
    }
}
