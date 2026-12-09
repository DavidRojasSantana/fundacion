package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Documento oficial anonimizado cargado por el Superusuario para entrenar RAG/ML (RQ28, RQ30).
 */
@Entity
@Table(name = "ai_documentos")
public class DocumentoIA {

    public static final String ESTADO_PENDIENTE = "PENDING";
    public static final String ESTADO_INDEXADO = "INDEXED";
    public static final String ESTADO_ERROR = "ERROR";
    private static final Set<String> FORMATOS_SOPORTADOS = Set.of("PDF", "DOCX", "TXT", "CSV");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chat_ia_id", nullable = false)
    private Long chatIaId;

    @Column(name = "nombre_archivo", nullable = false, length = 255)
    private String nombreArchivo;

    @Column(name = "formato", nullable = false, length = 20)
    private String formato;

    @Column(name = "ruta_archivo", nullable = false, length = 500)
    private String rutaArchivo;

    @Column(name = "estado_indexacion", nullable = false, length = 25)
    private String estadoIndexacion;

    @Column(name = "fragmentos_generados", nullable = false)
    private int fragmentosGenerados;

    @Column(name = "detalle_error", length = 500)
    private String detalleError;

    @Column(name = "fecha_carga", nullable = false, updatable = false)
    private LocalDateTime fechaCarga;

    protected DocumentoIA() {
    }

    public DocumentoIA(Long chatIaId, String nombreArchivo, String formato, String rutaArchivo) {
        if (chatIaId == null || nombreArchivo == null || nombreArchivo.isBlank()
                || rutaArchivo == null || rutaArchivo.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Chat y archivo de documentacion son obligatorios");
        }
        String fmt = (formato == null) ? "" : formato.trim().toUpperCase();
        if (!FORMATOS_SOPORTADOS.contains(fmt)) {
            throw new ExcepcionDominio("FORMATO_NO_SOPORTADO",
                    "Solo se permiten archivos PDF, DOCX, TXT o CSV");
        }
        this.chatIaId = chatIaId;
        this.nombreArchivo = nombreArchivo.trim();
        this.formato = fmt;
        this.rutaArchivo = rutaArchivo.trim();
        this.estadoIndexacion = ESTADO_PENDIENTE;
        this.fragmentosGenerados = 0;
        this.fechaCarga = LocalDateTime.now();
    }

    public void marcarIndexado(int cantidadFragmentos) {
        this.estadoIndexacion = ESTADO_INDEXADO;
        this.fragmentosGenerados = Math.max(0, cantidadFragmentos);
        this.detalleError = null;
    }

    public void marcarError(String motivo) {
        this.estadoIndexacion = ESTADO_ERROR;
        this.detalleError = (motivo != null && motivo.length() > 500) ? motivo.substring(0, 500) : motivo;
    }

    public Long getId() {
        return id;
    }

    public Long getChatIaId() {
        return chatIaId;
    }

    public String getNombreArchivo() {
        return nombreArchivo;
    }

    public String getFormato() {
        return formato;
    }

    public String getRutaArchivo() {
        return rutaArchivo;
    }

    public String getEstadoIndexacion() {
        return estadoIndexacion;
    }

    public int getFragmentosGenerados() {
        return fragmentosGenerados;
    }

    public String getDetalleError() {
        return detalleError;
    }

    public LocalDateTime getFechaCarga() {
        return fechaCarga;
    }
}
