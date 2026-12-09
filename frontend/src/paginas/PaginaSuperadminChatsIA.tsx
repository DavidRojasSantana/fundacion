import { useCallback, useEffect, useState, type ChangeEvent, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import {
  apiCrearChatIaAdmin,
  apiEditarChatIaAdmin,
  apiEliminarChatIaAdmin,
  apiEliminarDocumentoChatIa,
  apiGuardarConfigMotorIa,
  apiListarChatsIaAdmin,
  apiListarDocumentosChatIa,
  apiObtenerEstadoMotorIa,
  apiReindexarChatIa,
  apiSubirDocumentoChatIa
} from '../servicios/apiCliente';
import type { ChatIADto, DocumentoIADto, EstadoMotorIADto, TipoAccesoCurso } from '../tipos/dominio';

const DISCLAIMER_DEFECTO =
  'AVISO IMPORTANTE: Esta herramienta de Inteligencia Artificial ofrece únicamente orientación informativa preliminar y NO reemplaza la consulta, evaluación ni diagnóstico de un profesional especialista.';

export default function PaginaSuperadminChatsIA() {
  const navigate = useNavigate();
  const { cerrarSesionContexto } = usarSesion();

  const [chats, setChats] = useState<ChatIADto[]>([]);
  const [chatSeleccionado, setChatSeleccionado] = useState<ChatIADto | null>(null);
  const [documentos, setDocumentos] = useState<DocumentoIADto[]>([]);

  // Formulario Chat IA
  const [editandoId, setEditandoId] = useState<number | null>(null);
  const [nombre, setNombre] = useState('');
  const [especialidad, setEspecialidad] = useState('');
  const [descripcion, setDescripcion] = useState('');
  const [tipoAcceso, setTipoAcceso] = useState<TipoAccesoCurso>('GRATUITO');
  const [textoDisclaimer, setTextoDisclaimer] = useState(DISCLAIMER_DEFECTO);
  const [activo, setActivo] = useState(true);

  const [cargando, setCargando] = useState(true);
  const [procesando, setProcesando] = useState(false);
  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  // Motor Conversacional Hibrido (Gemini API + Respaldo Local)
  const [estadoMotor, setEstadoMotor] = useState<EstadoMotorIADto | null>(null);
  const [geminiApiKeyInput, setGeminiApiKeyInput] = useState('');
  const [modeloGeminiInput, setModeloGeminiInput] = useState('gemini-2.5-flash');
  const [guardandoMotor, setGuardandoMotor] = useState(false);

  const cargarDocumentos = useCallback(async (idChat: number) => {
    try {
      const docs = await apiListarDocumentosChatIa(idChat);
      setDocumentos(docs);
    } catch {
      setDocumentos([]);
    }
  }, []);

  const cargarChats = useCallback(async () => {
    setCargando(true);
    try {
      const lista = await apiListarChatsIaAdmin();
      setChats(lista);
      if (lista.length > 0) {
        const sel = chatSeleccionado
          ? lista.find((c) => c.id === chatSeleccionado.id) || lista[0]
          : lista[0];
        setChatSeleccionado(sel);
        await cargarDocumentos(sel.id);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al consultar chats de IA');
    } finally {
      setCargando(false);
    }
  }, [chatSeleccionado, cargarDocumentos]);

  useEffect(() => {
    cargarChats();
    apiObtenerEstadoMotorIa()
      .then((est) => {
        setEstadoMotor(est);
        if (est.modeloGemini) setModeloGeminiInput(est.modeloGemini);
      })
      .catch(() => {});
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function manejarGuardarMotorIa(limpiarClave = false) {
    setError(null);
    setMensaje(null);
    setGuardandoMotor(true);
    try {
      const est = await apiGuardarConfigMotorIa({
        geminiApiKey: limpiarClave ? '' : geminiApiKeyInput.trim() || undefined,
        modeloGemini: modeloGeminiInput
      });
      setEstadoMotor(est);
      setGeminiApiKeyInput('');
      setMensaje(
        est.tieneApiKey
          ? `Motor híbrido Gemini (${est.modeloGemini}) activado correctamente (${est.apiKeyEnmascarada})`
          : 'Motor configurado en modo conversacional guiado local (sin API externa)'
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo guardar la configuración del motor IA');
    } finally {
      setGuardandoMotor(false);
    }
  }

  function prepararEdicion(c: ChatIADto) {
    setEditandoId(c.id);
    setNombre(c.nombre);
    setEspecialidad(c.especialidad);
    setDescripcion(c.descripcion);
    setTipoAcceso(c.tipoAcceso);
    setTextoDisclaimer(c.textoDisclaimer);
    setActivo(c.activo);
  }

  function limpiarFormChat() {
    setEditandoId(null);
    setNombre('');
    setEspecialidad('');
    setDescripcion('');
    setTipoAcceso('GRATUITO');
    setTextoDisclaimer(DISCLAIMER_DEFECTO);
    setActivo(true);
  }

  async function manejarGuardarChat(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMensaje(null);
    setProcesando(true);
    try {
      const payload = {
        nombre: nombre.trim(),
        especialidad: especialidad.trim(),
        descripcion: descripcion.trim(),
        tipoAcceso,
        textoDisclaimer: textoDisclaimer.trim(),
        activo
      };
      if (editandoId) {
        await apiEditarChatIaAdmin(editandoId, payload);
        setMensaje('Asistente IA actualizado correctamente');
      } else {
        await apiCrearChatIaAdmin(payload);
        setMensaje('Nuevo asistente IA creado correctamente');
      }
      limpiarFormChat();
      await cargarChats();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al guardar el chat de IA');
    } finally {
      setProcesando(false);
    }
  }

  async function manejarEliminarChat(id: number) {
    setError(null);
    setMensaje(null);
    try {
      const res = await apiEliminarChatIaAdmin(id);
      setMensaje(res.mensaje);
      if (chatSeleccionado?.id === id) setChatSeleccionado(null);
      await cargarChats();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al eliminar chat');
    }
  }

  async function manejarSubirDocumento(e: ChangeEvent<HTMLInputElement>) {
    const archivo = e.target.files?.[0];
    if (!archivo || !chatSeleccionado) return;
    setError(null);
    setMensaje(null);
    setProcesando(true);
    try {
      const doc = await apiSubirDocumentoChatIa(chatSeleccionado.id, archivo);
      setMensaje(
        `Archivo "${doc.nombreArchivo}" cargado (${doc.estadoIndexacion}, fragmentos: ${doc.fragmentosGenerados})`
      );
      await cargarChats();
      await cargarDocumentos(chatSeleccionado.id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al cargar documentación');
    } finally {
      setProcesando(false);
      e.target.value = '';
    }
  }

  async function manejarEliminarDocumento(documentoId: number, nombreArchivo: string) {
    if (!chatSeleccionado) return;
    setError(null);
    setMensaje(null);
    setProcesando(true);
    try {
      await apiEliminarDocumentoChatIa(chatSeleccionado.id, documentoId);
      setMensaje(`Documento "${nombreArchivo}" eliminado del asistente`);
      await cargarChats();
      await cargarDocumentos(chatSeleccionado.id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al eliminar documento');
    } finally {
      setProcesando(false);
    }
  }

  async function manejarReindexar() {
    if (!chatSeleccionado) return;
    setError(null);
    setMensaje(null);
    setProcesando(true);
    try {
      const docs = await apiReindexarChatIa(chatSeleccionado.id);
      setDocumentos(docs);
      setMensaje('Proceso de reindexación RAG / ML ejecutado sobre la documentación cargada');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al reindexar');
    } finally {
      setProcesando(false);
    }
  }

  async function manejarSalir() {
    await cerrarSesionContexto();
    navigate('/login', { replace: true });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
        <Link to="/superadmin/usuarios" className="px-3.5 py-2 rounded-lg text-xs font-semibold text-slate-600 hover:bg-white">
          1. Usuarios
        </Link>
        <Link to="/superadmin/cursos" className="px-3.5 py-2 rounded-lg text-xs font-semibold text-slate-600 hover:bg-white">
          2. Cursos
        </Link>
        <Link to="/superadmin/donaciones" className="px-3.5 py-2 rounded-lg text-xs font-semibold text-slate-600 hover:bg-white">
          3. Donaciones
        </Link>
        <Link to="/superadmin/configuracion" className="px-3.5 py-2 rounded-lg text-xs font-semibold text-slate-600 hover:bg-white">
          4. Configuración
        </Link>
        <Link to="/superadmin/auditoria" className="px-3.5 py-2 rounded-lg text-xs font-semibold text-slate-600 hover:bg-white">
          5. Auditoría
        </Link>
        <span className="px-3.5 py-2 rounded-lg text-xs font-semibold bg-brand-600 text-white">
          6. Chats IA &amp; RAG
        </span>
        <Link to="/superadmin/reportes" className="px-3.5 py-2 rounded-lg text-xs font-semibold text-slate-600 hover:bg-white">
          7. Reportes
        </Link>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-purple-100 text-purple-900">
            MÓDULO MULTI-CHAT IA + RAG PGVECTOR + MACHINE LEARNING (RQ28, RQ30)
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">
            Administración de Asistentes IA (Fonoaudiología y Nuevas Especialidades)
          </h1>
          <p className="text-xs text-slate-500">
            Define qué asistentes son Gratuitos o Solo Premium y alimenta su base documental oficial (PDF, DOCX, TXT, CSV).
          </p>
        </div>

        <button
          type="button"
          onClick={manejarSalir}
          className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm"
        >
          Salir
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

      {/* Configuracion del Motor Conversacional Hibrido (Opción 1: ML + RAG + Gemini API + Respaldo Local) */}
      <div className="bg-gradient-to-r from-purple-50 to-sky-50 rounded-2xl border border-purple-200 p-5 shadow-sm space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-sm font-bold text-slate-900">
              Motor Conversacional Híbrido (Tu Machine Learning + Tu RAG pgvector + Google Gemini API)
            </h2>
            <p className="text-xs text-slate-600">
              Pega aquí tu clave gratuita de Google AI Studio (Gemini) para respuestas generativas fluidas, o déjalo vacío para usar el motor conversacional guiado local sin costo.
            </p>
          </div>
          <span
            className={`px-3 py-1 rounded-full text-xs font-bold ${
              estadoMotor?.tieneApiKey
                ? 'bg-emerald-100 text-emerald-900 border border-emerald-300'
                : 'bg-sky-100 text-sky-900 border border-sky-300'
            }`}
          >
            {estadoMotor?.tieneApiKey
              ? `Gemini Activo (${estadoMotor.apiKeyEnmascarada})`
              : 'Modo Conversacional Local Activo'}
          </span>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-12 gap-3 items-end">
          <div className="sm:col-span-6">
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              Google Gemini API Key (opcional · se guarda cifrada/oculta en BD)
            </label>
            <input
              type="password"
              value={geminiApiKeyInput}
              onChange={(e) => setGeminiApiKeyInput(e.target.value)}
              placeholder={
                estadoMotor?.tieneApiKey
                  ? `Clave actual: ${estadoMotor.apiKeyEnmascarada} (escribe otra para reemplazar)`
                  : 'Pega aquí tu API Key (ej. AIzaSy...)'
              }
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs"
            />
          </div>
          <div className="sm:col-span-3">
            <label className="block text-xs font-semibold text-slate-700 mb-1">Modelo Gemini</label>
            <select
              value={modeloGeminiInput}
              onChange={(e) => setModeloGeminiInput(e.target.value)}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs"
            >
              <option value="gemini-2.5-flash">gemini-2.5-flash (Recomendado)</option>
              <option value="gemini-2.0-flash">gemini-2.0-flash</option>
              <option value="gemini-2.5-flash-lite">gemini-2.5-flash-lite (Ultraligero)</option>
            </select>
          </div>
          <div className="sm:col-span-3 flex gap-2">
            <button
              type="button"
              disabled={guardandoMotor}
              onClick={() => manejarGuardarMotorIa(false)}
              className="flex-1 rounded-lg bg-purple-600 hover:bg-purple-700 text-white font-semibold py-2 px-3 text-xs transition disabled:opacity-50"
            >
              {guardandoMotor ? 'Guardando...' : 'Guardar motor'}
            </button>
            {estadoMotor?.tieneApiKey && estadoMotor.fuenteConfiguracion === 'PANEL_SUPERADMIN' && (
              <button
                type="button"
                disabled={guardandoMotor}
                onClick={() => manejarGuardarMotorIa(true)}
                className="rounded-lg border border-slate-300 bg-white hover:bg-slate-100 text-slate-700 font-medium py-2 px-2.5 text-xs"
              >
                Usar local
              </button>
            )}
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Formulario Crear / Editar Chat IA */}
        <form
          onSubmit={manejarGuardarChat}
          className="bg-white rounded-2xl border border-slate-300 p-6 shadow-sm space-y-4 h-fit"
        >
          <div className="flex items-center justify-between border-b border-slate-200 pb-2.5">
            <h2 className="text-base font-bold text-slate-900">
              {editandoId ? `Editando Asistente #${editandoId}` : 'Crear Nuevo Asistente IA'}
            </h2>
            {editandoId && (
              <button type="button" onClick={limpiarFormChat} className="text-xs text-brand-700 underline">
                Cancelar edición
              </button>
            )}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Nombre del chat *</label>
              <input
                type="text"
                required
                value={nombre}
                onChange={(e) => setNombre(e.target.value)}
                placeholder="Ej. Asistente de Fonoaudiología"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Especialidad / Área *</label>
              <input
                type="text"
                required
                value={especialidad}
                onChange={(e) => setEspecialidad(e.target.value)}
                placeholder="Ej. Psicología, Tejido, Nutrición, Fonoaudiología"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Descripción *</label>
            <textarea
              required
              rows={2}
              value={descripcion}
              onChange={(e) => setDescripcion(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Acceso al chat *</label>
              <select
                value={tipoAcceso}
                onChange={(e) => setTipoAcceso(e.target.value as TipoAccesoCurso)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="GRATUITO">Gratuito / Todos los registrados</option>
                <option value="PREMIUM">Solo Premium (Donantes activos)</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Estado *</label>
              <select
                value={activo ? 'ACTIVO' : 'INACTIVO'}
                onChange={(e) => setActivo(e.target.value === 'ACTIVO')}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="ACTIVO">Activo</option>
                <option value="INACTIVO">Inactivo</option>
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              Texto obligatorio de descargo de responsabilidad (Disclaimer) *
            </label>
            <textarea
              required
              rows={2}
              value={textoDisclaimer}
              onChange={(e) => setTextoDisclaimer(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
            />
          </div>

          <button
            type="submit"
            disabled={procesando}
            className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-5 text-sm transition disabled:opacity-60"
          >
            {editandoId ? 'Guardar cambios del chat' : 'Crear chat'}
          </button>
        </form>

        {/* Listado de Chats + Carga de Documentacion Oficial RAG/ML */}
        <div className="space-y-4">
          <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-3">
            <h2 className="text-base font-bold text-slate-900">Asistentes Configurados ({chats.length})</h2>
            {cargando ? (
              <p className="text-xs text-slate-500">Cargando asistentes...</p>
            ) : (
              chats.map((c) => (
                <div
                  key={c.id}
                  className={`p-3.5 rounded-xl border text-xs flex flex-wrap items-center justify-between gap-2 ${
                    chatSeleccionado?.id === c.id ? 'border-purple-500 bg-purple-50/40' : 'border-slate-200'
                  }`}
                >
                  <button
                    type="button"
                    onClick={() => {
                      setChatSeleccionado(c);
                      cargarDocumentos(c.id);
                    }}
                    className="text-left flex-1"
                  >
                    <p className="font-bold text-slate-900 flex flex-wrap items-center gap-1.5">
                      <span>{c.nombre}</span>
                      <span className="text-purple-700">({c.tipoAcceso})</span>
                      <span
                        className={`px-2 py-0.5 rounded-full text-[11px] font-bold ${
                          (c.documentosIndexados ?? 0) > 0
                            ? 'bg-emerald-100 text-emerald-900'
                            : 'bg-amber-100 text-amber-950'
                        }`}
                      >
                        {(c.documentosIndexados ?? 0) > 0
                          ? `${c.documentosIndexados} doc(s) RAG`
                          : '0 docs (sin respuestas)'}
                      </span>
                    </p>
                    <p className="text-slate-500">{c.especialidad} · {c.activo ? 'Activo' : 'Inactivo'}</p>
                  </button>
                  <div className="flex flex-wrap gap-1.5">
                    <button
                      type="button"
                      onClick={() => navigate(`/asistente-ia?chatId=${c.id}`)}
                      className="rounded border border-purple-400 bg-purple-50 hover:bg-purple-100 px-2.5 py-1 font-semibold text-purple-800"
                    >
                      Probar IA
                    </button>
                    <button
                      type="button"
                      onClick={() => prepararEdicion(c)}
                      className="rounded border border-slate-300 bg-white px-2.5 py-1 font-medium text-slate-700"
                    >
                      Editar
                    </button>
                    <button
                      type="button"
                      onClick={() => manejarEliminarChat(c.id)}
                      className="rounded border border-red-300 bg-white px-2.5 py-1 font-medium text-red-700"
                    >
                      Eliminar
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>

          {chatSeleccionado && (
            <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h3 className="text-sm font-bold text-slate-900">
                    Documentación RAG / ML: {chatSeleccionado.nombre}
                  </h3>
                  <p className="text-[11px] text-slate-500">
                    Sube guías PDF/DOCX/TXT para respuestas RAG o tablas CSV etiquetadas para entrenar ML.
                  </p>
                </div>
                <button
                  type="button"
                  disabled={procesando || documentos.length === 0}
                  onClick={manejarReindexar}
                  className="rounded-lg bg-purple-600 hover:bg-purple-700 text-white font-semibold px-3 py-1.5 text-xs disabled:opacity-40"
                >
                  Cargar / Reindexar documentación
                </button>
              </div>

              <input
                type="file"
                accept=".pdf,.docx,.txt,.csv"
                onChange={manejarSubirDocumento}
                className="block w-full text-xs text-slate-600 file:mr-3 file:py-1.5 file:px-3 file:rounded-md file:border-0 file:text-xs file:font-semibold file:bg-slate-800 file:text-white"
              />

              <div className="space-y-2 max-h-56 overflow-y-auto">
                {documentos.length === 0 ? (
                  <p className="text-xs text-slate-400 py-3 text-center">
                    Aún no se han cargado archivos fuente en este asistente.
                  </p>
                ) : (
                  documentos.map((d) => (
                    <div
                      key={d.id}
                      className="p-3 rounded-lg border border-slate-200 bg-slate-50 text-xs flex items-center justify-between gap-2"
                    >
                      <div>
                        <p className="font-semibold text-slate-800">
                          {d.nombreArchivo} ({d.formato})
                        </p>
                        {d.detalleError && <p className="text-[11px] text-red-600">{d.detalleError}</p>}
                      </div>
                      <div className="flex items-center gap-2">
                        <span
                          className={`px-2 py-0.5 rounded-full font-bold ${
                            d.estadoIndexacion === 'INDEXED'
                              ? 'bg-emerald-100 text-emerald-800'
                              : d.estadoIndexacion === 'ERROR'
                                ? 'bg-red-100 text-red-800'
                                : 'bg-amber-100 text-amber-900'
                          }`}
                        >
                          {d.estadoIndexacion} ({d.fragmentosGenerados} bloq.)
                        </span>
                        <button
                          type="button"
                          disabled={procesando}
                          onClick={() => manejarEliminarDocumento(d.id, d.nombreArchivo)}
                          className="rounded border border-red-300 bg-white hover:bg-red-50 px-2 py-0.5 text-[11px] font-semibold text-red-700"
                        >
                          Eliminar
                        </button>
                      </div>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
