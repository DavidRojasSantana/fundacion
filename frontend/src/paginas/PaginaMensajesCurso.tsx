import { useCallback, useEffect, useMemo, useState, type ChangeEvent, type FormEvent } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { rutaInicialPorRol, usarSesion } from '../contexto/SesionContext';
import {
  apiAbrirComprobanteProtegido,
  apiEnviarMensajeCurso,
  apiListarContactosMensajeria,
  apiListarMensajesPorCurso,
  apiSubirAdjuntoMensaje
} from '../servicios/apiCliente';
import type { ContactoMensajeriaDto, MensajeCursoDto } from '../tipos/dominio';

export default function PaginaMensajesCurso() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { usuario } = usarSesion();

  const [contactos, setContactos] = useState<ContactoMensajeriaDto[]>([]);
  const [cursoIdSeleccionado, setCursoIdSeleccionado] = useState<number | null>(null);
  const [mensajes, setMensajes] = useState<MensajeCursoDto[]>([]);

  const [destinatarioId, setDestinatarioId] = useState<number | ''>('');
  const [asunto, setAsunto] = useState('');
  const [contenido, setContenido] = useState('');
  const [adjuntoUrl, setAdjuntoUrl] = useState<string | null>(null);
  const [nombreAdjunto, setNombreAdjunto] = useState('');

  const [cargando, setCargando] = useState(true);
  const [subiendoAdjunto, setSubiendoAdjunto] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const [avisoExito, setAvisoExito] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const cursosDisponibles = useMemo(() => {
    const mapa = new Map<number, string>();
    contactos.forEach((c) => mapa.set(c.cursoId, c.tituloCurso));
    return Array.from(mapa.entries()).map(([id, titulo]) => ({ id, titulo }));
  }, [contactos]);

  const destinatariosDelCurso = useMemo(() => {
    if (!cursoIdSeleccionado) return [];
    return contactos.filter((c) => c.cursoId === cursoIdSeleccionado);
  }, [contactos, cursoIdSeleccionado]);

  const cargarHiloCurso = useCallback(async (idCurso: number) => {
    try {
      const lista = await apiListarMensajesPorCurso(idCurso);
      setMensajes(lista);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al cargar los mensajes del curso');
    }
  }, []);

  useEffect(() => {
    apiListarContactosMensajeria()
      .then(async (lista) => {
        setContactos(lista);
        const paramCurso = searchParams.get('cursoId');
        const paramDest = searchParams.get('destinatarioId');
        const cursoInicial = paramCurso
          ? Number(paramCurso)
          : lista.length > 0
            ? lista[0].cursoId
            : null;
        if (cursoInicial) {
          setCursoIdSeleccionado(cursoInicial);
          const delCurso = lista.filter((c) => c.cursoId === cursoInicial);
          if (paramDest) {
            setDestinatarioId(Number(paramDest));
          } else if (delCurso.length > 0) {
            setDestinatarioId(delCurso[0].destinatarioId);
          }
          await cargarHiloCurso(cursoInicial);
        }
      })
      .catch(() => setError('No fue posible cargar tus cursos para mensajería'))
      .finally(() => setCargando(false));
  }, [searchParams, cargarHiloCurso]);

  async function manejarCambioCurso(nuevoCursoId: number) {
    setCursoIdSeleccionado(nuevoCursoId);
    setAvisoExito(null);
    setError(null);
    const delCurso = contactos.filter((c) => c.cursoId === nuevoCursoId);
    setDestinatarioId(delCurso.length > 0 ? delCurso[0].destinatarioId : '');
    await cargarHiloCurso(nuevoCursoId);
  }

  async function manejarArchivoAdjunto(e: ChangeEvent<HTMLInputElement>) {
    const archivo = e.target.files?.[0];
    if (!archivo) return;
    setError(null);

    if (archivo.size > 5 * 1024 * 1024) {
      setError('Solo se permiten archivos PDF, JPG o PNG de máximo 5 MB');
      e.target.value = '';
      return;
    }

    setSubiendoAdjunto(true);
    try {
      const res = await apiSubirAdjuntoMensaje(archivo);
      setAdjuntoUrl(res.adjuntoUrl);
      setNombreAdjunto(archivo.name);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al adjuntar archivo');
      e.target.value = '';
    } finally {
      setSubiendoAdjunto(false);
    }
  }

  function prepararRespuesta(m: MensajeCursoDto) {
    if (!usuario) return;
    const otroId = m.remitenteId === usuario.id ? m.destinatarioId : m.remitenteId;
    setDestinatarioId(otroId);
    setAsunto(m.asunto.startsWith('Re: ') ? m.asunto : `Re: ${m.asunto}`.slice(0, 120));
    window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' });
  }

  async function manejarEnviar(e: FormEvent) {
    e.preventDefault();
    if (!cursoIdSeleccionado || !destinatarioId) {
      setError('Seleccione un curso y un destinatario válido');
      return;
    }
    setError(null);
    setAvisoExito(null);
    setEnviando(true);
    try {
      await apiEnviarMensajeCurso({
        cursoId: cursoIdSeleccionado,
        destinatarioId: Number(destinatarioId),
        asunto: asunto.trim(),
        contenido: contenido.trim(),
        adjuntoUrl
      });
      setAsunto('');
      setContenido('');
      setAdjuntoUrl(null);
      setNombreAdjunto('');
      setAvisoExito('Mensaje enviado correctamente');
      await cargarHiloCurso(cursoIdSeleccionado);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al enviar el mensaje');
    } finally {
      setEnviando(false);
    }
  }

  if (!usuario) return null;

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-sky-100 text-brand-700">
            MENSAJERÍA INTERNA ASÍNCRONA POR CURSO (RQ20 / CU17)
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">Comunicación Estudiante &harr; Docente</h1>
          <p className="text-xs text-slate-500">
            Resuelve dudas académicas organizadas por curso con soporte de archivos adjuntos (PDF/JPG/PNG máx. 5 MB).
          </p>
        </div>

        <button
          type="button"
          onClick={() => navigate(rutaInicialPorRol(usuario.rol))}
          className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm"
        >
          Salir
        </button>
      </div>

      {avisoExito && (
        <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-sm text-emerald-800">
          {avisoExito}
        </div>
      )}
      {error && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      {cargando ? (
        <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-500">
          Cargando bandeja de mensajería...
        </div>
      ) : cursosDisponibles.length === 0 ? (
        <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-600">
          {usuario.rol === 'ESTUDIANTE'
            ? 'Inscríbete primero en un curso del catálogo para poder enviar mensajes a tu docente.'
            : 'Aún no tienes cursos con estudiantes inscritos para iniciar conversaciones.'}
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Selector de cursos */}
          <aside className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-2.5 h-fit">
            <h2 className="text-xs font-bold uppercase tracking-wide text-slate-600">Mis Cursos Activos</h2>
            {cursosDisponibles.map((c) => (
              <button
                key={c.id}
                type="button"
                onClick={() => manejarCambioCurso(c.id)}
                className={`w-full text-left p-3 rounded-xl border text-xs font-semibold transition ${
                  cursoIdSeleccionado === c.id
                    ? 'border-brand-600 bg-sky-50 text-brand-900'
                    : 'border-slate-200 hover:bg-slate-50 text-slate-700'
                }`}
              >
                {c.titulo}
              </button>
            ))}
          </aside>

          {/* Hilo de mensajes + Redaccion */}
          <section className="lg:col-span-2 space-y-6">
            <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
              <h2 className="text-base font-bold text-slate-900">Hilo de Mensajes del Curso</h2>

              {mensajes.length === 0 ? (
                <p className="text-xs text-slate-500 py-6 text-center">
                  No hay mensajes todavía en este curso. Redacta el primero abajo.
                </p>
              ) : (
                <div className="space-y-3 max-h-96 overflow-y-auto pr-1">
                  {mensajes.map((m) => {
                    const esMio = m.remitenteId === usuario.id;
                    return (
                      <article
                        key={m.id}
                        className={`p-4 rounded-xl border text-xs space-y-1.5 ${
                          esMio ? 'bg-sky-50/70 border-sky-200' : 'bg-slate-50 border-slate-200'
                        }`}
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <p className="font-bold text-slate-900">
                            {m.asunto}{' '}
                            <span className="font-normal text-slate-500">
                              · De {m.nombreRemitente} para {m.nombreDestinatario}
                            </span>
                          </p>
                          <div className="flex items-center gap-2">
                            <span
                              className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                                m.leido ? 'bg-emerald-100 text-emerald-800' : 'bg-amber-100 text-amber-900'
                              }`}
                            >
                              {m.leido ? 'Leído' : 'No leído'}
                            </span>
                            <span className="text-[11px] text-slate-400">
                              {m.fechaEnvio.slice(0, 16).replace('T', ' ')}
                            </span>
                          </div>
                        </div>

                        <p className="text-slate-700 whitespace-pre-line">{m.contenido}</p>

                        <div className="flex items-center justify-between pt-1">
                          {m.adjuntoUrl ? (
                            <button
                              type="button"
                              onClick={() => apiAbrirComprobanteProtegido(m.adjuntoUrl!)}
                              className="text-brand-700 underline font-semibold"
                            >
                              Ver archivo adjunto
                            </button>
                          ) : (
                            <span />
                          )}

                          <button
                            type="button"
                            onClick={() => prepararRespuesta(m)}
                            className="rounded border border-slate-300 bg-white hover:bg-slate-100 px-2.5 py-1 font-semibold text-slate-700"
                          >
                            Responder
                          </button>
                        </div>
                      </article>
                    );
                  })}
                </div>
              )}
            </div>

            {/* Formulario Redactar Mensaje */}
            <form
              onSubmit={manejarEnviar}
              className="bg-white rounded-2xl border border-slate-300 p-6 shadow-sm space-y-4"
            >
              <h3 className="text-base font-bold text-slate-900">Redactar / Responder Mensaje</h3>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">Destinatario *</label>
                  <select
                    required
                    value={destinatarioId}
                    onChange={(e) => setDestinatarioId(Number(e.target.value))}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  >
                    {destinatariosDelCurso.map((d) => (
                      <option key={d.destinatarioId} value={d.destinatarioId}>
                        {d.nombreDestinatario} ({d.rolDestinatario})
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">Asunto (Máx. 120) *</label>
                  <input
                    type="text"
                    required
                    maxLength={120}
                    value={asunto}
                    onChange={(e) => setAsunto(e.target.value)}
                    placeholder="Ej. Consulta sobre el ejercicio del Módulo 2"
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">
                  Mensaje (Máx. 2000 caracteres) *
                </label>
                <textarea
                  required
                  rows={3}
                  maxLength={2000}
                  value={contenido}
                  onChange={(e) => setContenido(e.target.value)}
                  placeholder="Escribe tu mensaje con claridad..."
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">
                  Archivo adjunto opcional (PDF, JPG o PNG · Máx. 5 MB)
                </label>
                <input
                  type="file"
                  accept="application/pdf,image/jpeg,image/png"
                  onChange={manejarArchivoAdjunto}
                  className="block w-full text-xs text-slate-600 file:mr-3 file:py-1.5 file:px-3 file:rounded-md file:border-0 file:text-xs file:font-semibold file:bg-slate-700 file:text-white"
                />
                {subiendoAdjunto && <p className="text-xs text-slate-500 mt-1">Subiendo adjunto...</p>}
                {nombreAdjunto && (
                  <p className="text-xs text-emerald-700 font-semibold mt-1">Adjunto cargado: {nombreAdjunto}</p>
                )}
              </div>

              <div className="flex gap-3 pt-1">
                <button
                  type="submit"
                  disabled={enviando || subiendoAdjunto}
                  className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-5 text-sm transition disabled:opacity-60"
                >
                  {enviando ? 'Enviando...' : 'Enviar mensaje'}
                </button>
                <button
                  type="button"
                  onClick={() => navigate(rutaInicialPorRol(usuario.rol))}
                  className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm"
                >
                  Salir
                </button>
              </div>
            </form>
          </section>
        </div>
      )}
    </div>
  );
}
