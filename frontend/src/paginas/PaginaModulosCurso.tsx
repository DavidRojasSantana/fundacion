import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import {
  apiAgregarModulo,
  apiEditarModulo,
  apiEliminarModulo,
  apiObtenerCursoGestion
} from '../servicios/apiCliente';
import type { CursoDetalle, ModuloDetalle, PlataformaVivo, TipoClaseModulo } from '../tipos/dominio';

export default function PaginaModulosCurso() {
  const { cursoId } = useParams();
  const navigate = useNavigate();
  const { usuario } = usarSesion();

  const idCurso = Number(cursoId);
  const [curso, setCurso] = useState<CursoDetalle | null>(null);
  const [cargando, setCargando] = useState(true);

  const [moduloEditar, setModuloEditar] = useState<ModuloDetalle | null>(null);
  const [numeroOrden, setNumeroOrden] = useState(1);
  const [titulo, setTitulo] = useState('');
  const [descripcion, setDescripcion] = useState('');
  const [tipoClase, setTipoClase] = useState<TipoClaseModulo>('YOUTUBE');
  const [duracionMinutos, setDuracionMinutos] = useState('');

  const [urlYoutube, setUrlYoutube] = useState('');
  const [plataforma, setPlataforma] = useState<PlataformaVivo>('MEET');
  const [enlaceReunion, setEnlaceReunion] = useState('');
  const [fechaHoraInicio, setFechaHoraInicio] = useState('');
  const [zonaHoraria, setZonaHoraria] = useState('America/Bogota');

  const [guardando, setGuardando] = useState(false);
  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const cargarCurso = useCallback(async () => {
    setCargando(true);
    setError(null);
    try {
      const c = await apiObtenerCursoGestion(idCurso);
      setCurso(c);
      setNumeroOrden((c.modulos.length || 0) + 1);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No fue posible cargar el curso');
    } finally {
      setCargando(false);
    }
  }, [idCurso]);

  useEffect(() => {
    if (!Number.isNaN(idCurso)) {
      cargarCurso();
    }
  }, [cargarCurso, idCurso]);

  function resetFormulario(siguienteOrden: number) {
    setModuloEditar(null);
    setNumeroOrden(siguienteOrden);
    setTitulo('');
    setDescripcion('');
    setTipoClase('YOUTUBE');
    setDuracionMinutos('');
    setUrlYoutube('');
    setPlataforma('MEET');
    setEnlaceReunion('');
    setFechaHoraInicio('');
    setZonaHoraria('America/Bogota');
  }

  function cargarEnEdicion(m: ModuloDetalle) {
    setModuloEditar(m);
    setNumeroOrden(m.numeroOrden);
    setTitulo(m.titulo);
    setDescripcion(m.descripcion);
    setTipoClase(m.tipoClase);
    setDuracionMinutos(m.duracionMinutos ? String(m.duracionMinutos) : '');
    setUrlYoutube(m.urlYoutube || '');
    setPlataforma(m.plataforma || 'MEET');
    setEnlaceReunion(m.enlaceReunion || '');
    setFechaHoraInicio(m.fechaHoraInicio ? m.fechaHoraInicio.slice(0, 16) : '');
    setZonaHoraria(m.zonaHoraria || 'America/Bogota');
    setError(null);
    setMensaje(null);
  }

  async function manejarGuardarModulo(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMensaje(null);
    setGuardando(true);

    try {
      const payload = {
        numeroOrden: Number(numeroOrden),
        titulo: titulo.trim(),
        descripcion: descripcion.trim(),
        tipoClase,
        duracionMinutos: duracionMinutos ? Number(duracionMinutos) : null,
        urlYoutube: tipoClase === 'YOUTUBE' ? urlYoutube.trim() : null,
        plataforma: tipoClase === 'LIVE_MEETING' ? plataforma : null,
        enlaceReunion: tipoClase === 'LIVE_MEETING' ? enlaceReunion.trim() : null,
        fechaHoraInicio:
          tipoClase === 'LIVE_MEETING' && fechaHoraInicio ? `${fechaHoraInicio}:00` : null,
        zonaHoraria: tipoClase === 'LIVE_MEETING' ? zonaHoraria.trim() : null
      };

      const actualizado = moduloEditar
        ? await apiEditarModulo(idCurso, moduloEditar.id, payload)
        : await apiAgregarModulo(idCurso, payload);

      setCurso(actualizado);
      setMensaje(moduloEditar ? 'Módulo actualizado correctamente' : 'Módulo agregado en orden ascendente');
      resetFormulario(actualizado.modulos.length + 1);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al guardar el módulo');
    } finally {
      setGuardando(false);
    }
  }

  async function manejarEliminarModulo(moduloId: number) {
    setError(null);
    setMensaje(null);
    try {
      const actualizado = await apiEliminarModulo(idCurso, moduloId);
      setCurso(actualizado);
      setMensaje('Módulo eliminado del curso');
      resetFormulario(actualizado.modulos.length + 1);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No fue posible eliminar el módulo');
    }
  }

  const rutaVolver = usuario?.rol === 'SUPERADMIN' ? '/superadmin/cursos' : '/docente';

  if (cargando) {
    return <div className="text-center py-12 text-sm text-slate-500">Cargando módulos del curso...</div>;
  }

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-bold uppercase text-brand-700">Gestión de Módulos (Orden Ascendente 1..N)</p>
          <h1 className="text-2xl font-bold text-slate-900 mt-1">{curso?.titulo || 'Curso'}</h1>
          <p className="text-xs text-slate-500">
            Modalidad: {curso?.modalidad} · Módulos actuales: {curso?.cantidadModulos ?? 0}
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => navigate(`/docente/cursos/${idCurso}/evaluaciones`)}
            className="rounded-lg bg-amber-500 hover:bg-amber-600 text-white font-semibold py-2 px-4 text-sm transition"
          >
            Configurar Evaluaciones y Examen Final
          </button>
          <button
            type="button"
            onClick={() => navigate(rutaVolver)}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
          >
            Volver al curso
          </button>
        </div>
      </div>

      {mensaje && (
        <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-sm text-emerald-800">
          {mensaje}
        </div>
      )}
      {error && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      {/* Formulario RQ09: YouTube o Google Meet / Zoom */}
      <form
        onSubmit={manejarGuardarModulo}
        className="bg-white rounded-2xl border border-slate-300 p-6 shadow-sm space-y-4"
      >
        <div className="flex items-center justify-between border-b border-slate-200 pb-2.5">
          <h2 className="text-base font-bold text-slate-900">
            {moduloEditar ? `Editando Módulo #${moduloEditar.numeroOrden}` : 'Agregar Nuevo Módulo'}
          </h2>
          {moduloEditar && (
            <button
              type="button"
              onClick={() => resetFormulario((curso?.modulos.length || 0) + 1)}
              className="text-xs text-brand-700 underline font-semibold"
            >
              Cancelar edición
            </button>
          )}
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Número de orden *</label>
            <input
              type="number"
              min={1}
              required
              value={numeroOrden}
              onChange={(e) => setNumeroOrden(Number(e.target.value))}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="sm:col-span-2">
            <label className="block text-xs font-semibold text-slate-700 mb-1">Título del módulo *</label>
            <input
              type="text"
              required
              value={titulo}
              onChange={(e) => setTitulo(e.target.value)}
              placeholder="Ej. Módulo 1: Fundamentos fonéticos"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Tipo de clase *</label>
            <select
              value={tipoClase}
              onChange={(e) => setTipoClase(e.target.value as TipoClaseModulo)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              <option value="YOUTUBE">Video YouTube</option>
              <option value="LIVE_MEETING">Videollamada en Vivo</option>
            </select>
          </div>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Descripción del contenido *</label>
          <textarea
            required
            rows={2}
            value={descripcion}
            onChange={(e) => setDescripcion(e.target.value)}
            placeholder="Explica qué verá y practicará el estudiante en este módulo..."
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        {tipoClase === 'YOUTUBE' ? (
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 bg-slate-50 p-4 rounded-xl border border-slate-200">
            <div className="sm:col-span-2">
              <label className="block text-xs font-semibold text-slate-700 mb-1">Enlace de YouTube *</label>
              <input
                type="url"
                required
                value={urlYoutube}
                onChange={(e) => setUrlYoutube(e.target.value)}
                placeholder="https://www.youtube.com/watch?v=dQw4w9WgXcQ"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Duración en minutos (Opcional)</label>
              <input
                type="number"
                min={1}
                value={duracionMinutos}
                onChange={(e) => setDuracionMinutos(e.target.value)}
                placeholder="Ej. 20"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              />
            </div>
          </div>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3 bg-sky-50/70 p-4 rounded-xl border border-sky-200">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Plataforma *</label>
              <select
                value={plataforma}
                onChange={(e) => setPlataforma(e.target.value as PlataformaVivo)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              >
                <option value="MEET">Google Meet</option>
                <option value="ZOOM">Zoom</option>
              </select>
            </div>
            <div className="lg:col-span-2">
              <label className="block text-xs font-semibold text-slate-700 mb-1">Enlace de la reunión *</label>
              <input
                type="url"
                required
                value={enlaceReunion}
                onChange={(e) => setEnlaceReunion(e.target.value)}
                placeholder={
                  plataforma === 'MEET' ? 'https://meet.google.com/abc-defg-hij' : 'https://zoom.us/j/123456789'
                }
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Fecha y hora *</label>
              <input
                type="datetime-local"
                required
                value={fechaHoraInicio}
                onChange={(e) => setFechaHoraInicio(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              />
            </div>
            <div className="grid grid-cols-2 gap-2">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Minutos *</label>
                <input
                  type="number"
                  min={1}
                  required
                  value={duracionMinutos}
                  onChange={(e) => setDuracionMinutos(e.target.value)}
                  placeholder="60"
                  className="w-full rounded-lg border border-slate-300 px-2.5 py-2 text-sm bg-white"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Zona *</label>
                <input
                  type="text"
                  required
                  value={zonaHoraria}
                  onChange={(e) => setZonaHoraria(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-2.5 py-2 text-sm bg-white"
                />
              </div>
            </div>
          </div>
        )}

        <div className="flex flex-wrap gap-3 pt-1">
          <button
            type="submit"
            disabled={guardando}
            className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-5 text-sm transition disabled:opacity-60"
          >
            {guardando ? 'Guardando...' : 'Guardar módulo'}
          </button>
          <button
            type="button"
            onClick={() => navigate(rutaVolver)}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
          >
            Volver al curso
          </button>
        </div>
      </form>

      {/* Lista ordenada de modulos */}
      <div className="space-y-3">
        <h3 className="text-base font-bold text-slate-900">Secuencia Actual de Módulos</h3>
        {!curso || curso.modulos.length === 0 ? (
          <div className="bg-white rounded-xl border border-slate-200 p-6 text-sm text-slate-500 text-center">
            Este curso aún no tiene módulos. Agrega el Módulo 1 arriba.
          </div>
        ) : (
          curso.modulos.map((m) => (
            <div
              key={m.id}
              className="bg-white rounded-xl border border-slate-200 p-4 shadow-sm flex flex-wrap items-center justify-between gap-4"
            >
              <div className="space-y-1">
                <div className="flex items-center gap-2">
                  <span className="inline-flex h-6 w-6 items-center justify-center rounded-full bg-brand-600 text-white text-xs font-bold">
                    {m.numeroOrden}
                  </span>
                  <p className="font-semibold text-slate-900 text-sm">{m.titulo}</p>
                  <span className="px-2 py-0.5 rounded text-xs font-semibold bg-slate-100 text-slate-700">
                    {m.tipoClase === 'YOUTUBE' ? 'YouTube' : `${m.plataforma} en Vivo`}
                  </span>
                </div>
                <p className="text-xs text-slate-600">{m.descripcion}</p>
                <p className="text-xs text-slate-400">
                  {m.tipoClase === 'YOUTUBE' ? m.urlYoutube : `${m.enlaceReunion} · ${m.fechaHoraInicio || ''}`}
                </p>
              </div>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => navigate(`/docente/cursos/${idCurso}/evaluaciones?moduloId=${m.id}`)}
                  className={`rounded border px-3 py-1.5 text-xs font-semibold ${
                    m.tieneEvaluacion
                      ? 'border-emerald-300 bg-emerald-50 text-emerald-800'
                      : 'border-amber-300 bg-amber-50 text-amber-900'
                  }`}
                >
                  {m.tieneEvaluacion ? 'Evaluación ✓' : '+ Pregunta'}
                </button>
                <button
                  type="button"
                  onClick={() => cargarEnEdicion(m)}
                  className="rounded border border-slate-300 hover:bg-slate-100 px-3 py-1.5 text-xs font-medium text-slate-700"
                >
                  Editar
                </button>
                <button
                  type="button"
                  onClick={() => manejarEliminarModulo(m.id)}
                  className="rounded border border-red-300 hover:bg-red-50 px-3 py-1.5 text-xs font-medium text-red-700"
                >
                  Eliminar
                </button>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}
