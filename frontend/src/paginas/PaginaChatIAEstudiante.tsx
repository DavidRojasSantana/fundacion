import { useEffect, useId, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import { apiConversarChatIa, apiListarChatsIaEstudiante, ErrorPeticionApi } from '../servicios/apiCliente';
import type { ChatIADto, MensajeChatIADto } from '../tipos/dominio';

interface BurbujaMensaje {
  id: string;
  rol: 'user' | 'assistant';
  contenido: string;
  fuentes?: string[];
  fragmentos?: number;
  prioridadMl?: string | null;
  motor?: string;
}

function chipsInicialesDocumentales(asistente: ChatIADto): string[] {
  const totalDocs = asistente.documentosIndexados ?? 0;
  if (totalDocs <= 0) {
    return [];
  }
  return [
    `¿Qué temas principales abordan los documentos de ${asistente.especialidad}?`,
    `Resumen clave de las guías cargadas en ${asistente.nombre}`
  ];
}

/** Renderiza negritas simples (**texto**) sin ensuciar la burbuja con asteriscos crudos. */
function renderizarLineaConNegrita(linea: string): ReactNode[] {
  const partes = linea.split(/(\*\*[^*]+\*\*)/g);
  return partes.map((parte, idx) => {
    if (parte.startsWith('**') && parte.endsWith('**')) {
      return (
        <strong key={idx} className="font-bold">
          {parte.slice(2, -2)}
        </strong>
      );
    }
    return <span key={idx}>{parte}</span>;
  });
}

/** HU24 / HU25: Chat conversacional con aislamiento RAG estricto por asistente, ML y Gemini híbrido. */
export default function PaginaChatIAEstudiante() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const { usuario } = usarSesion();
  const idBase = useId();
  const finChatRef = useRef<HTMLDivElement | null>(null);

  const [chats, setChats] = useState<ChatIADto[]>([]);
  const [chatId, setChatId] = useState<number | null>(null);
  const [aceptoDisclaimer, setAceptoDisclaimer] = useState(false);

  const [burbujas, setBurbujas] = useState<BurbujaMensaje[]>([]);
  const [sugerencias, setSugerencias] = useState<string[]>([]);
  const [textoEntrada, setTextoEntrada] = useState('');

  // Estado acumulado detectado en la conversacion (ML + contexto)
  const [prioridadActual, setPrioridadActual] = useState<string | null>(null);
  const [areaDetectada, setAreaDetectada] = useState<string | null>(null);
  const [edadDetectada, setEdadDetectada] = useState<string | null>(null);
  const [tiempoDetectado, setTiempoDetectado] = useState<string | null>(null);

  const [cargando, setCargando] = useState(true);
  const [escribiendoIa, setEscribiendoIa] = useState(false);
  const [requierePremium, setRequierePremium] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const chatActivo = chats.find((c) => c.id === chatId) || null;
  const totalDocsActivo = chatActivo?.documentosIndexados ?? 0;
  const tieneDocumentosRag = totalDocsActivo > 0;

  function iniciarHiloSaludo(asistente: ChatIADto) {
    const primerNombre = usuario?.nombres?.split(' ')[0] || '';
    const docsCount = asistente.documentosIndexados ?? 0;
    const saludo =
      docsCount > 0
        ? `¡Hola${primerNombre ? `, ${primerNombre}` : ''}! Soy **${asistente.nombre}** (${asistente.especialidad}).\n\nRespondo **únicamente** con base en mi propia documentación cargada (**${docsCount} documento(s) indexado(s)**). Escribe tu pregunta para consultarla en mis guías.`
        : `Hola${primerNombre ? `, ${primerNombre}` : ''}. Soy **${asistente.nombre}** (${asistente.especialidad}), pero **aún no tengo documentos cargados** en mi base de conocimiento RAG (**0 documentos indexados**).\n\nCada asistente es independiente y solo responde con su propia documentación. Carga al menos un archivo **PDF, DOCX, TXT o CSV** en **Superadmin → 6. Chats IA & RAG** para habilitar este asistente.`;

    setBurbujas([
      {
        id: `welcome-${asistente.id}-${Date.now()}`,
        rol: 'assistant',
        contenido: saludo
      }
    ]);
    setSugerencias(chipsInicialesDocumentales(asistente));
    setPrioridadActual(null);
    setAreaDetectada(null);
    setEdadDetectada(null);
    setTiempoDetectado(null);
    setTextoEntrada('');
    setError(null);
    setRequierePremium(false);
  }

  useEffect(() => {
    apiListarChatsIaEstudiante()
      .then((lista) => {
        setChats(lista);
        const solicitado = Number(searchParams.get('chatId'));
        const inicial =
          solicitado && lista.some((c) => c.id === solicitado)
            ? lista.find((c) => c.id === solicitado)!
            : lista[0] || null;
        if (inicial) {
          setChatId(inicial.id);
          iniciarHiloSaludo(inicial);
        }
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'No se pudieron cargar los asistentes'))
      .finally(() => setCargando(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchParams]);

  useEffect(() => {
    finChatRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [burbujas, escribiendoIa]);

  function cambiarAsistente(nuevoId: number) {
    setChatId(nuevoId);
    const encontrado = chats.find((c) => c.id === nuevoId);
    if (encontrado) {
      iniciarHiloSaludo(encontrado);
    }
  }

  async function enviarMensajeUsuario(textoCrudo: string) {
    const limpio = textoCrudo.trim();
    if (!limpio || !chatId || escribiendoIa) return;
    if (!aceptoDisclaimer) {
      setError('Por favor acepta primero el aviso informativo para habilitar el chat.');
      return;
    }

    setError(null);
    setRequierePremium(false);
    setTextoEntrada('');

    const nuevaBurbujaUser: BurbujaMensaje = {
      id: `u-${Date.now()}`,
      rol: 'user',
      contenido: limpio
    };
    const siguienteLista = [...burbujas, nuevaBurbujaUser];
    setBurbujas(siguienteLista);
    setEscribiendoIa(true);

    const historialApi: MensajeChatIADto[] = siguienteLista.map((b) => ({
      rol: b.rol,
      contenido: b.contenido
    }));

    try {
      const res = await apiConversarChatIa(chatId, {
        aceptoDisclaimer: true,
        mensajes: historialApi
      });

      setPrioridadActual(res.nivelPrioridad || null);
      setAreaDetectada(res.areaDetectada || null);
      setEdadDetectada(res.rangoEdadDetectado || null);
      setTiempoDetectado(res.tiempoDetectado || null);
      setSugerencias(res.sugerencias || []);

      setBurbujas((prev) => [
        ...prev,
        {
          id: `a-${Date.now()}`,
          rol: 'assistant',
          contenido: res.respuesta,
          fuentes: res.fuentesResumen,
          fragmentos: res.fragmentosConsultados,
          prioridadMl: res.nivelPrioridad,
          motor: res.motorConversacional
        }
      ]);
    } catch (err) {
      if (err instanceof ErrorPeticionApi && err.codigo === 'REQUIERE_PREMIUM') {
        setRequierePremium(true);
      }
      setError(err instanceof Error ? err.message : 'El asistente no está disponible en este momento');
    } finally {
      setEscribiendoIa(false);
    }
  }

  function manejarSubmit(e: FormEvent) {
    e.preventDefault();
    enviarMensajeUsuario(textoEntrada);
  }

  if (cargando) {
    return (
      <p role="status" className="text-center py-12 text-sm text-slate-600">
        Cargando asistente conversacional...
      </p>
    );
  }

  return (
    <div className="max-w-4xl mx-auto space-y-4">
      {/* Cabecera compacta con selector de Asistente, estado documental RAG y Nueva conversacion */}
      <header className="bg-white rounded-2xl border border-slate-200 p-4 sm:p-5 shadow-sm flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <span className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-purple-600 text-white font-bold text-sm">
            IA
          </span>
          <div>
            <label htmlFor={`${idBase}-selector`} className="sr-only">
              Seleccionar asistente
            </label>
            <div className="flex flex-wrap items-center gap-2">
              <select
                id={`${idBase}-selector`}
                value={chatId ?? ''}
                onChange={(e) => cambiarAsistente(Number(e.target.value))}
                className="font-bold text-slate-900 text-sm sm:text-base bg-transparent border border-slate-300 rounded-lg px-2.5 py-1 focus:outline-none focus:ring-2 focus:ring-purple-600"
              >
                {chats.map((c) => {
                  const nDocs = c.documentosIndexados ?? 0;
                  const etqDocs = nDocs > 0 ? `${nDocs} doc(s)` : 'Sin docs';
                  return (
                    <option key={c.id} value={c.id}>
                      {c.nombre} ({c.especialidad}) · {etqDocs} {c.tipoAcceso === 'PREMIUM' ? '· Premium' : ''}
                    </option>
                  );
                })}
              </select>

              {chatActivo && (
                <span
                  className={`px-2.5 py-0.5 rounded-full text-xs font-bold border ${
                    tieneDocumentosRag
                      ? 'bg-emerald-50 text-emerald-900 border-emerald-300'
                      : 'bg-red-50 text-red-900 border-red-300'
                  }`}
                >
                  {tieneDocumentosRag
                    ? `${totalDocsActivo} doc(s) RAG propios`
                    : 'Sin documentos RAG (0)'}
                </span>
              )}
            </div>
            {chatActivo && <p className="text-xs text-slate-500 mt-0.5">{chatActivo.descripcion}</p>}
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {chatActivo && (
            <button
              type="button"
              onClick={() => iniciarHiloSaludo(chatActivo)}
              className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-semibold py-1.5 px-3 text-xs transition"
            >
              Nueva conversación
            </button>
          )}
          {usuario?.rol === 'SUPERADMIN' && (
            <Link
              to="/superadmin/chats-ia"
              className="rounded-lg border border-purple-400 text-purple-800 hover:bg-purple-50 font-semibold py-1.5 px-3 text-xs transition"
            >
              Cargar docs / Configurar IA
            </Link>
          )}
          <Link
            to="/cursos"
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-1.5 px-3 text-xs transition"
          >
            Cursos
          </Link>
        </div>
      </header>

      {/* Barra dinamica de contexto detectado y triaje Machine Learning */}
      {(areaDetectada || edadDetectada || tiempoDetectado || prioridadActual) && (
        <div
          aria-live="polite"
          className="bg-white rounded-xl border border-purple-200 px-4 py-2.5 shadow-sm flex flex-wrap items-center justify-between gap-2 text-xs"
        >
          <div className="flex flex-wrap items-center gap-1.5 text-slate-700">
            <span className="font-semibold text-slate-500">Contexto documental:</span>
            {areaDetectada && (
              <span className="px-2 py-0.5 rounded-full bg-slate-100 font-semibold">{areaDetectada}</span>
            )}
            {edadDetectada && (
              <span className="px-2 py-0.5 rounded-full bg-slate-100 font-semibold">{edadDetectada}</span>
            )}
            {tiempoDetectado && (
              <span className="px-2 py-0.5 rounded-full bg-slate-100 font-semibold">{tiempoDetectado}</span>
            )}
          </div>
          {prioridadActual && (
            <span className="px-3 py-1 rounded-full bg-purple-100 text-purple-950 font-bold border border-purple-300">
              Triaje ML: {prioridadActual}
            </span>
          )}
        </div>
      )}

      {/* Ventana Principal de Chat */}
      {chats.length === 0 ? (
        <p className="p-6 rounded-2xl bg-white border border-slate-200 text-sm text-slate-600 text-center">
          Aún no hay asistentes de IA activos.
        </p>
      ) : (
        <section className="bg-white rounded-2xl border border-slate-200 shadow-sm flex flex-col overflow-hidden">
          {/* Paso previo obligatorio RQ29: Aceptacion limpia del aviso antes de chatear */}
          {!aceptoDisclaimer && chatActivo && (
            <div
              role="note"
              aria-labelledby={`${idBase}-aviso`}
              className="m-4 p-4 rounded-xl bg-amber-50 border-2 border-amber-400 space-y-3"
            >
              <p id={`${idBase}-aviso`} className="text-sm font-bold text-amber-950">
                Antes de comenzar · Aviso importante
              </p>
              <p className="text-xs sm:text-sm text-amber-950 leading-relaxed">{chatActivo.textoDisclaimer}</p>
              <button
                type="button"
                onClick={() => {
                  setAceptoDisclaimer(true);
                  setError(null);
                }}
                className="rounded-lg bg-amber-600 hover:bg-amber-700 text-white font-semibold py-2 px-4 text-xs sm:text-sm transition"
              >
                Acepto el aviso · Iniciar chat ahora
              </button>
            </div>
          )}

          {/* Aviso explicito cuando el asistente seleccionado NO tiene documentos cargados */}
          {chatActivo && !tieneDocumentosRag && (
            <div
              role="alert"
              className="mx-4 mt-3 p-3.5 rounded-xl bg-red-50 border border-red-300 text-xs sm:text-sm text-red-950 flex flex-wrap items-center justify-between gap-2"
            >
              <span>
                <strong>{chatActivo.nombre}</strong> no tiene documentos RAG cargados (0 archivos indexados). No generará respuestas hasta que se suba su documentación propia.
              </span>
              {usuario?.rol === 'SUPERADMIN' && (
                <Link
                  to="/superadmin/chats-ia"
                  className="rounded-lg bg-red-700 hover:bg-red-800 text-white font-semibold px-3 py-1.5 text-xs transition"
                >
                  Subir documentos a este asistente
                </Link>
              )}
            </div>
          )}

          {/* Hilo de Burbujas Conversacionales */}
          <div
            aria-live="polite"
            className="p-4 sm:p-6 space-y-4 min-h-[360px] max-h-[520px] overflow-y-auto bg-slate-50/70"
          >
            {burbujas.map((b) => {
              const esUsuario = b.rol === 'user';
              return (
                <div key={b.id} className={`flex ${esUsuario ? 'justify-end' : 'justify-start'}`}>
                  <div
                    className={`max-w-[85%] sm:max-w-[75%] rounded-2xl px-4 py-3 text-sm shadow-sm space-y-2 ${
                      esUsuario
                        ? 'bg-purple-600 text-white rounded-br-sm'
                        : 'bg-white text-slate-800 border border-slate-200 rounded-bl-sm'
                    }`}
                  >
                    <div className="space-y-1.5 leading-relaxed">
                      {b.contenido.split('\n').map((linea, i) =>
                        linea.trim() === '' ? (
                          <div key={i} className="h-1" />
                        ) : (
                          <p key={i}>{renderizarLineaConNegrita(linea)}</p>
                        )
                      )}
                    </div>

                    {!esUsuario && b.fuentes && b.fuentes.length > 0 && (
                      <details className="pt-1.5 border-t border-slate-100 text-xs text-slate-500">
                        <summary className="cursor-pointer font-semibold text-purple-700 hover:underline">
                          Ver respaldo documental de este asistente ({b.fragmentos} fragmento(s))
                        </summary>
                        <ul className="mt-1.5 space-y-1 pl-3 list-disc text-[11px] text-slate-600">
                          {b.fuentes.map((f, idx) => (
                            <li key={idx}>{f}</li>
                          ))}
                        </ul>
                      </details>
                    )}
                  </div>
                </div>
              );
            })}

            {escribiendoIa && (
              <div className="flex justify-start">
                <div className="bg-white border border-slate-200 rounded-2xl rounded-bl-sm px-4 py-2.5 text-xs text-slate-500 shadow-sm animate-pulse">
                  Consultando documentación propia del asistente...
                </div>
              </div>
            )}
            <div ref={finChatRef} />
          </div>

          {error && (
            <div
              role="alert"
              className="mx-4 mt-3 p-3 rounded-xl bg-red-50 border border-red-300 text-xs sm:text-sm text-red-900 flex flex-wrap items-center justify-between gap-2"
            >
              <span>{error}</span>
              {requierePremium && usuario?.rol === 'ESTUDIANTE' && (
                <button
                  type="button"
                  onClick={() => navigate('/estudiante/donar')}
                  className="rounded-lg bg-amber-600 hover:bg-amber-700 text-white font-semibold px-3 py-1 text-xs"
                >
                  Hacerme Premium
                </button>
              )}
            </div>
          )}

          {/* Chips de Respuesta Rapida + Barra de Escritura */}
          <div className="border-t border-slate-200 bg-white p-3 sm:p-4 space-y-3">
            {aceptoDisclaimer && tieneDocumentosRag && sugerencias.length > 0 && !escribiendoIa && (
              <div className="flex flex-wrap gap-1.5" aria-label="Respuestas rápidas sugeridas">
                {sugerencias.map((chip) => (
                  <button
                    key={chip}
                    type="button"
                    onClick={() => enviarMensajeUsuario(chip)}
                    className="rounded-full border border-purple-300 bg-purple-50 hover:bg-purple-100 text-purple-900 px-3 py-1 text-xs font-medium transition"
                  >
                    {chip}
                  </button>
                ))}
              </div>
            )}

            <form onSubmit={manejarSubmit} className="flex items-center gap-2">
              <label htmlFor={`${idBase}-mensaje`} className="sr-only">
                Escribe tu mensaje o pregunta
              </label>
              <input
                id={`${idBase}-mensaje`}
                type="text"
                maxLength={800}
                disabled={!aceptoDisclaimer || !tieneDocumentosRag || escribiendoIa}
                value={textoEntrada}
                onChange={(e) => setTextoEntrada(e.target.value)}
                placeholder={
                  !tieneDocumentosRag
                    ? 'Este asistente no tiene documentos RAG cargados todavía...'
                    : aceptoDisclaimer
                      ? 'Escribe tu pregunta sobre la documentación de este asistente...'
                      : 'Acepta primero el aviso amarillo superior para escribir en el chat...'
                }
                className="flex-1 rounded-xl border border-slate-300 px-4 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-purple-600 disabled:bg-slate-100"
              />
              <button
                type="submit"
                disabled={!aceptoDisclaimer || !tieneDocumentosRag || escribiendoIa || !textoEntrada.trim()}
                className="rounded-xl bg-purple-600 hover:bg-purple-700 text-white font-semibold py-2.5 px-5 text-sm transition disabled:opacity-40"
              >
                Enviar
              </button>
            </form>

            {aceptoDisclaimer && chatActivo && (
              <p className="text-[11px] text-slate-400 text-center">
                Aislamiento RAG activo ({totalDocsActivo} doc(s) propios) · Orientación educativa preliminar · No sustituye consulta presencial.
              </p>
            )}
          </div>
        </section>
      )}
    </div>
  );
}
