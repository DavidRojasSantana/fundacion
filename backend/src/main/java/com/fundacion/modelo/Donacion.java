package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Donacion mensual compuesta por monto fijo base + monto adicional voluntario (RQ14, RQ15, RQ19).
 */
@Entity
@Table(name = "donaciones")
public class Donacion {

    public static final String ESTADO_PENDIENTE = "PENDING";
    public static final String ESTADO_APROBADO = "APPROVED";
    public static final String ESTADO_RECHAZADO = "REJECTED";
    public static final int MAX_COMPROBANTE_MB = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "estudiante_id", nullable = false)
    private Long estudianteId;

    @Column(name = "referencia_transaccion", unique = true, length = 100)
    private String referenciaTransaccion;

    @Column(name = "monto_fijo_base", nullable = false)
    private double montoFijoBase;

    @Column(name = "monto_adicional", nullable = false)
    private double montoAdicional;

    @Column(name = "monto_total", nullable = false)
    private double montoTotal;

    @Column(name = "moneda", nullable = false, length = 10)
    private String moneda;

    @Column(name = "metodo_pago", nullable = false, length = 40)
    private String metodoPago;

    @Column(name = "nombre_donante", nullable = false, length = 150)
    private String nombreDonante;

    @Column(name = "tipo_documento", nullable = false, length = 20)
    private String tipoDocumento;

    @Column(name = "numero_documento", nullable = false, length = 40)
    private String numeroDocumento;

    @Column(name = "correo_recibo", nullable = false, length = 150)
    private String correoRecibo;

    @Column(name = "comprobante_url", length = 500)
    private String comprobanteUrl;

    @Column(name = "referencia_banco", length = 100)
    private String referenciaBanco;

    @Column(name = "fecha_pago_manual")
    private LocalDate fechaPagoManual;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado;

    @Column(name = "periodo_inicio")
    private LocalDate periodoInicio;

    @Column(name = "periodo_fin")
    private LocalDate periodoFin;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    protected Donacion() {
    }

    public Donacion(Long estudianteId, double montoFijoBase, double montoAdicional,
                    String metodoPago, String nombreDonante, String tipoDocumento,
                    String numeroDocumento, String correoRecibo) {
        if (estudianteId == null) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El estudiante donante es obligatorio");
        }
        if (montoFijoBase <= 0) {
            throw new ExcepcionDominio("MONTO_INVALIDO", "El monto fijo mensual base debe ser mayor a cero");
        }
        if (montoAdicional < 0) {
            throw new ExcepcionDominio("MONTO_INVALIDO", "El monto adicional voluntario no puede ser negativo");
        }
        if (metodoPago == null || metodoPago.isBlank()
                || nombreDonante == null || nombreDonante.isBlank()
                || tipoDocumento == null || tipoDocumento.isBlank()
                || numeroDocumento == null || numeroDocumento.isBlank()
                || correoRecibo == null || correoRecibo.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Todos los datos del donante son obligatorios");
        }
        this.estudianteId = estudianteId;
        this.montoFijoBase = Math.round(montoFijoBase * 100.0) / 100.0;
        this.montoAdicional = Math.round(montoAdicional * 100.0) / 100.0;
        this.montoTotal = calcularMontoTotal();
        this.moneda = "USD";
        this.metodoPago = metodoPago.trim();
        this.nombreDonante = nombreDonante.trim();
        this.tipoDocumento = tipoDocumento.trim();
        this.numeroDocumento = numeroDocumento.trim();
        this.correoRecibo = correoRecibo.trim();
        this.referenciaTransaccion = "DON-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        this.estado = ESTADO_PENDIENTE;
        this.fechaCreacion = LocalDateTime.now();
    }

    public final double calcularMontoTotal() {
        return Math.round((this.montoFijoBase + this.montoAdicional) * 100.0) / 100.0;
    }

    public void adjuntarComprobante(String comprobanteUrl) {
        this.comprobanteUrl = (comprobanteUrl == null || comprobanteUrl.isBlank()) ? null : comprobanteUrl.trim();
    }

    public void registrarDatosTransferenciaManual(String referenciaBanco, LocalDate fechaPago, String comprobanteUrl) {
        if (referenciaBanco == null || referenciaBanco.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El numero de referencia bancaria es obligatorio");
        }
        if (fechaPago == null) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "La fecha del pago manual es obligatoria");
        }
        if (comprobanteUrl == null || comprobanteUrl.isBlank()) {
            throw new ExcepcionDominio("COMPROBANTE_REQUERIDO", "Debe adjuntar el comprobante de pago (PDF, JPG o PNG)");
        }
        this.referenciaBanco = referenciaBanco.trim();
        this.fechaPagoManual = fechaPago;
        this.comprobanteUrl = comprobanteUrl.trim();
    }

    public void aprobar(int diasVigencia) {
        if (diasVigencia <= 0) {
            throw new ExcepcionDominio("DIAS_INVALIDOS", "Los dias de vigencia deben ser mayores a cero");
        }
        this.estado = ESTADO_APROBADO;
        this.periodoInicio = LocalDate.now();
        this.periodoFin = this.periodoInicio.plusDays(diasVigencia);
    }

    public void rechazar() {
        this.estado = ESTADO_RECHAZADO;
    }

    public Long getId() {
        return id;
    }

    public Long getEstudianteId() {
        return estudianteId;
    }

    public String getReferenciaTransaccion() {
        return referenciaTransaccion;
    }

    public double getMontoFijoBase() {
        return montoFijoBase;
    }

    public double getMontoAdicional() {
        return montoAdicional;
    }

    public double getMontoTotal() {
        return montoTotal;
    }

    public String getMoneda() {
        return moneda;
    }

    public String getMetodoPago() {
        return metodoPago;
    }

    public String getNombreDonante() {
        return nombreDonante;
    }

    public String getTipoDocumento() {
        return tipoDocumento;
    }

    public String getNumeroDocumento() {
        return numeroDocumento;
    }

    public String getCorreoRecibo() {
        return correoRecibo;
    }

    public String getComprobanteUrl() {
        return comprobanteUrl;
    }

    public String getReferenciaBanco() {
        return referenciaBanco;
    }

    public LocalDate getFechaPagoManual() {
        return fechaPagoManual;
    }

    public String getEstado() {
        return estado;
    }

    public LocalDate getPeriodoInicio() {
        return periodoInicio;
    }

    public LocalDate getPeriodoFin() {
        return periodoFin;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
}
