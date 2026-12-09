import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import {
  apiInscribirseACurso,
  apiListarCatalogoPublico,
  apiListarChatsIaEstudiante,
  apiListarMisInscripciones,
  apiObtenerConfigSeoPublica,
  ErrorPeticionApi
} from '../servicios/apiCliente';
import type { ChatIADto, CursoDetalle } from '../tipos/dominio';
import { aplicarSeoPagina, generarSlugCurso } from '../utilidades/seo';

export default function PaginaCatalogoCursos() {
  const navigate = useNavigate();
  const { usuario } = usarSesion();

  const [cursos, setCursos] = useState<CursoDetalle[]>([]);
  const [chatsIa, setChatsIa] = useState<ChatIADto[]>([]);
  const [idsInscritos, setIdsInscritos] = useState<Set<number>>(new Set());
  const [cargando, setCargando] = useState(true);

  const [busqueda, setBusqueda] = useState('');
  const [filtroAcceso, setFiltroAcceso] = useState<'TODOS' | 'GRATUITO' | 'PREMIUM'>('TODOS');
  const [inscribiendoId, setInscribiendoId] = useState<number | null>(null);
  const [alertaPremium, setAlertaPremium] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.all([
      apiListarCatalogoPublico(),
      apiListarChatsIaEstudiante().catch(() => []),
      usuario?.rol === 'ESTUDIANTE' ? apiListarMisInscripciones().catch(() => []) : Promise.resolve([])
    ])
      .then(([catalogo, listaChats, inscripciones]) => {
        setCursos(catalogo);
        setChatsIa(listaChats);
        setIdsInscritos(new Set(inscripciones.map((i) => i.cursoId)));
      })
      .catch(() => setError('No fue posible cargar el catálogo de cursos en este momento'))
      .finally(() => setCargando(false));

    apiObtenerConfigSeoPublica()
      .then((seo) => {
        aplicarSeoPagina({
          titulo: `Catálogo de Cursos y Asistentes IA | ${seo.nombreSitio}`,
          descripcion: `Explora cursos gratuitos y Premium con certificado PDF. ${seo.descripcion}`,
          palabrasClave: seo.palabrasClave,
          urlCanonica: `${seo.urlPublica}/cursos`,
          googleVerification: seo.googleSiteVerification
        });
      })
      .catch(() => {});
  }, [usuario]);

  const cursosFiltrados = useMemo(() => {
    return cursos.filter((c) => {
      if (filtroAcceso !== 'TODOS' && c.tipoAcceso !== filtroAcceso) return false;
      if (!busqueda.trim()) return true;
      const q = busqueda.toLowerCase();
      return (
        c.titulo.toLowerCase().includes(q) ||
        c.descripcion.toLowerCase().includes(q) ||
        c.categoria.toLowerCase().includes(q) ||
        c.nombreDocente.toLowerCase().includes(q)
      );
    });
  }, [cursos, busqueda, filtroAcceso]);

  async function manejarInscribirse(curso: CursoDetalle) {
    setError(null);
    setAlertaPremium(null);

    if (!usuario) {
      navigate('/login');
      return;
    }
    if (idsInscritos.has(curso.id)) {
      navigate(`/estudiante/cursos/${curso.id}`);
      return;
    }

    setInscribiendoId(curso.id);
    try {
      await apiInscribirseACurso(curso.id);
      navigate(`/estudiante/cursos/${curso.id}`);
    } catch (err) {
      if (err instanceof ErrorPeticionApi) {
        if (err.codigo === 'REQUIERE_PREMIUM') {
          setAlertaPremium(err.message);
        } else if (err.codigo === 'YA_INSCRITO') {
          navigate(`/estudiante/cursos/${curso.id}`);
        } else {
          setError(err.message);
        }
      } else {
        setError('Error al procesar la inscripción.');
      }
    } finally {
      setInscribiendoId(null);
    }
  }

  function abrirAsistenteIa(chatId: number) {
    if (!usuario) {
      navigate('/login');
      return;
    }
    navigate(`/asistente-ia?chatId=${chatId}`);
  }

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Catálogo Oficial de Cursos y Asistentes IA</h1>
          <p className="text-sm text-slate-600 mt-1">
            Explora nuestras clases por videos de YouTube o sesiones en vivo (Google Meet / Zoom) y apóyate en nuestros
            Asistentes de Orientación con Inteligencia Artificial.
          </p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          <input
            type="text"
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Buscar por título, categoría o docente..."
            className="sm:col-span-2 rounded-lg border border-slate-300 px-3.5 py-2 text-sm"
          />
          <select
            value={filtroAcceso}
            onChange={(e) => setFiltroAcceso(e.target.value as 'TODOS' | 'GRATUITO' | 'PREMIUM')}
            className="rounded-lg border border-slate-300 px-3.5 py-2 text-sm"
          >
            <option value="TODOS">Todos los cursos</option>
            <option value="GRATUITO">Solo Gratuitos</option>
            <option value="PREMIUM">Exclusivos Premium</option>
          </select>
        </div>
      </div>

      {/* Asistentes IA disponibles dentro de la seccion de Cursos */}
      {chatsIa.length > 0 && (
        <section
          aria-label="Asistentes de Inteligencia Artificial"
          className="bg-gradient-to-r from-purple-50 to-sky-50 rounded-2xl border border-purple-200 p-6 shadow-sm space-y-4"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <span className="inline-block px-2.5 py-0.5 rounded-full text-xs font-bold bg-purple-600 text-white">
                ORIENTACIÓN IA · RAG + MACHINE LEARNING
              </span>
              <h2 className="text-lg font-bold text-slate-900 mt-1">
                Asistentes Especializados de la Fundación
              </h2>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {chatsIa.map((chat) => (
              <article
                key={chat.id}
                className="bg-white rounded-xl border border-purple-200 p-4 shadow-sm flex flex-col justify-between gap-3"
              >
                <div>
                  <div className="flex items-center justify-between gap-2 text-xs font-bold">
                    <span className="text-purple-800">{chat.especialidad}</span>
                    <span
                      className={`px-2 py-0.5 rounded-full ${
                        chat.tipoAcceso === 'PREMIUM'
                          ? 'bg-amber-100 text-amber-900'
                          : 'bg-emerald-100 text-emerald-800'
                      }`}
                    >
                      {chat.tipoAcceso}
                    </span>
                  </div>
                  <h3 className="text-base font-bold text-slate-900 mt-1">{chat.nombre}</h3>
                  <p className="text-xs text-slate-600 mt-1 line-clamp-2">{chat.descripcion}</p>
                </div>

                <button
                  type="button"
                  onClick={() => abrirAsistenteIa(chat.id)}
                  className="self-start rounded-lg bg-purple-600 hover:bg-purple-700 text-white font-semibold py-2 px-4 text-xs transition"
                >
                  Consultar Asistente IA
                </button>
              </article>
            ))}
          </div>
        </section>
      )}

      {/* Excepcion CU11: Usuario General intenta inscribirse en curso Premium */}
      {alertaPremium && (
        <div className="p-4 rounded-xl bg-amber-50 border border-amber-300 text-sm text-amber-950 flex flex-wrap items-center justify-between gap-4">
          <p className="font-medium">{alertaPremium}</p>
          <button
            type="button"
            onClick={() => navigate('/estudiante/donar')}
            className="rounded-lg bg-amber-500 hover:bg-amber-600 text-white font-semibold px-4 py-2 text-xs transition"
          >
            Ir a Donaciones
          </button>
        </div>
      )}

      {error && (
        <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      {cargando ? (
        <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-500">
          Cargando catálogo de cursos publicados...
        </div>
      ) : cursosFiltrados.length === 0 ? (
        <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-600 space-y-3">
          <p>No hay cursos con estado PUBLICADO que coincidan con tu búsqueda en este momento.</p>
          {usuario?.rol === 'SUPERADMIN' && (
            <div>
              <p className="text-xs text-amber-800 mb-2">
                Nota Superusuario: si ya creaste un curso (en estado BORRADOR), cámbialo a <strong>PUBLICADO</strong> para que sea visible aquí.
              </p>
              <button
                type="button"
                onClick={() => navigate('/superadmin/cursos')}
                className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-4 text-xs transition"
              >
                Ir a Administración de Cursos para publicar
              </button>
            </div>
          )}
          {usuario?.rol === 'DOCENTE' && (
            <button
              type="button"
              onClick={() => navigate('/docente')}
              className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-4 text-xs transition"
            >
              Ir a Mi Panel Docente
            </button>
          )}
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {cursosFiltrados.map((c) => {
            const yaInscrito = idsInscritos.has(c.id);
            return (
              <article
                key={c.id}
                className="bg-white rounded-2xl border border-slate-200 overflow-hidden shadow-sm flex flex-col justify-between"
              >
                <div>
                  {c.portadaUrl ? (
                    <img src={c.portadaUrl} alt={c.titulo} className="h-40 w-full object-cover" />
                  ) : (
                    <div className="h-36 w-full bg-gradient-to-br from-brand-900 to-brand-600 flex items-end p-4">
                      <span className="text-xs font-semibold text-sky-100">{c.categoria}</span>
                    </div>
                  )}

                  <div className="p-5 space-y-2.5">
                    <div className="flex items-center justify-between gap-2 text-xs font-bold">
                      <span
                        className={`px-2.5 py-0.5 rounded-full ${
                          c.tipoAcceso === 'PREMIUM'
                            ? 'bg-amber-100 text-amber-900 border border-amber-300'
                            : 'bg-emerald-100 text-emerald-800 border border-emerald-200'
                        }`}
                      >
                        {c.tipoAcceso === 'PREMIUM' ? 'PREMIUM' : 'GRATUITO'}
                      </span>
                      <span className="text-slate-500 font-medium">
                        {c.cantidadModulos} {c.cantidadModulos === 1 ? 'módulo' : 'módulos'}
                      </span>
                    </div>

                    <h2 className="text-lg font-bold text-slate-900 leading-snug">
                      <Link
                        to={`/cursos/${generarSlugCurso(c.id, c.titulo)}`}
                        className="hover:text-brand-700 hover:underline"
                      >
                        {c.titulo}
                      </Link>
                    </h2>
                    <p className="text-xs text-slate-600 line-clamp-3">{c.descripcion}</p>
                    <p className="text-xs text-slate-500 pt-1">
                      Docente: <strong>{c.nombreDocente}</strong> · Modalidad: <strong>{c.modalidad}</strong>
                    </p>
                    <Link
                      to={`/cursos/${generarSlugCurso(c.id, c.titulo)}`}
                      className="inline-block text-xs font-semibold text-brand-700 hover:underline pt-1"
                    >
                      Ver temario completo &rarr;
                    </Link>
                  </div>
                </div>

                <div className="p-5 pt-0">
                  {usuario?.rol === 'SUPERADMIN' ? (
                    <button
                      type="button"
                      onClick={() => navigate(`/docente/cursos/${c.id}/modulos`)}
                      className="w-full rounded-lg border border-brand-600 text-brand-700 hover:bg-sky-50 font-semibold py-2 px-4 text-xs transition"
                    >
                      Gestionar módulos / evaluaciones ({c.tipoAcceso})
                    </button>
                  ) : usuario?.rol === 'DOCENTE' ? (
                    <button
                      type="button"
                      onClick={() => navigate('/docente')}
                      className="w-full rounded-lg border border-brand-600 text-brand-700 hover:bg-sky-50 font-semibold py-2 px-4 text-xs transition"
                    >
                      Ver en Panel Docente ({c.tipoAcceso})
                    </button>
                  ) : (
                    <button
                      type="button"
                      disabled={inscribiendoId === c.id}
                      onClick={() => manejarInscribirse(c)}
                      className={`w-full rounded-lg font-semibold py-2.5 px-4 text-sm transition ${
                        yaInscrito
                          ? 'bg-emerald-600 hover:bg-emerald-700 text-white'
                          : 'bg-brand-600 hover:bg-brand-700 text-white'
                      } disabled:opacity-60`}
                    >
                      {inscribiendoId === c.id
                        ? 'Asignando clase...'
                        : yaInscrito
                          ? 'Continuar en el aula'
                          : 'Inscribirse / Asignarse a la clase'}
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
}
