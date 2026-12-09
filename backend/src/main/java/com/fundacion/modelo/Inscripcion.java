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
import java.util.List;
import java.util.UUID;

/**
 * Inscripcion de un Estudiante a un Curso que controla el avance secuencial 1..N (RQ11, RQ13, RQ31).
 */
@Entity
@Table(name = "inscripciones")
public class Inscripcion {

    public static final String ESTADO_EN_CURSO = "IN_PROGRESS";
    public static final String ESTADO_COMPLETADO = "COMPLETED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "estudiante_id", nullable = false)
    private Long estudianteId;

    @Column(name = "curso_id", nullable = false)
    private Long cursoId;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado;

    @Column(name = "calificacion_final")
    private Double calificacionFinal;

    @Column(name = "intentos_examen", nullable = false)
    private int intentosExamen = 0;

    @Column(name = "codigo_certificado", unique = true, length = 64)
    private String codigoCertificado;

    @Column(name = "fecha_inscripcion", nullable = false, updatable = false)
    private LocalDateTime fechaInscripcion;

    @Column(name = "fecha_completado")
    private LocalDateTime fechaCompletado;

    @OneToMany(mappedBy = "inscripcion", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroOrden ASC")
    private List<ProgresoModulo> progresoModulos = new ArrayList<>();

    protected Inscripcion() {
    }

    public Inscripcion(Long estudianteId, Curso curso) {
        if (estudianteId == null || curso == null || curso.getId() == null) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Estudiante y curso valido son obligatorios para inscribirse");
        }
        this.estudianteId = estudianteId;
        this.cursoId = curso.getId();
        this.estado = ESTADO_EN_CURSO;
        this.fechaInscripcion = LocalDateTime.now();

        List<Modulo> modulos = curso.getModulosOrdenados();
        for (int i = 0; i < modulos.size(); i++) {
            Modulo m = modulos.get(i);
            boolean desbloqueadoInicial = (i == 0);
            ProgresoModulo pm = new ProgresoModulo(this, m.getId(), m.getNumeroOrden(), desbloqueadoInicial);
            this.progresoModulos.add(pm);
        }
    }

    /**
     * Regla estricta RQ13: no se puede abrir el modulo k sin haber aprobado los modulos 1..k-1.
     */
    public boolean puedeAbrirModulo(int numeroOrden) {
        for (ProgresoModulo pm : progresoModulos) {
            if (pm.getNumeroOrden() < numeroOrden && !pm.estaAprobado()) {
                return false;
            }
            if (pm.getNumeroOrden() == numeroOrden) {
                return pm.isDesbloqueado();
            }
        }
        return false;
    }

    public void desbloquearSiguiente(int ordenActualAprobado) {
        ProgresoModulo actual = progresoModulos.stream()
                .filter(pm -> pm.getNumeroOrden() == ordenActualAprobado)
                .findFirst()
                .orElseThrow(() -> new ExcepcionDominio("MODULO_NO_ENCONTRADO", "No existe progreso para el orden indicado"));
        if (!actual.estaAprobado()) {
            throw new ExcepcionDominio("MODULO_NO_APROBADO", "Debe aprobar el modulo actual antes de desbloquear el siguiente");
        }
        progresoModulos.stream()
                .filter(pm -> pm.getNumeroOrden() > ordenActualAprobado)
                .findFirst()
                .ifPresent(ProgresoModulo::desbloquear);
    }

    public boolean todosLosModulosAprobados() {
        return !progresoModulos.isEmpty() && progresoModulos.stream().allMatch(ProgresoModulo::estaAprobado);
    }

    public void marcarCompletado(double notaFinal) {
        if (!todosLosModulosAprobados()) {
            throw new ExcepcionDominio("MODULOS_PENDIENTES",
                    "No se puede completar el curso sin haber aprobado todos los modulos en orden");
        }
        this.estado = ESTADO_COMPLETADO;
        this.calificacionFinal = notaFinal;
        this.fechaCompletado = LocalDateTime.now();
        if (this.codigoCertificado == null) {
            this.codigoCertificado = "CERT-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        }
    }

    public Long getId() {
        return id;
    }

    public Long getEstudianteId() {
        return estudianteId;
    }

    public Long getCursoId() {
        return cursoId;
    }

    public String getEstado() {
        return estado;
    }

    public Double getCalificacionFinal() {
        return calificacionFinal;
    }

    public int getIntentosExamen() {
        return intentosExamen;
    }

    public void registrarIntentoExamen(double puntaje, boolean aprobado) {
        if (!todosLosModulosAprobados()) {
            throw new ExcepcionDominio("MODULOS_PENDIENTES",
                    "Debe completar y aprobar todos los modulos antes de presentar el examen final");
        }
        this.intentosExamen++;
        if (aprobado) {
            marcarCompletado(puntaje);
        } else if (this.calificacionFinal == null || puntaje > this.calificacionFinal) {
            this.calificacionFinal = puntaje;
        }
    }

    public void sincronizarModulosCurso(Curso curso) {
        List<Modulo> modulos = curso.getModulosOrdenados();
        for (Modulo m : modulos) {
            boolean existe = this.progresoModulos.stream()
                    .anyMatch(pm -> pm.getModuloId().equals(m.getId()));
            if (!existe) {
                boolean previoAprobado = this.progresoModulos.isEmpty()
                        || this.progresoModulos.get(this.progresoModulos.size() - 1).estaAprobado();
                this.progresoModulos.add(new ProgresoModulo(this, m.getId(), m.getNumeroOrden(), previoAprobado));
            }
        }
    }

    public String getCodigoCertificado() {
        return codigoCertificado;
    }

    public LocalDateTime getFechaInscripcion() {
        return fechaInscripcion;
    }

    public LocalDateTime getFechaCompletado() {
        return fechaCompletado;
    }

    public List<ProgresoModulo> getProgresoModulos() {
        return Collections.unmodifiableList(progresoModulos);
    }
}
