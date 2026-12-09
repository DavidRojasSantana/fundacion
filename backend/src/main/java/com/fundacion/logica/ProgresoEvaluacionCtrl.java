package com.fundacion.logica;

import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.EvaluacionBase;
import com.fundacion.modelo.EvaluacionModulo;
import com.fundacion.modelo.ExamenFinal;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Modulo;
import com.fundacion.modelo.Pregunta;
import com.fundacion.modelo.ProgresoModulo;
import com.fundacion.modelo.Superusuario;
import com.fundacion.modelo.Usuario;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.EvaluacionDao;
import com.fundacion.persistencia.InscripcionDao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Logica de negocio para configurar evaluaciones autocalificables (CU12)
 * y ejecutar el desbloqueo secuencial 1..N + Examen Final (CU13).
 */
@Service
public class ProgresoEvaluacionCtrl {

    private final InscripcionDao inscripcionDao;
    private final CursoDao cursoDao;
    private final EvaluacionDao evaluacionDao;
    private final GeneradorPdf generadorPdf;

    public record ResultadoCalificacion(
            double puntajeObtenido,
            double puntajeMinimo,
            boolean aprobado,
            boolean cursoCompletado,
            Integer siguienteOrdenDesbloqueado,
            boolean examenFinalHabilitado,
            int intentosRealizados,
            Integer intentosPermitidos,
            String codigoCertificado,
            String mensaje
    ) {}

    public ProgresoEvaluacionCtrl(InscripcionDao inscripcionDao,
                                  CursoDao cursoDao,
                                  EvaluacionDao evaluacionDao,
                                  GeneradorPdf generadorPdf) {
        this.inscripcionDao = inscripcionDao;
        this.cursoDao = cursoDao;
        this.evaluacionDao = evaluacionDao;
        this.generadorPdf = generadorPdf;
    }

    // --- CU12: Configuracion por Docente o Superusuario ---

    @Transactional
    public EvaluacionModulo guardarEvaluacionModulo(Usuario actor, Long cursoId, Long moduloId,
                                                    double puntajeMinimo, List<Pregunta> preguntas) {
        Curso curso = obtenerCursoAutorizado(actor, cursoId);
        Modulo modulo = curso.getModulosOrdenados().stream()
                .filter(m -> m.getId().equals(moduloId))
                .findFirst()
                .orElseThrow(() -> new ExcepcionDominio("MODULO_NO_ENCONTRADO", "El modulo indicado no existe"));

        EvaluacionModulo eval = modulo.getEvaluacion();
        if (eval == null) {
            eval = new EvaluacionModulo(puntajeMinimo);
            eval.reemplazarPreguntasYPuntaje(puntajeMinimo, preguntas);
            modulo.asignarEvaluacion(eval);
        } else {
            eval.reemplazarPreguntasYPuntaje(puntajeMinimo, preguntas);
        }
        cursoDao.guardar(curso);
        inicializarEvaluacion(modulo.getEvaluacion());
        return modulo.getEvaluacion();
    }

    @Transactional(readOnly = true)
    public Optional<EvaluacionModulo> obtenerEvaluacionModuloGestion(Usuario actor, Long cursoId, Long moduloId) {
        Curso curso = obtenerCursoAutorizado(actor, cursoId);
        return curso.getModulosOrdenados().stream()
                .filter(m -> m.getId().equals(moduloId))
                .map(Modulo::getEvaluacion)
                .filter(java.util.Objects::nonNull)
                .peek(this::inicializarEvaluacion)
                .findFirst();
    }

    @Transactional
    public ExamenFinal guardarExamenFinal(Usuario actor, Long cursoId, String titulo, String instrucciones,
                                          double puntajeMinimo, Integer intentosPermitidos,
                                          List<Pregunta> preguntas) {
        obtenerCursoAutorizado(actor, cursoId);
        Optional<ExamenFinal> existente = evaluacionDao.buscarExamenFinalPorCurso(cursoId);
        ExamenFinal examen;
        if (existente.isPresent()) {
            examen = existente.get();
            examen.actualizarMetadatos(titulo, instrucciones, intentosPermitidos);
            examen.reemplazarPreguntasYPuntaje(puntajeMinimo, preguntas);
        } else {
            examen = new ExamenFinal(cursoId, titulo, instrucciones, puntajeMinimo, intentosPermitidos);
            examen.reemplazarPreguntasYPuntaje(puntajeMinimo, preguntas);
        }
        ExamenFinal guardado = (ExamenFinal) evaluacionDao.guardar(examen);
        inicializarEvaluacion(guardado);
        return guardado;
    }

