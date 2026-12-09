import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  apiDescargarCertificadoCursoPdf,
  apiEnviarEvaluacionModulo,
  apiEnviarExamenFinal,
  apiObtenerAulaCurso,
  apiObtenerEvaluacionModuloEstudiante,
  apiObtenerExamenFinalEstudiante,
  apiObtenerModuloDesbloqueado,
  ErrorPeticionApi
} from '../servicios/apiCliente';
import type {
  CursoDetalle,
  EvaluacionEstudianteDto,
  InscripcionDetalle,
  ModuloDetalle,
  PreguntaEstudianteDto,
  ResultadoCalificacionDto
} from '../tipos/dominio';

export default function PaginaAulaCursoEstudiante() {
  const { cursoId } = useParams();
  const navigate = useNavigate();
  const idCurso = Number(cursoId);

  const [curso, setCurso] = useState<CursoDetalle | null>(null);
  const [inscripcion, setInscripcion] = useState<InscripcionDetalle | null>(null);
  const [tieneExamenFinal, setTieneExamenFinal] = useState(false);

  const [vistaActiva, setVistaActiva] = useState<'MODULO' | 'EXAMEN_FINAL'>('MODULO');
  const [moduloActivo, setModuloActivo] = useState<ModuloDetalle | null>(null);

  const [evaluacionActiva, setEvaluacionActiva] = useState<EvaluacionEstudianteDto | null>(null);
  const [respuestas, setRespuestas] = useState<Record<number, number[]>>({});
  const [resultado, setResultado] = useState<ResultadoCalificacionDto | null>(null);

  const [cargando, setCargando] = useState(true);
  const [enviandoQuiz, setEnviandoQuiz] = useState(false);
  const [descargandoCertificado, setDescargandoCertificado] = useState(false);
  const [requiereRenovarPremium, setRequiereRenovarPremium] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const refrescarEstadoAula = useCallback(async () => {
    const res = await apiObtenerAulaCurso(idCurso);
    setCurso(res.curso);
    setInscripcion(res.inscripcion);
    setTieneExamenFinal(res.tieneExamenFinal);
    return res;
  }, [idCurso]);

  const abrirModulo = useCallback(
    async (orden: number) => {
      setError(null);
      setResultado(null);
      setEvaluacionActiva(null);
      setRespuestas({});
      setVistaActiva('MODULO');

      try {
        const mod = await apiObtenerModuloDesbloqueado(idCurso, orden);
        setModuloActivo(mod);
      } catch (err) {
        if (err instanceof ErrorPeticionApi && err.codigo === 'REQUIERE_PREMIUM') {
          setRequiereRenovarPremium(true);
        }
        setError(err instanceof Error ? err.message : 'No tienes acceso a este módulo todavía');
      }
    },
    [idCurso]
  );

  useEffect(() => {
    if (Number.isNaN(idCurso)) return;
    refrescarEstadoAula()
      .then(async (res) => {
        const pendiente =
          res.inscripcion.progresoModulos.find((pm) => pm.desbloqueado && !pm.aprobado) ||
          res.inscripcion.progresoModulos.find((pm) => pm.desbloqueado);
        if (pendiente) {
          await abrirModulo(pendiente.numeroOrden);
        }
      })
      .catch((err) => {
        if (err instanceof ErrorPeticionApi && err.codigo === 'REQUIERE_PREMIUM') {
          setRequiereRenovarPremium(true);
        }
        setError(err instanceof Error ? err.message : 'Error al abrir el aula del curso');
      })
      .finally(() => setCargando(false));
  }, [idCurso, refrescarEstadoAula, abrirModulo]);

  async function iniciarEvaluacionModulo() {
    if (!moduloActivo) return;
    setError(null);
    setResultado(null);
    setRespuestas({});
    try {
      const ev = await apiObtenerEvaluacionModuloEstudiante(idCurso, moduloActivo.numeroOrden);
      setEvaluacionActiva(ev);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo cargar la evaluación del módulo');
    }
  }

  async function iniciarExamenFinal() {
    setError(null);
    setResultado(null);
    setEvaluacionActiva(null);
    setRespuestas({});
    setVistaActiva('EXAMEN_FINAL');
    try {
      const ex = await apiObtenerExamenFinalEstudiante(idCurso);
      setEvaluacionActiva(ex);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No fue posible abrir el Examen Final');
    }
  }

  function seleccionarOpcion(pregunta: PreguntaEstudianteDto, opcionId: number) {
    setRespuestas((prev) => {
      if (pregunta.tipoAutocalificable === 'MULTI_CHOICE') {
        const actuales = prev[pregunta.id] || [];
        const siguiente = actuales.includes(opcionId)
          ? actuales.filter((id) => id !== opcionId)
          : [...actuales, opcionId];
        return { ...prev, [pregunta.id]: siguiente };
      }
      return { ...prev, [pregunta.id]: [opcionId] };
    });
  }

  async function manejarEnviarRespuestas() {
    if (!evaluacionActiva) return;
    setError(null);
    setEnviandoQuiz(true);
    try {
      const res =
        vistaActiva === 'EXAMEN_FINAL'
          ? await apiEnviarExamenFinal(idCurso, respuestas)
          : await apiEnviarEvaluacionModulo(idCurso, moduloActivo!.numeroOrden, respuestas);

      setResultado(res);
      await refrescarEstadoAula();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al calificar las respuestas');
    } finally {
      setEnviandoQuiz(false);
    }
  }

  if (cargando) {
    return <div className="text-center py-12 text-sm text-slate-500">Cargando aula virtual del curso...</div>;
  }

  const totalModulos = curso?.modulos.length || 0;
  const aprobadosCount = inscripcion?.progresoModulos.filter((p) => p.aprobado).length || 0;

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-bold uppercase text-emerald-700">
            Aula Virtual · Avance Secuencial ({aprobadosCount} de {totalModulos} módulos aprobados)
          </p>
          <h1 className="text-2xl font-bold text-slate-900 mt-1">{curso?.titulo}</h1>
          <p className="text-xs text-slate-500">Docente: {curso?.nombreDocente}</p>
        </div>

        <div className="flex flex-wrap gap-2">
          <Link
            to="/asistente-ia"
            className="rounded-lg bg-purple-600 hover:bg-purple-700 text-white font-semibold py-2 px-4 text-sm transition"
          >
            Consultar Asistente IA
          </Link>
          <Link
            to={`/mensajes?cursoId=${idCurso}`}
            className="rounded-lg border border-brand-600 text-brand-700 hover:bg-sky-50 font-semibold py-2 px-4 text-sm transition"
          >
            Mensajes con el Docente
          </Link>
          <Link
            to="/cursos"
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
          >
            Volver al catálogo
          </Link>
        </div>
      </div>

      {inscripcion?.estado === 'COMPLETED' && (
        <div className="p-5 rounded-2xl bg-emerald-50 border border-emerald-300 text-sm text-emerald-950 flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="font-bold text-base">¡Curso Completado Oficialmente!</p>
            <p className="text-xs mt-0.5">
              Calificación final: <strong>{inscripcion.calificacionFinal}%</strong> · Código de verificación:{' '}
              <code>{inscripcion.codigoCertificado}</code>
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              disabled={descargandoCertificado}
              onClick={async () => {
                setError(null);
                setDescargandoCertificado(true);
                try {
                  await apiDescargarCertificadoCursoPdf(
                    idCurso,
                    inscripcion.codigoCertificado || String(idCurso)
                  );
                } catch (err) {
                  setError(err instanceof Error ? err.message : 'Error al descargar el certificado PDF');
                } finally {
                  setDescargandoCertificado(false);
                }
              }}
              className="rounded-lg bg-emerald-700 hover:bg-emerald-800 text-white font-semibold py-2 px-4 text-xs transition disabled:opacity-60"
            >
              {descargandoCertificado ? 'Generando PDF...' : 'Descargar certificado PDF'}
            </button>
            <span className="px-3 py-1.5 rounded-full bg-emerald-600 text-white text-xs font-bold">
              APROBADO
            </span>
          </div>
        </div>
      )}

      {error && (
        <div className="p-4 rounded-xl bg-amber-50 border border-amber-300 text-sm text-amber-950 flex flex-wrap items-center justify-between gap-3">
          <span>{error}</span>
          {requiereRenovarPremium && (
            <button
              type="button"
              onClick={() => navigate('/estudiante/donar')}
              className="rounded-lg bg-amber-500 hover:bg-amber-600 text-white font-semibold px-4 py-1.5 text-xs"
            >
              Ir a Donaciones
            </button>
          )}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Panel lateral: Modulos 1..N + Examen Final */}
        <aside className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-3 h-fit">
          <h2 className="text-sm font-bold uppercase tracking-wide text-slate-700">Ruta de Aprendizaje</h2>

          {curso?.modulos.map((m) => {
            const prog = inscripcion?.progresoModulos.find((p) => p.numeroOrden === m.numeroOrden);
            const desbloqueado = prog?.desbloqueado ?? false;
            const aprobado = prog?.aprobado ?? false;
            const seleccionado = vistaActiva === 'MODULO' && moduloActivo?.numeroOrden === m.numeroOrden;

            return (
              <button
                key={m.id}
                type="button"
                onClick={() => abrirModulo(m.numeroOrden)}
                className={`w-full text-left p-3.5 rounded-xl border transition flex items-start justify-between gap-2 ${
                  seleccionado
                    ? 'border-brand-600 bg-sky-50'
                    : desbloqueado
                      ? 'border-slate-200 hover:bg-slate-50'
                      : 'border-slate-200 bg-slate-100/70 opacity-75'
                }`}
              >
                <div>
                  <p className="text-xs font-bold text-slate-900">
                    Módulo {m.numeroOrden}: {m.titulo}
                  </p>
                  <p className="text-[11px] text-slate-500 mt-0.5">
                    {m.tipoClase === 'YOUTUBE' ? 'Video YouTube' : 'Sesión en Vivo'}
                    {prog?.puntajeObtenido != null ? ` · Nota: ${prog.puntajeObtenido}%` : ''}
                  </p>
                </div>
                <span
                  className={`text-[11px] font-bold shrink-0 px-2 py-0.5 rounded-full ${
                    aprobado
                      ? 'bg-emerald-100 text-emerald-800'
                      : desbloqueado
                        ? 'bg-sky-100 text-brand-700'
                        : 'bg-slate-200 text-slate-600'
                  }`}
                >
                  {aprobado ? 'Aprobado ✓' : desbloqueado ? 'Abierto' : 'Bloqueado'}
                </span>
              </button>
            );
          })}

          <div className="pt-2 border-t border-slate-200">
            <button
              type="button"
              disabled={!inscripcion?.todosModulosAprobados || !tieneExamenFinal}
              onClick={iniciarExamenFinal}
              className={`w-full rounded-xl py-3 px-4 text-xs font-bold transition ${
                vistaActiva === 'EXAMEN_FINAL'
                  ? 'bg-amber-600 text-white'
                  : inscripcion?.todosModulosAprobados && tieneExamenFinal
                    ? 'bg-amber-500 hover:bg-amber-600 text-white'
                    : 'bg-slate-100 text-slate-400 border border-slate-200 cursor-not-allowed'
              }`}
            >
              {!tieneExamenFinal
                ? 'Examen Final (Pendiente por docente)'
                : inscripcion?.todosModulosAprobados
                  ? 'Presentar Examen Final'
                  : 'Examen Final (Aprueba todos los módulos)'}
            </button>
          </div>
        </aside>

        {/* Visor Principal: Clase y Cuestionario Autocalificable */}
        <section className="lg:col-span-2 bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-5">
          {vistaActiva === 'MODULO' && moduloActivo && (
            <>
              <div>
                <span className="px-2.5 py-0.5 rounded-full text-xs font-bold bg-sky-100 text-brand-700">
                  Módulo {moduloActivo.numeroOrden}
                </span>
                <h2 className="text-xl font-bold text-slate-900 mt-2">{moduloActivo.titulo}</h2>
                <p className="text-sm text-slate-600 mt-1">{moduloActivo.descripcion}</p>
              </div>

              {moduloActivo.tipoClase === 'YOUTUBE' && moduloActivo.urlEmbed && (
                <div className="aspect-video w-full rounded-xl overflow-hidden border border-slate-200 bg-black">
                  <iframe
                    src={moduloActivo.urlEmbed}
                    title={moduloActivo.titulo}
                    allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                    allowFullScreen
                    className="w-full h-full"
                  />
                </div>
              )}

              {moduloActivo.tipoClase === 'LIVE_MEETING' && (
                <div className="p-5 rounded-xl bg-sky-50 border border-sky-200 space-y-2">
                  <p className="text-sm font-bold text-slate-900">
                    Videollamada en Vivo ({moduloActivo.plataforma === 'MEET' ? 'Google Meet' : 'Zoom'})
                  </p>
                  {moduloActivo.fechaHoraInicio && (
                    <p className="text-xs text-slate-700">
                      Fecha y hora: <strong>{moduloActivo.fechaHoraInicio.replace('T', ' ')}</strong> (
                      {moduloActivo.zonaHoraria}) · {moduloActivo.duracionMinutos} min
                    </p>
                  )}
                  {moduloActivo.enlaceReunion && (
                    <a
                      href={moduloActivo.enlaceReunion}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-block mt-2 rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold px-4 py-2 text-xs"
                    >
                      Unirse a la clase en vivo
                    </a>
                  )}
                </div>
              )}

              {!evaluacionActiva && (
                <div className="pt-2">
                  <button
                    type="button"
                    onClick={iniciarEvaluacionModulo}
                    className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-5 text-sm transition"
                  >
                    Presentar pregunta / evaluación del módulo
                  </button>
                </div>
              )}
            </>
          )}

          {/* Renderizador de Cuestionario Autocalificable (Modulo o Examen Final) */}
          {evaluacionActiva && (
            <div className="border-t border-slate-200 pt-5 space-y-5">
              <div className="bg-slate-50 p-4 rounded-xl border border-slate-200">
                <h3 className="text-base font-bold text-slate-900">{evaluacionActiva.titulo}</h3>
                {evaluacionActiva.instrucciones && (
                  <p className="text-xs text-slate-600 mt-1">{evaluacionActiva.instrucciones}</p>
                )}
                <p className="text-xs text-slate-500 mt-1">
                  Puntaje mínimo aprobatorio: <strong>{evaluacionActiva.puntajeMinimo}%</strong>
                  {evaluacionActiva.intentosPermitidos
                    ? ` · Intentos permitidos: ${evaluacionActiva.intentosPermitidos} (usados: ${inscripcion?.intentosExamen ?? 0})`
                    : ''}
                </p>
              </div>

              {resultado && (
                <div
                  className={`p-4 rounded-xl border text-sm space-y-2 ${
                    resultado.aprobado
                      ? 'bg-emerald-50 border-emerald-300 text-emerald-900'
                      : 'bg-red-50 border-red-200 text-red-900'
                  }`}
                >
                  <p className="font-bold">
                    Puntaje obtenido: {resultado.puntajeObtenido}% (Mínimo: {resultado.puntajeMinimo}%)
                  </p>
                  <p className="text-xs">{resultado.mensaje}</p>

                  {resultado.aprobado && resultado.siguienteOrdenDesbloqueado && (
                    <button
                      type="button"
                      onClick={() => abrirModulo(resultado.siguienteOrdenDesbloqueado!)}
                      className="mt-2 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white font-semibold px-4 py-1.5 text-xs"
                    >
                      Avanzar al Módulo {resultado.siguienteOrdenDesbloqueado} &rarr;
                    </button>
                  )}

                  {resultado.aprobado && !resultado.siguienteOrdenDesbloqueado && resultado.examenFinalHabilitado && vistaActiva === 'MODULO' && tieneExamenFinal && (
                    <button
                      type="button"
                      onClick={iniciarExamenFinal}
                      className="mt-2 rounded-lg bg-amber-500 hover:bg-amber-600 text-white font-semibold px-4 py-1.5 text-xs"
                    >
                      Ir al Examen Final &rarr;
                    </button>
                  )}
                </div>
              )}

              <div className="space-y-4">
                {evaluacionActiva.preguntas.map((preg, idx) => {
                  const seleccionadas = respuestas[preg.id] || [];
                  return (
                    <div key={preg.id} className="p-4 rounded-xl border border-slate-200 space-y-2.5">
                      <p className="text-sm font-semibold text-slate-900">
                        {idx + 1}. {preg.enunciado}
                      </p>
                      <div className="space-y-2">
                        {preg.opciones.map((op) => {
                          const marcada = seleccionadas.includes(op.id);
                          return (
                            <label
                              key={op.id}
                              className={`flex items-center gap-3 p-2.5 rounded-lg border text-xs cursor-pointer transition ${
                                marcada
                                  ? 'border-brand-600 bg-sky-50 font-semibold text-slate-900'
                                  : 'border-slate-200 hover:bg-slate-50 text-slate-700'
                              }`}
                            >
                              <input
                                type={preg.tipoAutocalificable === 'MULTI_CHOICE' ? 'checkbox' : 'radio'}
                                name={`preg-${preg.id}`}
                                checked={marcada}
                                onChange={() => seleccionarOpcion(preg, op.id)}
                                className="h-4 w-4 text-brand-600"
                              />
                              <span>{op.texto}</span>
                            </label>
                          );
                        })}
                      </div>
                    </div>
                  );
                })}
              </div>

              <div className="pt-2">
                <button
                  type="button"
                  disabled={enviandoQuiz}
                  onClick={manejarEnviarRespuestas}
                  className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-6 text-sm transition disabled:opacity-60"
                >
                  {enviandoQuiz ? 'Calificando automáticamente...' : 'Enviar respuestas'}
                </button>
              </div>
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
