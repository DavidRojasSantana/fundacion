package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import java.time.LocalDateTime;

/**
 * Configuracion de asistente IA/ML (Fonoaudiologia y futuros chats) administrada por Superusuario (RQ28, RQ29).
 */
@Entity
@Table(name = "chats_ia")
public class ChatIA {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, length = 120)
    private String nombre;

    @Column(name = "especialidad", nullable = false, length = 100)
    private String especialidad;

    @Column(name = "descripcion", nullable = false, length = 1000)
    private String descripcion;

    @Column(name = "tipo_acceso", nullable = false, length = 20)
    private String tipoAcceso;

    @Column(name = "texto_disclaimer", nullable = false, length = 1000)
    private String textoDisclaimer;

    @Column(name = "activo", nullable = false)
    private boolean activo;

    @Column(name = "creado_por")
    private Long creadoPor;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Transient
    private long documentosIndexados;

    protected ChatIA() {
    }

    public ChatIA(String nombre, String especialidad, String descripcion,
                  String tipoAcceso, String textoDisclaimer, Superusuario creador) {
        if (creador == null) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Solo el Superusuario puede crear chats de IA");
        }
        if (nombre == null || nombre.isBlank()
                || especialidad == null || especialidad.isBlank()
                || descripcion == null || descripcion.isBlank()
                || textoDisclaimer == null || textoDisclaimer.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS",
                    "Nombre, especialidad, descripcion y aviso de descargo de responsabilidad son obligatorios");
        }
        if (!Curso.ACCESO_GRATUITO.equals(tipoAcceso) && !Curso.ACCESO_PREMIUM.equals(tipoAcceso)) {
            throw new ExcepcionDominio("TIPO_ACCESO_INVALIDO", "El acceso del chat debe ser GRATUITO o PREMIUM");
        }
        this.nombre = nombre.trim();
        this.especialidad = especialidad.trim();
        this.descripcion = descripcion.trim();
        this.tipoAcceso = tipoAcceso;
        this.textoDisclaimer = textoDisclaimer.trim();
        this.activo = true;
        this.creadoPor = creador.getId();
        this.fechaCreacion = LocalDateTime.now();
    }

    public void actualizarConfiguracion(String nombre, String especialidad, String descripcion,
                                        String tipoAcceso, String textoDisclaimer,
                                        boolean activo, Superusuario admin) {
        if (admin == null) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Solo el Superusuario puede editar chats de IA");
        }
        if (nombre == null || nombre.isBlank()
                || especialidad == null || especialidad.isBlank()
                || descripcion == null || descripcion.isBlank()
                || textoDisclaimer == null || textoDisclaimer.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS",
                    "Complete todos los campos obligatorios incluyendo el aviso de descargo de responsabilidad");
        }
        if (!Curso.ACCESO_GRATUITO.equals(tipoAcceso) && !Curso.ACCESO_PREMIUM.equals(tipoAcceso)) {
            throw new ExcepcionDominio("TIPO_ACCESO_INVALIDO", "El acceso del chat debe ser GRATUITO o PREMIUM");
        }
        this.nombre = nombre.trim();
        this.especialidad = especialidad.trim();
        this.descripcion = descripcion.trim();
        this.tipoAcceso = tipoAcceso;
        this.textoDisclaimer = textoDisclaimer.trim();
        this.activo = activo;
    }

    public boolean permiteAcceso(Usuario usuario) {
        if (!activo || usuario == null || !usuario.estaActivo()) {
            return false;
        }
        if (usuario instanceof Superusuario || usuario instanceof Docente) {
            return true;
        }
        if (Curso.ACCESO_GRATUITO.equals(tipoAcceso)) {
            return true;
        }
        return (usuario instanceof Estudiante est) && est.esPremiumVigente();
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getEspecialidad() {
        return especialidad;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getTipoAcceso() {
        return tipoAcceso;
    }

    public String getTextoDisclaimer() {
        return textoDisclaimer;
    }

    public boolean isActivo() {
        return activo;
    }

    public long getDocumentosIndexados() {
        return documentosIndexados;
    }

    public void setDocumentosIndexados(long documentosIndexados) {
        this.documentosIndexados = Math.max(0L, documentosIndexados);
    }
}