    @Transactional(readOnly = true)
    public Optional<ExamenFinal> obtenerExamenFinalGestion(Usuario actor, Long cursoId) {
        obtenerCursoAutorizado(actor, cursoId);
        Optional<ExamenFinal> opt = evaluacionDao.buscarExamenFinalPorCurso(cursoId);
        opt.ifPresent(this::inicializarEvaluacion);
        return opt;
    }

    @Transactional(readOnly = true)
    public boolean cursoTieneExamenFinal(Long cursoId) {
        return evaluacionDao.buscarExamenFinalPorCurso(cursoId).isPresent();
    }

    // --- CU13: Visualizacion secuencial y autocalificacion del Estudiante ---

    @Transactional
    public Modulo obtenerModuloSiDesbloqueado(Estudiante estudiante, Long cursoId, int numeroOrden) {
        Curso curso = validarAccesoEstudianteACurso(estudiante, cursoId);
        Inscripcion inscripcion = obtenerYSincronizarInscripcion(estudiante.getId(), curso);

        if (!inscripcion.puedeAbrirModulo(numeroOrden)) {
            throw new ExcepcionDominio("MODULO_BLOQUEADO",
                    "Debe completar y aprobar el modulo anterior para desbloquear este contenido");
        }
        ProgresoModulo prog = inscripcion.getProgresoModulos().stream()
                .filter(pm -> pm.getNumeroOrden() == numeroOrden)
                .findFirst()
                .orElseThrow(() -> new ExcepcionDominio("MODULO_NO_ENCONTRADO", "El modulo no existe"));
        prog.marcarContenidoVisto();
        inscripcionDao.guardar(inscripcion);

        return curso.getModulosOrdenados().stream()
                .filter(m -> m.getNumeroOrden() == numeroOrden)
                .peek(m -> {
                    if (m.getContenido() != null) {
                        m.getContenido().obtenerRecurso();
                    }
                })
                .findFirst()
                .orElseThrow(() -> new ExcepcionDominio("MODULO_NO_ENCONTRADO", "El modulo solicitado no existe"));
    }

    @Transactional(readOnly = true)
    public EvaluacionModulo obtenerEvaluacionModuloEstudiante(Estudiante estudiante, Long cursoId, int numeroOrden) {
        Curso curso = validarAccesoEstudianteACurso(estudiante, cursoId);
        Inscripcion inscripcion = inscripcionDao.buscarPorEstudianteYCurso(estudiante.getId(), cursoId)
                .orElseThrow(() -> new ExcepcionDominio("NO_INSCRITO", "No se encuentra inscrito en este curso"));
        if (!inscripcion.puedeAbrirModulo(numeroOrden)) {
            throw new ExcepcionDominio("MODULO_BLOQUEADO",
                    "Debe completar y aprobar el modulo anterior para desbloquear este contenido");
        }
        Modulo modulo = curso.getModulosOrdenados().stream()
                .filter(m -> m.getNumeroOrden() == numeroOrden)
                .findFirst()
                .orElseThrow(() -> new ExcepcionDominio("MODULO_NO_ENCONTRADO", "El modulo no existe"));
        EvaluacionModulo eval = modulo.getEvaluacion();
        if (eval == null) {
            throw new ExcepcionDominio("SIN_EVALUACION", "Este modulo aun no tiene evaluacion configurada por el docente");
        }
        inicializarEvaluacion(eval);
        return eval;
    }

