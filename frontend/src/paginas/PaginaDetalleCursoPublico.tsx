import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import {
  apiInscribirseACurso,
  apiObtenerConfigSeoPublica,
  apiObtenerCursoPublicoPorId,
  ErrorPeticionApi
} from '../servicios/apiCliente';
import type { CursoDetalle } from '../tipos/dominio';
import { aplicarSeoPagina, extraerIdDeSlug, generarSlugCurso } from '../utilidades/seo';

/** Pagina publica indexable por Google para cada curso (/cursos/{id}-{slug}) con Schema.org Course. */
export default function PaginaDetalleCursoPublico() {
  const { slugId } = useParams();
  const navigate = useNavigate();
  const { usuario } = usarSesion();
  const cursoId = extraerIdDeSlug(slugId);

  const [curso, setCurso] = useState<CursoDetalle | null>(null);
  const [cargando, setCargando] = useState(true);
  const [inscribiendo, setInscribiendo] = useState(false);
  const [alertaPremium, setAlertaPremium] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (Number.isNaN(cursoId)) {
      setError('Curso no encontrado');
      setCargando(false);
      return;
    }
    Promise.all([
      apiObtenerCursoPublicoPorId(cursoId),
      apiObtenerConfigSeoPublica().catch(() => null)
    ])
      .then(([c, seo]) => {
        setCurso(c);
        const nombreSitio = seo?.nombreSitio || 'Plataforma Educativa Fundación';
        const base = seo?.urlPublica || window.location.origin;
        const urlCanonica = `${base}/cursos/${generarSlugCurso(c.id, c.titulo)}`;
        aplicarSeoPagina({
          titulo: `${c.titulo} | ${nombreSitio}`,
          descripcion: c.descripcion.slice(0, 155),
          palabrasClave: `${c.titulo}, ${c.categoria}, curso virtual, ${seo?.palabrasClave || 'fundación'}`,
          urlCanonica,
          imagenOg: c.portadaUrl,
          googleVerification: seo?.googleSiteVerification,
          jsonLd: {
            '@context': 'https://schema.org',
            '@type': 'Course',
            name: c.titulo,
            description: c.descripcion,
            provider: {
              '@type': 'EducationalOrganization',
              name: nombreSitio,
              sameAs: base
            },
            educationalLevel: c.categoria,
            isAccessibleForFree: c.tipoAcceso === 'GRATUITO',
            url: urlCanonica
          }
        });
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'El curso solicitado no está disponible'))
      .finally(() => setCargando(false));
  }, [cursoId]);

  async function manejarInscribirse() {
    if (!curso) return;
    if (!usuario) {
      navigate('/login');
      return;
    }
    if (usuario.rol === 'SUPERADMIN' || usuario.rol === 'DOCENTE') {
      navigate(`/docente/cursos/${curso.id}/modulos`);
      return;
    }
    setError(null);
    setAlertaPremium(null);
    setInscribiendo(true);
    try {
      await apiInscribirseACurso(curso.id);
      navigate(`/estudiante/cursos/${curso.id}`);
    } catch (err) {
      if (err instanceof ErrorPeticionApi) {
        if (err.codigo === 'REQUIERE_PREMIUM') setAlertaPremium(err.message);
        else if (err.codigo === 'YA_INSCRITO') navigate(`/estudiante/cursos/${curso.id}`);
        else setError(err.message);
      } else {
        setError('No fue posible procesar la inscripción');
      }
    } finally {
      setInscribiendo(false);
    }
  }

  if (cargando) {
    return <p className="text-center py-12 text-sm text-slate-500">Cargando información del curso...</p>;
  }

  if (!curso) {
    return (
      <div className="max-w-2xl mx-auto bg-white rounded-2xl border border-slate-200 p-8 text-center space-y-4">
        <p className="text-sm text-slate-700">{error || 'Este curso no se encuentra publicado.'}</p>
        <Link to="/cursos" className="inline-block rounded-lg bg-brand-600 text-white font-semibold py-2 px-4 text-sm">
          Volver al catálogo de cursos
        </Link>
      </div>
    );
  }

  return (
    <article className="max-w-4xl mx-auto space-y-6">
      <nav aria-label="Migas de pan" className="text-xs text-slate-500 flex items-center gap-2">
        <Link to="/" className="hover:underline">Inicio</Link>
        <span>/</span>
        <Link to="/cursos" className="hover:underline">Cursos</Link>
        <span>/</span>
        <span className="text-slate-800 font-semibold">{curso.titulo}</span>
      </nav>

      <header className="bg-white rounded-2xl border border-slate-200 overflow-hidden shadow-sm">
        {curso.portadaUrl && (
          <img src={curso.portadaUrl} alt={`Portada del curso ${curso.titulo}`} className="h-56 w-full object-cover" />
        )}
        <div className="p-6 sm:p-8 space-y-4">
          <div className="flex flex-wrap items-center gap-2 text-xs font-bold">
            <span
              className={`px-3 py-1 rounded-full ${
                curso.tipoAcceso === 'PREMIUM'
                  ? 'bg-amber-100 text-amber-900 border border-amber-300'
                  : 'bg-emerald-100 text-emerald-800 border border-emerald-200'
              }`}
            >
              {curso.tipoAcceso === 'PREMIUM' ? 'EXCLUSIVO PREMIUM (DONACIÓN)' : 'CURSO GRATUITO'}
            </span>
            <span className="px-3 py-1 rounded-full bg-slate-100 text-slate-700">{curso.categoria}</span>
            <span className="px-3 py-1 rounded-full bg-sky-50 text-brand-700">Modalidad: {curso.modalidad}</span>
          </div>

          <h1 className="text-2xl sm:text-3xl font-bold text-slate-900">{curso.titulo}</h1>
          <p className="text-sm text-slate-700 leading-relaxed whitespace-pre-line">{curso.descripcion}</p>
          <p className="text-xs text-slate-500">
            Docente: <strong>{curso.nombreDocente}</strong> · Total módulos: <strong>{curso.cantidadModulos}</strong> · Incluye certificado PDF al aprobar.
          </p>

          {alertaPremium && (
            <div className="p-4 rounded-xl bg-amber-50 border border-amber-300 text-sm text-amber-950 flex flex-wrap items-center justify-between gap-3">
              <span>{alertaPremium}</span>
              <button
                type="button"
                onClick={() => navigate('/estudiante/donar')}
                className="rounded-lg bg-amber-600 hover:bg-amber-700 text-white font-semibold px-4 py-1.5 text-xs"
              >
                Ir a Donaciones
              </button>
            </div>
          )}

          {error && <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>}

          <div className="flex flex-wrap gap-3 pt-2">
            <button
              type="button"
              disabled={inscribiendo}
              onClick={manejarInscribirse}
              className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-6 text-sm transition disabled:opacity-60"
            >
              {inscribiendo
                ? 'Procesando...'
                : !usuario
                  ? 'Iniciar sesión para inscribirme'
                  : usuario.rol === 'ESTUDIANTE'
                    ? 'Inscribirme / Ir al aula'
                    : 'Gestionar módulos del curso'}
            </button>
            <Link
              to="/cursos"
              className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2.5 px-5 text-sm transition"
            >
              Volver al catálogo
            </Link>
          </div>
        </div>
      </header>

      <section className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-3">
        <h2 className="text-lg font-bold text-slate-900">Contenido y Temario del Curso</h2>
        {curso.modulos.length === 0 ? (
          <p className="text-xs text-slate-500">El docente publicará próximamente los módulos de este curso.</p>
        ) : (
          <ol className="divide-y divide-slate-100">
            {curso.modulos.map((m) => (
              <li key={m.id} className="py-3 flex flex-wrap items-start justify-between gap-2">
                <div>
                  <p className="text-sm font-semibold text-slate-900">
                    Módulo {m.numeroOrden}: {m.titulo}
                  </p>
                  <p className="text-xs text-slate-600 mt-0.5">{m.descripcion}</p>
                </div>
                <span className="text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-slate-100 text-slate-700 shrink-0">
                  {m.tipoClase === 'YOUTUBE' ? 'Video' : 'En Vivo'}
                  {m.duracionMinutos ? ` · ${m.duracionMinutos} min` : ''}
                </span>
              </li>
            ))}
          </ol>
        )}
      </section>
    </article>
  );
}
