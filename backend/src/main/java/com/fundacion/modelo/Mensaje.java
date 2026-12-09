package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Mensaje interno asincrono entre Estudiante y Docente vinculado a un Curso (RQ20).
 */
@Entity
@Table(name = "mensajes")
public class Mensaje {

    public static final int MAX_ASUNTO = 120;
    public static final int MAX_CARACTERES = 2000;
    public static final int MAX_ADJUNTO_MB = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "remitente_id", nullable = false)
    private Long remitenteId;

    @Column(name = "destinatario_id", nullable = false)
    private Long destinatarioId;

    @Column(name = "asunto", nullable = false, length = 120)
    private String asunto;

    @Column(name = "contenido", nullable = false, length = 2000)
    private String contenido;

    @Column(name = "adjunto_url", length = 500)
    private String adjuntoUrl;

    @Column(name = "leido", nullable = false)
    private boolean leido;

    @Column(name = "fecha_envio", nullable = false, updatable = false)
    private LocalDateTime fechaEnvio;

    protected Mensaje() {
    }

    public Mensaje(Long cursoId, Long remitenteId, Long destinatarioId,
                   String asunto, String contenido, String adjuntoUrl) {
        if (cursoId == null || remitenteId == null || destinatarioId == null) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Curso, remitente y destinatario son obligatorios");
        }
        if (asunto == null || asunto.isBlank() || asunto.length() > MAX_ASUNTO) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El asunto es obligatorio y maximo de 120 caracteres");
        }
        if (contenido == null || contenido.isBlank() || contenido.length() > MAX_CARACTERES) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El mensaje es obligatorio y maximo de 2000 caracteres");
        }
        this.cursoId = cursoId;
        this.remitenteId = remitenteId;
        this.destinatarioId = destinatarioId;
        this.asunto = asunto.trim();
        this.contenido = contenido.trim();
        this.adjuntoUrl = (adjuntoUrl == null || adjuntoUrl.isBlank()) ? null : adjuntoUrl.trim();
        this.leido = false;
        this.fechaEnvio = LocalDateTime.now();
    }

    public void marcarLeido() {
        this.leido = true;
    }

    public Long getId() {
        return id;
    }

    public Long getCursoId() {
        return cursoId;
    }

    public Long getRemitenteId() {
        return remitenteId;
    }

    public Long getDestinatarioId() {
        return destinatarioId;
    }

    public String getAsunto() {
        return asunto;
    }

    public String getContenido() {
        return contenido;
    }

    public String getAdjuntoUrl() {
        return adjuntoUrl;
    }

    public boolean isLeido() {
        return leido;
    }

    public LocalDateTime getFechaEnvio() {
        return fechaEnvio;
    }
}