    @Transactional
    public ResultadoCalificacion presentarEvaluacionModulo(Estudiante estudiante, Long cursoId, int numeroOrden,
                                                           Map<Long, List<Long>> respuestas) {
        Curso curso = validarAccesoEstudianteACurso(estudiante, cursoId);
        Inscripcion inscripcion = obtenerYSincronizarInscripcion(estudiante.getId(), curso);

        if (!inscripcion.puedeAbrirModulo(numeroOrden)) {
            throw new ExcepcionDominio("MODULO_BLOQUEADO",
                    "No puede evaluar un modulo sin haber aprobado los anteriores");
        }

        Modulo modulo = curso.getModulosOrdenados().stream()
                .filter(m -> m.getNumeroOrden() == numeroOrden)
                .findFirst()
                .orElseThrow(() -> new ExcepcionDominio("MODULO_NO_ENCONTRADO", "El modulo no existe"));

        EvaluacionModulo eval = modulo.getEvaluacion();
        if (eval == null) {
            throw new ExcepcionDominio("SIN_EVALUACION", "El modulo aun no tiene evaluacion configurada");
        }
        inicializarEvaluacion(eval);

        double puntaje = eval.calificar(respuestas);
        boolean aprobado = eval.desbloqueaSiguiente(puntaje);

        ProgresoModulo progreso = inscripcion.getProgresoModulos().stream()
                .filter(pm -> pm.getNumeroOrden() == numeroOrden)
                .findFirst()
                .orElseThrow(() -> new ExcepcionDominio("PROGRESO_INEXISTENTE", "No existe registro de progreso"));

        progreso.registrarResultado(puntaje, aprobado);
        Integer siguienteOrden = null;
        if (aprobado) {
            inscripcion.desbloquearSiguiente(numeroOrden);
            siguienteOrden = inscripcion.getProgresoModulos().stream()
                    .filter(pm -> pm.getNumeroOrden() > numeroOrden && pm.isDesbloqueado())
                    .map(ProgresoModulo::getNumeroOrden)
                    .findFirst()
                    .orElse(null);
        }
        inscripcionDao.guardar(inscripcion);

        boolean todosAprobados = inscripcion.todosLosModulosAprobados();
        String msg = aprobado
                ? (todosAprobados
                    ? "¡Módulo aprobado! Has completado todos los módulos y desbloqueaste el Examen Final."
                    : "¡Módulo aprobado! Se ha desbloqueado el siguiente módulo.")
                : "No alcanzó el puntaje mínimo (" + eval.getPuntajeMinimo()
                  + "%). Revise nuevamente el contenido e intente de nuevo.";

        return new ResultadoCalificacion(
                puntaje, eval.getPuntajeMinimo(), aprobado,
                Inscripcion.ESTADO_COMPLETADO.equals(inscripcion.getEstado()),
                siguienteOrden, todosAprobados,
                inscripcion.getIntentosExamen(), null,
                inscripcion.getCodigoCertificado(), msg
        );
    }

    @Transactional(readOnly = true)
    public ExamenFinal obtenerExamenFinalEstudiante(Estudiante estudiante, Long cursoId) {
        validarAccesoEstudianteACurso(estudiante, cursoId);
        Inscripcion inscripcion = inscripcionDao.buscarPorEstudianteYCurso(estudiante.getId(), cursoId)
                .orElseThrow(() -> new ExcepcionDominio("NO_INSCRITO", "No se encuentra inscrito en este curso"));
        if (!inscripcion.todosLosModulosAprobados()) {
            throw new ExcepcionDominio("MODULOS_PENDIENTES",
                    "Debe completar y aprobar todos los modulos en orden antes de presentar el Examen Final");
        }
        ExamenFinal examen = evaluacionDao.buscarExamenFinalPorCurso(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("SIN_EXAMEN_FINAL",
                        "El docente aun no ha configurado el Examen Final de este curso"));
        if (!Inscripcion.ESTADO_COMPLETADO.equals(inscripcion.getEstado())
                && !examen.permiteNuevoIntento(inscripcion.getIntentosExamen())) {
            throw new ExcepcionDominio("LIMITE_INTENTOS",
                    "Ha alcanzado el limite de intentos permitidos. Contacte a su docente mediante mensajeria");
        }
        inicializarEvaluacion(examen);
        return examen;
    }

