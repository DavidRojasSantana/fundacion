package com.fundacion.logica;

import com.fundacion.modelo.ContenidoModulo;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.LogAuditoria;
import com.fundacion.modelo.Modulo;
import com.fundacion.modelo.Superusuario;
import com.fundacion.modelo.Usuario;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.InscripcionDao;
import com.fundacion.persistencia.LogAuditoriaDao;
import com.fundacion.persistencia.UsuarioDao;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Logica de negocio para cursos, modulos YouTube/Meet/Zoom, clasificacion e inscripcion (CU07..CU11).
 */
@Service
public class CursoCtrl {

    private final CursoDao cursoDao;
    private final InscripcionDao inscripcionDao;
    private final UsuarioDao usuarioDao;
    private final LogAuditoriaDao auditoriaDao;

    public CursoCtrl(CursoDao cursoDao,
                     InscripcionDao inscripcionDao,
                     UsuarioDao usuarioDao,
                     LogAuditoriaDao auditoriaDao) {
        this.cursoDao = cursoDao;
        this.inscripcionDao = inscripcionDao;
        this.usuarioDao = usuarioDao;
        this.auditoriaDao = auditoriaDao;
    }

    @Transactional
    public Curso crearCurso(Usuario autor, String titulo, String descripcion,
                            String categoria, String modalidad, String portadaUrl) {
        validarDocenteOSuperadmin(autor);
        Curso nuevo = new Curso(autor.getId(), titulo, descripcion, categoria, modalidad);
        nuevo.actualizarInformacionBasica(titulo, descripcion, categoria, modalidad, portadaUrl);
        Curso guardado = cursoDao.guardar(nuevo);
        if (autor instanceof Superusuario) {
            auditoriaDao.guardar(new LogAuditoria(
                    autor.getId(), "CREAR_CURSO_ADMIN", "Curso:" + guardado.getId(), guardado.getTitulo()));
        }
        return guardado;
    }

    @Transactional
    public Curso editarCurso(Usuario actor, Long cursoId, String titulo, String descripcion,
                             String categoria, String modalidad, String portadaUrl) {
        Curso curso = obtenerCursoConPermisoEdicion(actor, cursoId);
        curso.actualizarInformacionBasica(titulo, descripcion, categoria, modalidad, portadaUrl);
        return cursoDao.guardar(curso);
    }

    @Transactional
    public void eliminarCurso(Usuario actor, Long cursoId) {
        Curso curso = obtenerCursoConPermisoEdicion(actor, cursoId);
        boolean tieneInscritos = !inscripcionDao.listarPorCurso(cursoId).isEmpty();
        if (tieneInscritos && !(actor instanceof Superusuario)) {
            throw new ExcepcionDominio("CURSO_CON_INSCRITOS",
                    "Este curso tiene estudiantes inscritos; solicite al Superusuario archivarlo");
        }
        cursoDao.eliminarPorId(curso.getId());
        if (actor instanceof Superusuario) {
            auditoriaDao.guardar(new LogAuditoria(
                    actor.getId(), "ELIMINAR_CURSO", "Curso:" + cursoId, curso.getTitulo()));
        }
    }

    @Transactional(readOnly = true)
    public List<Curso> listarCursosPropios(Usuario actor) {
        validarDocenteOSuperadmin(actor);
        List<Curso> lista = cursoDao.listarPorDocente(actor.getId());
        lista.forEach(this::inicializarModulos);
        return lista;
    }

