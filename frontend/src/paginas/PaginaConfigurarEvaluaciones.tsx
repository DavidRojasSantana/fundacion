import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import {
  apiGuardarEvaluacionModuloDocente,
  apiGuardarExamenFinalDocente,
  apiObtenerCursoGestion,
  apiObtenerEvaluacionModuloDocente,
  apiObtenerExamenFinalDocente
} from '../servicios/apiCliente';
import type {
  CursoDetalle,
  OpcionDocenteDto,
  PreguntaDocenteDto,
  TipoPreguntaAutocalificable
} from '../tipos/dominio';

function opcionesInicialesPorTipo(tipo: TipoPreguntaAutocalificable): OpcionDocenteDto[] {
  if (tipo === 'TRUE_FALSE') {
    return [
      { texto: 'Verdadero', correcta: true },
      { texto: 'Falso', correcta: false }
    ];
  }
  return [
    { texto: '', correcta: true },
    { texto: '', correcta: false }
  ];
}

export default function PaginaConfigurarEvaluaciones() {
  const { cursoId } = useParams();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const idCurso = Number(cursoId);

  const [curso, setCurso] = useState<CursoDetalle | null>(null);
  const [objetivo, setObjetivo] = useState<'FINAL' | number>(() => {
    const m = searchParams.get('moduloId');
    return m ? Number(m) : 'FINAL';
  });

  // Metadatos evaluacion
  const [puntajeMinimo, setPuntajeMinimo] = useState(70);
  const [tituloExamen, setTituloExamen] = useState('Examen Final del Curso');
  const [instrucciones, setInstrucciones] = useState('');
  const [intentosPermitidos, setIntentosPermitidos] = useState('3');
  const [preguntas, setPreguntas] = useState<PreguntaDocenteDto[]>([]);

  // Constructor de pregunta individual
  const [indiceEditar, setIndiceEditar] = useState<number | null>(null);
  const [enunciado, setEnunciado] = useState('');
  const [tipoPregunta, setTipoPregunta] = useState<TipoPreguntaAutocalificable>('SINGLE_CHOICE');
  const [opciones, setOpciones] = useState<OpcionDocenteDto[]>(opcionesInicialesPorTipo('SINGLE_CHOICE'));

  const [cargando, setCargando] = useState(true);
  const [guardando, setGuardando] = useState(false);
  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const cargarEvaluacionSeleccionada = useCallback(
    async (destino: 'FINAL' | number) => {
      setError(null);
      setMensaje(null);
      setIndiceEditar(null);
      setEnunciado('');
      setTipoPregunta('SINGLE_CHOICE');
      setOpciones(opcionesInicialesPorTipo('SINGLE_CHOICE'));

      try {
        if (destino === 'FINAL') {
          const ef = await apiObtenerExamenFinalDocente(idCurso);
          if (ef) {
            setTituloExamen(ef.titulo || 'Examen Final del Curso');
            setInstrucciones(ef.instrucciones || '');
            setPuntajeMinimo(ef.puntajeMinimo);
            setIntentosPermitidos(ef.intentosPermitidos ? String(ef.intentosPermitidos) : '');
            setPreguntas(ef.preguntas);
          } else {
            setTituloExamen('Examen Final del Curso');
            setInstrucciones('');
            setPuntajeMinimo(70);
            setIntentosPermitidos('3');
            setPreguntas([]);
          }
        } else {
          const em = await apiObtenerEvaluacionModuloDocente(idCurso, destino);
          if (em) {
            setPuntajeMinimo(em.puntajeMinimo);
            setPreguntas(em.preguntas);
          } else {
            setPuntajeMinimo(100);
            setPreguntas([]);
          }
        }
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Error al consultar la evaluación');
      }
    },
    [idCurso]
  );

  useEffect(() => {
    if (Number.isNaN(idCurso)) return;
    apiObtenerCursoGestion(idCurso)
      .then(async (c) => {
        setCurso(c);
        const paramMod = searchParams.get('moduloId');
        const inicial: 'FINAL' | number = paramMod
          ? Number(paramMod)
          : c.modulos.length > 0
            ? c.modulos[0].id
            : 'FINAL';
        setObjetivo(inicial);
        await cargarEvaluacionSeleccionada(inicial);
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'No se pudo cargar el curso'))
      .finally(() => setCargando(false));
  }, [idCurso, searchParams, cargarEvaluacionSeleccionada]);

  function cambiarTipoPregunta(nuevoTipo: TipoPreguntaAutocalificable) {
    setTipoPregunta(nuevoTipo);
    setOpciones(opcionesInicialesPorTipo(nuevoTipo));
  }

  function marcarCorrecta(idx: number) {
    if (tipoPregunta === 'MULTI_CHOICE') {
      setOpciones((prev) => prev.map((o, i) => (i === idx ? { ...o, correcta: !o.correcta } : o)));
    } else {
      setOpciones((prev) => prev.map((o, i) => ({ ...o, correcta: i === idx })));
    }
  }

  function agregarOActualizarPreguntaLocal() {
    setError(null);
    if (!enunciado.trim()) {
      setError('Debe escribir el enunciado de la pregunta');
      return;
    }
    const opcionesLimpias = opciones.map((o) => ({ texto: o.texto.trim(), correcta: o.correcta }));
    if (opcionesLimpias.length < 2 || opcionesLimpias.some((o) => !o.texto)) {
      setError('Cada pregunta debe tener al menos 2 opciones con texto');
      return;
    }
    if (!opcionesLimpias.some((o) => o.correcta)) {
      setError('Debe marcar al menos una respuesta correcta');
      return;
    }

    const nueva: PreguntaDocenteDto = {
      enunciado: enunciado.trim(),
      tipoAutocalificable: tipoPregunta,
      opciones: opcionesLimpias
    };

    if (indiceEditar !== null) {
      setPreguntas((prev) => prev.map((p, i) => (i === indiceEditar ? nueva : p)));
      setIndiceEditar(null);
    } else {
      setPreguntas((prev) => [...prev, nueva]);
    }
    setEnunciado('');
    setTipoPregunta('SINGLE_CHOICE');
    setOpciones(opcionesInicialesPorTipo('SINGLE_CHOICE'));
  }

  function cargarPreguntaParaEditar(idx: number) {
    const p = preguntas[idx];
    setIndiceEditar(idx);
    setEnunciado(p.enunciado);
    setTipoPregunta(p.tipoAutocalificable);
    setOpciones(p.opciones.map((o) => ({ ...o })));
  }

  async function manejarGuardarEvaluacion() {
    setError(null);
    setMensaje(null);
    if (preguntas.length === 0) {
      setError('Agregue al menos 1 pregunta autocalificable antes de guardar la evaluación');
      return;
    }

    setGuardando(true);
    try {
      if (objetivo === 'FINAL') {
        await apiGuardarExamenFinalDocente(idCurso, {
          titulo: tituloExamen.trim(),
          instrucciones: instrucciones.trim() || null,
          puntajeMinimo: Number(puntajeMinimo),
          intentosPermitidos: intentosPermitidos.trim() ? Number(intentosPermitidos) : null,
          preguntas
        });
        setMensaje('Examen Final guardado correctamente');
      } else {
        await apiGuardarEvaluacionModuloDocente(idCurso, objetivo, {
          puntajeMinimo: Number(puntajeMinimo),
          preguntas
        });
        const refrescado = await apiObtenerCursoGestion(idCurso);
        setCurso(refrescado);
        setMensaje('Evaluación del módulo guardada correctamente');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al guardar la evaluación');
    } finally {
      setGuardando(false);
    }
  }

  if (cargando) {
    return <div className="text-center py-12 text-sm text-slate-500">Cargando configurador de evaluaciones...</div>;
  }

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-bold uppercase text-brand-700">Configuración Autocalificable (RQ12 / CU12)</p>
          <h1 className="text-2xl font-bold text-slate-900 mt-1">{curso?.titulo}</h1>
          <p className="text-xs text-slate-500">
            Configura las preguntas por módulo (para desbloquear el siguiente) y el Examen Final del curso.
          </p>
        </div>

        <button
          type="button"
          onClick={() => navigate(`/docente/cursos/${idCurso}/modulos`)}
          className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
        >
          Volver
        </button>
      </div>

      {/* Selector de Modulo o Examen Final */}
      <div className="flex flex-wrap gap-2">
        {curso?.modulos.map((m) => (
          <button
            key={m.id}
            type="button"
            onClick={() => {
              setObjetivo(m.id);
              cargarEvaluacionSeleccionada(m.id);
            }}
            className={`px-3.5 py-2 rounded-xl text-xs font-semibold border transition ${
              objetivo === m.id
                ? 'bg-brand-600 text-white border-brand-600'
                : 'bg-white text-slate-700 border-slate-300 hover:bg-slate-50'
            }`}
          >
            Módulo {m.numeroOrden} {m.tieneEvaluacion ? '✓' : '(Sin preguntas)'}
          </button>
        ))}

        <button
          type="button"
          onClick={() => {
            setObjetivo('FINAL');
            cargarEvaluacionSeleccionada('FINAL');
          }}
          className={`px-4 py-2 rounded-xl text-xs font-bold border transition ${
            objetivo === 'FINAL'
              ? 'bg-amber-500 text-white border-amber-500'
              : 'bg-amber-50 text-amber-900 border-amber-300 hover:bg-amber-100'
          }`}
        >
          Examen Final del Curso
        </button>
      </div>

      {mensaje && (
        <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-sm text-emerald-800">
          {mensaje}
        </div>
      )}
      {error && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      {/* Parametros generales */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
        <h2 className="text-base font-bold text-slate-900">
          {objetivo === 'FINAL' ? 'Parámetros del Examen Final' : 'Parámetros de Evaluación del Módulo'}
        </h2>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          {objetivo === 'FINAL' && (
            <div className="sm:col-span-2">
              <label className="block text-xs font-semibold text-slate-700 mb-1">Título del Examen Final *</label>
              <input
                type="text"
                value={tituloExamen}
                onChange={(e) => setTituloExamen(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          )}

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              Puntaje mínimo de aprobación (%) *
            </label>
            <input
              type="number"
              min={1}
              max={100}
              value={puntajeMinimo}
              onChange={(e) => setPuntajeMinimo(Number(e.target.value))}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          {objetivo === 'FINAL' && (
            <>
              <div className="sm:col-span-2">
                <label className="block text-xs font-semibold text-slate-700 mb-1">Instrucciones (Opcional)</label>
                <input
                  type="text"
                  value={instrucciones}
                  onChange={(e) => setInstrucciones(e.target.value)}
                  placeholder="Indicaciones para el estudiante antes de iniciar..."
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">
                  Intentos permitidos (Vacío = Ilimitado)
                </label>
                <input
                  type="number"
                  min={1}
                  value={intentosPermitidos}
                  onChange={(e) => setIntentosPermitidos(e.target.value)}
                  placeholder="Ej. 3"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            </>
          )}
        </div>
      </div>

      {/* Constructor de Pregunta Autocalificable */}
      <div className="bg-white rounded-2xl border border-slate-300 p-6 shadow-sm space-y-4">
        <h3 className="text-base font-bold text-slate-900">
          {indiceEditar !== null ? `Editando Pregunta #${indiceEditar + 1}` : 'Nueva Pregunta Autocalificable'}
        </h3>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div className="sm:col-span-2">
            <label className="block text-xs font-semibold text-slate-700 mb-1">Enunciado de la pregunta *</label>
            <input
              type="text"
              value={enunciado}
              onChange={(e) => setEnunciado(e.target.value)}
              placeholder="Escribe la pregunta de verificación..."
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Tipo autocalificable *</label>
            <select
              value={tipoPregunta}
              onChange={(e) => cambiarTipoPregunta(e.target.value as TipoPreguntaAutocalificable)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              <option value="SINGLE_CHOICE">Selección múltiple (Única respuesta)</option>
              <option value="MULTI_CHOICE">Selección múltiple (Varias respuestas)</option>
              <option value="TRUE_FALSE">Verdadero / Falso</option>
            </select>
          </div>
        </div>

        <div className="space-y-2">
          <p className="text-xs font-semibold text-slate-700">
            Opciones de respuesta (Marca cuál es la correcta):
          </p>
          {opciones.map((op, idx) => (
            <div key={idx} className="flex items-center gap-3">
              <input
                type={tipoPregunta === 'MULTI_CHOICE' ? 'checkbox' : 'radio'}
                name="opcionCorrecta"
                checked={op.correcta}
                onChange={() => marcarCorrecta(idx)}
                className="h-4 w-4 text-brand-600"
              />
              <input
                type="text"
                disabled={tipoPregunta === 'TRUE_FALSE'}
                value={op.texto}
                onChange={(e) =>
                  setOpciones((prev) =>
                    prev.map((item, i) => (i === idx ? { ...item, texto: e.target.value } : item))
                  )
                }
                placeholder={`Opción ${idx + 1}`}
                className="flex-1 rounded-lg border border-slate-300 px-3 py-1.5 text-sm disabled:bg-slate-100"
              />
              {tipoPregunta !== 'TRUE_FALSE' && opciones.length > 2 && (
                <button
                  type="button"
                  onClick={() => setOpciones((prev) => prev.filter((_, i) => i !== idx))}
                  className="text-xs text-red-600 hover:underline"
                >
                  Quitar
                </button>
              )}
            </div>
          ))}

          {tipoPregunta !== 'TRUE_FALSE' && (
            <button
              type="button"
              onClick={() => setOpciones((prev) => [...prev, { texto: '', correcta: false }])}
              className="text-xs font-semibold text-brand-700 hover:underline pt-1"
            >
              + Agregar otra opción
            </button>
          )}
        </div>

        <div className="flex gap-3 pt-1">
          <button
            type="button"
            onClick={agregarOActualizarPreguntaLocal}
            className="rounded-lg bg-slate-800 hover:bg-slate-900 text-white font-semibold py-2 px-4 text-xs transition"
          >
            {indiceEditar !== null ? 'Actualizar pregunta en la lista' : 'Agregar pregunta'}
          </button>
          {indiceEditar !== null && (
            <button
              type="button"
              onClick={() => {
                setIndiceEditar(null);
                setEnunciado('');
              }}
              className="text-xs text-slate-600 underline"
            >
              Cancelar edición
            </button>
          )}
        </div>
      </div>

      {/* Lista de preguntas agregadas + Guardar evaluacion */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h3 className="text-base font-bold text-slate-900">
            Banco de Preguntas Configuradas ({preguntas.length})
          </h3>
          <div className="flex gap-3">
            <button
              type="button"
              disabled={guardando}
              onClick={manejarGuardarEvaluacion}
              className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-5 text-sm transition disabled:opacity-60"
            >
              {guardando ? 'Guardando...' : 'Guardar evaluación'}
            </button>
            <button
              type="button"
              onClick={() => navigate(`/docente/cursos/${idCurso}/modulos`)}
              className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
            >
              Volver
            </button>
          </div>
        </div>

        {preguntas.length === 0 ? (
          <p className="text-xs text-slate-500 py-4 text-center">
            Aún no hay preguntas agregadas. Usa el botón <strong>Agregar pregunta</strong> arriba y luego haz clic en{' '}
            <strong>Guardar evaluación</strong>.
          </p>
        ) : (
          <div className="space-y-3">
            {preguntas.map((p, idx) => (
              <div
                key={idx}
                className="p-4 rounded-xl border border-slate-200 bg-slate-50 flex flex-wrap items-start justify-between gap-3"
              >
                <div className="space-y-1 text-xs">
                  <p className="font-bold text-slate-900">
                    {idx + 1}. {p.enunciado}{' '}
                    <span className="font-normal text-slate-500">({p.tipoAutocalificable})</span>
                  </p>
                  <ul className="pl-4 list-disc text-slate-600">
                    {p.opciones.map((o, j) => (
                      <li key={j} className={o.correcta ? 'font-semibold text-emerald-700' : ''}>
                        {o.texto} {o.correcta ? '(Correcta)' : ''}
                      </li>
                    ))}
                  </ul>
                </div>

                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => cargarPreguntaParaEditar(idx)}
                    className="rounded border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-700"
                  >
                    Editar
                  </button>
                  <button
                    type="button"
                    onClick={() => setPreguntas((prev) => prev.filter((_, i) => i !== idx))}
                    className="rounded border border-red-300 bg-white px-2.5 py-1 text-xs font-medium text-red-700"
                  >
                    Eliminar
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