    @Transactional
    public ResultadoCalificacion presentarExamenFinal(Estudiante estudiante, Long cursoId,
                                                      Map<Long, List<Long>> respuestas) {
        Curso curso = validarAccesoEstudianteACurso(estudiante, cursoId);
        Inscripcion inscripcion = obtenerYSincronizarInscripcion(estudiante.getId(), curso);
        if (!inscripcion.todosLosModulosAprobados()) {
            throw new ExcepcionDominio("MODULOS_PENDIENTES",
                    "Debe aprobar todos los modulos antes de presentar el Examen Final");
        }

        ExamenFinal examen = evaluacionDao.buscarExamenFinalPorCurso(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("SIN_EXAMEN_FINAL", "Examen final no configurado"));

        if (!Inscripcion.ESTADO_COMPLETADO.equals(inscripcion.getEstado())
                && !examen.permiteNuevoIntento(inscripcion.getIntentosExamen())) {
            throw new ExcepcionDominio("LIMITE_INTENTOS",
                    "Ha alcanzado el limite de intentos permitidos. Contacte a su docente mediante mensajeria");
        }

        inicializarEvaluacion(examen);
        double puntaje = examen.calificar(respuestas);
        boolean aprobado = examen.aprobo(puntaje);

        inscripcion.registrarIntentoExamen(puntaje, aprobado);
        inscripcionDao.guardar(inscripcion);

        String msg;
        if (aprobado) {
            msg = "¡Felicitaciones! Aprobaste el Examen Final y completaste el curso.";
        } else if (!examen.permiteNuevoIntento(inscripcion.getIntentosExamen())) {
            msg = "No alcanzó el puntaje mínimo y ha alcanzado el límite de intentos permitidos. Contacte a su docente mediante mensajería.";
        } else {
            msg = "No alcanzó el puntaje mínimo (" + examen.getPuntajeMinimo() + "%). Puede volver a intentarlo.";
        }

        return new ResultadoCalificacion(
                puntaje, examen.getPuntajeMinimo(), aprobado,
                Inscripcion.ESTADO_COMPLETADO.equals(inscripcion.getEstado()),
                null, true,
                inscripcion.getIntentosExamen(), examen.getIntentosPermitidos(),
                inscripcion.getCodigoCertificado(), msg
        );
    }

    @Transactional(readOnly = true)
    public byte[] generarCertificadoPdfEstudiante(Estudiante estudiante, Long cursoId) {
        Curso curso = cursoDao.buscarPorId(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("CURSO_NO_ENCONTRADO", "El curso no existe"));
        Inscripcion ins = inscripcionDao.buscarPorEstudianteYCurso(estudiante.getId(), cursoId)
                .orElseThrow(() -> new ExcepcionDominio("NO_INSCRITO", "No se encuentra inscrito en este curso"));
        if (!Inscripcion.ESTADO_COMPLETADO.equals(ins.getEstado())) {
            throw new ExcepcionDominio("CERTIFICADO_NO_DISPONIBLE",
                    "Debe completar todos los modulos y aprobar el examen final para obtener el certificado");
        }
        return generadorPdf.generarCertificadoCurso(ins, estudiante.getNombreCompleto(), curso.getTitulo());
    }

    private Curso validarAccesoEstudianteACurso(Estudiante estudiante, Long cursoId) {
        Curso curso = cursoDao.buscarPorId(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("CURSO_NO_ENCONTRADO", "El curso no existe"));
        if (!estudiante.puedeAccederCurso(curso)) {
            throw new ExcepcionDominio("REQUIERE_PREMIUM",
                    "Su membresia Premium ha vencido. Renueve su donacion para continuar");
        }
        return curso;
    }

    private Inscripcion obtenerYSincronizarInscripcion(Long estudianteId, Curso curso) {
        Inscripcion ins = inscripcionDao.buscarPorEstudianteYCurso(estudianteId, curso.getId())
                .orElseThrow(() -> new ExcepcionDominio("NO_INSCRITO", "No se encuentra inscrito en este curso"));
        ins.sincronizarModulosCurso(curso);
        return ins;
    }

    private Curso obtenerCursoAutorizado(Usuario actor, Long cursoId) {
        if (actor == null || !actor.estaActivo()
                || (!(actor instanceof Docente) && !(actor instanceof Superusuario))) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Operacion exclusiva para Docentes o Superusuario");
        }
        Curso curso = cursoDao.buscarPorId(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("CURSO_NO_ENCONTRADO", "El curso no existe"));
        if (!(actor instanceof Superusuario) && !actor.getId().equals(curso.getDocenteId())) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Solo puede configurar evaluaciones de sus propios cursos");
        }
        return curso;
    }

    private void inicializarEvaluacion(EvaluacionBase eval) {
        if (eval == null) return;
        eval.getPreguntas().forEach(p -> p.getOpciones().size());
    }
}