    @Transactional(readOnly = true)
    public List<Curso> listarTodosParaSuperadmin(Superusuario admin) {
        if (admin == null || !admin.estaActivo()) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Operacion exclusiva del Superusuario");
        }
        List<Curso> lista = cursoDao.findAll(Sort.by(Sort.Direction.DESC, "id"));
        lista.forEach(this::inicializarModulos);
        return lista;
    }

    @Transactional(readOnly = true)
    public Curso obtenerCursoParaGestion(Usuario actor, Long cursoId) {
        Curso curso = obtenerCursoConPermisoEdicion(actor, cursoId);
        inicializarModulos(curso);
        return curso;
    }

    @Transactional
    public Curso agregarModulo(Usuario actor, Long cursoId, Modulo modulo) {
        Curso curso = obtenerCursoConPermisoEdicion(actor, cursoId);
        curso.agregarModulo(modulo);
        Curso guardado = cursoDao.guardar(curso);
        inicializarModulos(guardado);
        return guardado;
    }

    @Transactional
    public Curso editarModulo(Usuario actor, Long cursoId, Long moduloId,
                              int nuevoOrden, String nuevoTitulo, String nuevaDescripcion,
                              ContenidoModulo nuevoContenido) {
        Curso curso = obtenerCursoConPermisoEdicion(actor, cursoId);
        curso.editarModulo(moduloId, nuevoOrden, nuevoTitulo, nuevaDescripcion, nuevoContenido);
        Curso guardado = cursoDao.guardar(curso);
        inicializarModulos(guardado);
        return guardado;
    }

    @Transactional
    public Curso eliminarModulo(Usuario actor, Long cursoId, Long moduloId) {
        Curso curso = obtenerCursoConPermisoEdicion(actor, cursoId);
        curso.eliminarModulo(moduloId);
        Curso guardado = cursoDao.guardar(curso);
        inicializarModulos(guardado);
        return guardado;
    }

    @Transactional
    public Curso clasificarYPublicar(Superusuario admin, Long cursoId, String tipoAcceso, String estadoPublicacion) {
        Curso curso = cursoDao.buscarPorId(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("CURSO_NO_ENCONTRADO", "El curso no existe"));
        inicializarModulos(curso);
        curso.asignarTipoAcceso(tipoAcceso, admin);
        curso.cambiarEstadoPublicacion(estadoPublicacion, admin);
        Curso actualizado = cursoDao.guardar(curso);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "CLASIFICAR_CURSO", "Curso:" + cursoId, tipoAcceso + " / " + estadoPublicacion));
        return actualizado;
    }

    @Transactional(readOnly = true)
    public List<Curso> listarCatalogoPublicado() {
        List<Curso> publicados = cursoDao.listarPublicados();
        publicados.forEach(this::inicializarModulos);
        return publicados;
    }

    @Transactional(readOnly = true)
    public String obtenerNombreDocente(Long docenteId) {
        if (docenteId == null) {
            return "Fundacion";
        }
        return usuarioDao.buscarPorId(docenteId)
                .map(Usuario::getNombreCompleto)
                .orElse("Docente Fundacion");
    }

    @Transactional
    public Inscripcion inscribirEstudiante(Estudiante estudiante, Long cursoId) {
        Curso curso = cursoDao.buscarPorId(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("CURSO_NO_ENCONTRADO", "El curso no existe"));
        if (!curso.estaPublicado()) {
            throw new ExcepcionDominio("CURSO_NO_PUBLICADO", "El curso aun no se encuentra publicado");
        }
        Optional<Inscripcion> previa = inscripcionDao.buscarPorEstudianteYCurso(estudiante.getId(), cursoId);
        if (previa.isPresent()) {
            throw new ExcepcionDominio("YA_INSCRITO", "Ya se encuentra inscrito en este curso");
        }
        if (!estudiante.puedeAccederCurso(curso)) {
            throw new ExcepcionDominio("REQUIERE_PREMIUM",
                    "Este curso es exclusivo para usuarios Premium. Realice una donacion mensual para acceder");
        }
        Inscripcion nueva = new Inscripcion(estudiante.getId(), curso);
        return inscripcionDao.guardar(nueva);
    }

    @Transactional(readOnly = true)
    public List<Inscripcion> listarInscripcionesDeEstudiante(Estudiante estudiante) {
        List<Inscripcion> lista = inscripcionDao.findByEstudianteIdOrderByIdDesc(estudiante.getId());
        lista.forEach(i -> i.getProgresoModulos().size());
        return lista;
    }

    @Transactional(readOnly = true)
    public Inscripcion obtenerInscripcionEstudiante(Estudiante estudiante, Long cursoId) {
        Inscripcion ins = inscripcionDao.buscarPorEstudianteYCurso(estudiante.getId(), cursoId)
                .orElseThrow(() -> new ExcepcionDominio("NO_INSCRITO", "No se encuentra inscrito en este curso"));
        ins.getProgresoModulos().size();
        return ins;
    }

    @Transactional(readOnly = true)
    public Curso obtenerCursoPublicadoPorId(Long cursoId) {
        Curso curso = cursoDao.buscarPorId(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("CURSO_NO_ENCONTRADO", "El curso no existe"));
        if (!curso.estaPublicado()) {
            throw new ExcepcionDominio("CURSO_NO_PUBLICADO", "El curso no se encuentra disponible");
        }
        inicializarModulos(curso);
        return curso;
    }

    public record SeguimientoAlumnoCurso(
            Long inscripcionId,
            Long estudianteId,
            String nombreEstudiante,
            String correoEstudiante,
            String tipoMembresia,
            String estadoCurso,
            int modulosAprobados,
            int totalModulos,
            int moduloActual,
            double porcentajeAvance,
            Double calificacionFinal,
            int intentosExamen,
            List<com.fundacion.modelo.ProgresoModulo> desgloseModulos
    ) {}

    @Transactional(readOnly = true)
    public List<SeguimientoAlumnoCurso> obtenerSeguimientoEstudiantesCurso(Usuario actor, Long cursoId) {
        Curso curso = obtenerCursoConPermisoEdicion(actor, cursoId);
        int totalModulos = curso.getModulosOrdenados().size();
        List<Inscripcion> inscripciones = inscripcionDao.listarPorCurso(cursoId);

        return inscripciones.stream().map(ins -> {
            ins.getProgresoModulos().size();
            var usrOpt = usuarioDao.buscarPorId(ins.getEstudianteId());
            String nombre = usrOpt.map(Usuario::getNombreCompleto).orElse("Estudiante #" + ins.getEstudianteId());
            String correo = usrOpt.map(Usuario::getCorreo).orElse("-");
            String memb = usrOpt.filter(Estudiante.class::isInstance)
                    .map(u -> ((Estudiante) u).getTipoMembresia())
                    .orElse("GENERAL");

            int aprobados = (int) ins.getProgresoModulos().stream()
                    .filter(com.fundacion.modelo.ProgresoModulo::estaAprobado)
                    .count();
            int modActual = ins.getProgresoModulos().stream()
                    .filter(pm -> pm.isDesbloqueado() && !pm.estaAprobado())
                    .map(com.fundacion.modelo.ProgresoModulo::getNumeroOrden)
                    .findFirst()
                    .orElse(totalModulos > 0 ? totalModulos : 1);
            double avance = totalModulos == 0
                    ? 0.0
                    : Math.round(((double) aprobados / totalModulos) * 10000.0) / 100.0;

            return new SeguimientoAlumnoCurso(
                    ins.getId(), ins.getEstudianteId(), nombre, correo, memb,
                    ins.getEstado(), aprobados, totalModulos, modActual, avance,
                    ins.getCalificacionFinal(), ins.getIntentosExamen(), ins.getProgresoModulos()
            );
        }).toList();
    }

    private void inicializarModulos(Curso curso) {
        curso.getModulosOrdenados().forEach(m -> {
            if (m.getContenido() != null) {
                m.getContenido().obtenerRecurso();
            }
        });
    }

    private Curso obtenerCursoConPermisoEdicion(Usuario actor, Long cursoId) {
        validarDocenteOSuperadmin(actor);
        Curso curso = cursoDao.buscarPorId(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("CURSO_NO_ENCONTRADO", "El curso solicitado no existe"));
        if (!(actor instanceof Superusuario) && !actor.getId().equals(curso.getDocenteId())) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Solo puede gestionar cursos de su autoria");
        }
        return curso;
    }

    private void validarDocenteOSuperadmin(Usuario actor) {
        if (actor == null || !actor.estaActivo()
                || (!(actor instanceof Docente) && !(actor instanceof Superusuario))) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Operacion permitida solo para Docentes o Superusuario");
        }
    }
}
