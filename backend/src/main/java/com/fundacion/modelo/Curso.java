package com.fundacion.modelo;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Curso educativo creado por un Docente y clasificado exclusivamente por el Superusuario (RQ07, RQ10).
 */
@Entity
@Table(name = "cursos")
public class Curso {

    public static final String ACCESO_GRATUITO = "GRATUITO";
    public static final String ACCESO_PREMIUM = "PREMIUM";
    public static final String ESTADO_BORRADOR = "BORRADOR";
    public static final String ESTADO_PUBLICADO = "PUBLICADO";
    public static final String ESTADO_ARCHIVADO = "ARCHIVADO";
    public static final String MODALIDAD_VIDEO = "VIDEO";
    public static final String MODALIDAD_VIVO = "VIVO";
    public static final String MODALIDAD_MIXTO = "MIXTO";
    public static final int MAX_PORTADA_MB = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "docente_id", nullable = false)
    private Long docenteId;

    @Column(name = "titulo", nullable = false, length = 120)
    private String titulo;

    @Column(name = "descripcion", nullable = false, length = 2000)
    private String descripcion;

    @Column(name = "categoria", nullable = false, length = 80)
    private String categoria;

    @Column(name = "portada_url", length = 500)
    private String portadaUrl;

    @Column(name = "modalidad", nullable = false, length = 30)
    private String modalidad;

    @Column(name = "tipo_acceso", nullable = false, length = 20)
    private String tipoAcceso;

    @Column(name = "estado_publicacion", nullable = false, length = 20)
    private String estadoPublicacion;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @OneToMany(mappedBy = "curso", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroOrden ASC")
    private List<Modulo> modulos = new ArrayList<>();

    protected Curso() {
    }

    public Curso(Long docenteId, String titulo, String descripcion, String categoria, String modalidad) {
        if (docenteId == null) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El docente autor del curso es obligatorio");
        }
        actualizarInformacionBasica(titulo, descripcion, categoria, modalidad, null);
        this.docenteId = docenteId;
        this.tipoAcceso = ACCESO_GRATUITO;
        this.estadoPublicacion = ESTADO_BORRADOR;
        this.fechaCreacion = LocalDateTime.now();
    }

    public final void actualizarInformacionBasica(
            String titulo, String descripcion, String categoria, String modalidad, String portadaUrl) {
        if (titulo == null || titulo.trim().length() < 5 || titulo.trim().length() > 120) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El titulo del curso debe tener entre 5 y 120 caracteres");
        }
        if (descripcion == null || descripcion.isBlank() || descripcion.length() > 2000) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "La descripcion es obligatoria y maximo de 2000 caracteres");
        }
        if (categoria == null || categoria.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "La categoria del curso es obligatoria");
        }
        if (!MODALIDAD_VIDEO.equals(modalidad) && !MODALIDAD_VIVO.equals(modalidad) && !MODALIDAD_MIXTO.equals(modalidad)) {
            throw new ExcepcionDominio("MODALIDAD_INVALIDA", "Modalidad no valida: " + modalidad);
        }
        this.titulo = titulo.trim();
        this.descripcion = descripcion.trim();
        this.categoria = categoria.trim();
        this.modalidad = modalidad;
        this.portadaUrl = (portadaUrl == null || portadaUrl.isBlank()) ? null : portadaUrl.trim();
    }

    public void agregarModulo(Modulo modulo) {
        if (modulo == null) {
            throw new ExcepcionDominio("MODULO_NULO", "El modulo a agregar no puede ser nulo");
        }
        boolean ordenRepetido = this.modulos.stream()
                .anyMatch(m -> m.getNumeroOrden() == modulo.getNumeroOrden());
        if (ordenRepetido) {
            throw new ExcepcionDominio("ORDEN_DUPLICADO",
                    "Ya existe un modulo con el numero de orden " + modulo.getNumeroOrden());
        }
        modulo.vincularCurso(this);
        this.modulos.add(modulo);
        this.modulos.sort(Comparator.comparingInt(Modulo::getNumeroOrden));
    }

    public Modulo editarModulo(Long moduloId, int nuevoOrden, String nuevoTitulo,
                               String nuevaDescripcion, ContenidoModulo nuevoContenido) {
        Modulo objetivo = this.modulos.stream()
                .filter(m -> m.getId() != null && m.getId().equals(moduloId))
                .findFirst()
                .orElseThrow(() -> new ExcepcionDominio("MODULO_NO_ENCONTRADO", "El modulo a editar no pertenece al curso"));

        boolean ordenEnUso = this.modulos.stream()
                .anyMatch(m -> !m.getId().equals(moduloId) && m.getNumeroOrden() == nuevoOrden);
        if (ordenEnUso) {
            throw new ExcepcionDominio("ORDEN_DUPLICADO",
                    "Ya existe otro modulo con el numero de orden " + nuevoOrden);
        }
        objetivo.actualizarDatos(nuevoOrden, nuevoTitulo, nuevaDescripcion, nuevoContenido);
        this.modulos.sort(Comparator.comparingInt(Modulo::getNumeroOrden));
        return objetivo;
    }

    public void eliminarModulo(Long moduloId) {
        boolean eliminado = this.modulos.removeIf(m -> m.getId() != null && m.getId().equals(moduloId));
        if (!eliminado) {
            throw new ExcepcionDominio("MODULO_NO_ENCONTRADO", "El modulo que intenta eliminar no existe en este curso");
        }
    }

    /**
     * Regla RQ10 blindada en el dominio: solo una instancia de Superusuario puede cambiar Gratuito/Premium.
     */
    public void asignarTipoAcceso(String nuevoTipoAcceso, Usuario solicitante) {
        if (!(solicitante instanceof Superusuario)) {
            throw new ExcepcionDominio("ACCESO_DENEGADO",
                    "Unicamente el Superusuario puede definir si un curso es Gratuito o Premium");
        }
        if (!ACCESO_GRATUITO.equals(nuevoTipoAcceso) && !ACCESO_PREMIUM.equals(nuevoTipoAcceso)) {
            throw new ExcepcionDominio("TIPO_ACCESO_INVALIDO", "Tipo de acceso no valido: " + nuevoTipoAcceso);
        }
        this.tipoAcceso = nuevoTipoAcceso;
    }

    public void cambiarEstadoPublicacion(String nuevoEstado, Usuario solicitante) {
        if (!(solicitante instanceof Superusuario)) {
            throw new ExcepcionDominio("ACCESO_DENEGADO",
                    "Unicamente el Superusuario puede publicar o archivar cursos");
        }
        if (ESTADO_PUBLICADO.equals(nuevoEstado) && this.modulos.isEmpty()) {
            throw new ExcepcionDominio("CURSO_INCOMPLETO",
                    "No se puede publicar un curso sin al menos un modulo configurado");
        }
        if (!ESTADO_BORRADOR.equals(nuevoEstado)
                && !ESTADO_PUBLICADO.equals(nuevoEstado)
                && !ESTADO_ARCHIVADO.equals(nuevoEstado)) {
            throw new ExcepcionDominio("ESTADO_INVALIDO", "Estado de publicacion no valido: " + nuevoEstado);
        }
        this.estadoPublicacion = nuevoEstado;
    }

    public boolean esPremium() {
        return ACCESO_PREMIUM.equals(this.tipoAcceso);
    }

    public boolean estaPublicado() {
        return ESTADO_PUBLICADO.equals(this.estadoPublicacion);
    }

    public List<Modulo> getModulosOrdenados() {
        List<Modulo> copia = new ArrayList<>(this.modulos);
        copia.sort(Comparator.comparingInt(Modulo::getNumeroOrden));
        return Collections.unmodifiableList(copia);
    }

    public Long getId() {
        return id;
    }

    public Long getDocenteId() {
        return docenteId;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getCategoria() {
        return categoria;
    }

    public String getPortadaUrl() {
        return portadaUrl;
    }

    public String getModalidad() {
        return modalidad;
    }

    public String getTipoAcceso() {
        return tipoAcceso;
    }

    public String getEstadoPublicacion() {
        return estadoPublicacion;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
}
