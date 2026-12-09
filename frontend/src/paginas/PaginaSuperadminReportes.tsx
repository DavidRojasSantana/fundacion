import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiDescargarReporteCsv, apiObtenerResumenReportes, type TipoReporte } from '../servicios/apiCliente';

const TARJETAS: { clave: string; etiqueta: string; moneda?: boolean }[] = [
  { clave: 'totalUsuarios', etiqueta: 'Usuarios registrados' },
  { clave: 'totalEstudiantes', etiqueta: 'Estudiantes' },
  { clave: 'estudiantesPremium', etiqueta: 'Estudiantes Premium vigentes' },
  { clave: 'totalDocentes', etiqueta: 'Docentes' },
  { clave: 'cursosPublicados', etiqueta: 'Cursos publicados' },
  { clave: 'totalInscripciones', etiqueta: 'Inscripciones' },
  { clave: 'cursosCompletados', etiqueta: 'Cursos completados' },
  { clave: 'donacionesPendientes', etiqueta: 'Donaciones pendientes' },
  { clave: 'montoRecaudado', etiqueta: 'Monto recaudado (aprobado)', moneda: true }
];

const REPORTES: { tipo: TipoReporte; titulo: string; detalle: string }[] = [
  { tipo: 'usuarios', titulo: 'Usuarios y membresías', detalle: 'Rol, estado, tipo de membresía y vencimiento Premium.' },
  { tipo: 'donaciones', titulo: 'Donaciones', detalle: 'Referencia, método, estado, montos y periodo cubierto.' },
  { tipo: 'cursos', titulo: 'Cursos y finalización', detalle: 'Inscritos, completados y tasa de finalización por curso.' }
];

const NAV = [
  ['/superadmin/usuarios', '1. Gestión de Usuarios'],
  ['/superadmin/cursos', '2. Administración de Cursos'],
  ['/superadmin/donaciones', '3. Validación de Donaciones'],
  ['/superadmin/configuracion', '4. Configuración Global'],
  ['/superadmin/auditoria', '5. Auditoría'],
  ['/superadmin/chats-ia', '6. Chats IA & RAG']
];

/** HU27: panel de métricas y exportación CSV compatible con Excel. */
export default function PaginaSuperadminReportes() {
  const [resumen, setResumen] = useState<Record<string, number> | null>(null);
  const [descargando, setDescargando] = useState<TipoReporte | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiObtenerResumenReportes()
      .then(setResumen)
      .catch((err) => setError(err instanceof Error ? err.message : 'No se pudieron cargar las métricas'));
  }, []);

  async function descargar(tipo: TipoReporte) {
    setError(null);
    setDescargando(tipo);
    try {
      await apiDescargarReporteCsv(tipo);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al exportar');
    } finally {
      setDescargando(null);
    }
  }

  return (
    <div className="space-y-6">
      <nav aria-label="Secciones del Superusuario" className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
        {NAV.map(([ruta, texto]) => (
          <Link key={ruta} to={ruta}
            className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-700 hover:bg-white border border-transparent hover:border-slate-200">
            {texto}
          </Link>
        ))}
        <span aria-current="page" className="px-4 py-2 rounded-lg text-sm font-semibold bg-brand-600 text-white">
          7. Reportes
        </span>
      </nav>

      <header className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
        <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-brand-100 text-brand-900">
          REPORTES ADMINISTRATIVOS (RQ27 / HU27)
        </span>
        <h1 className="text-2xl font-bold text-slate-900 mt-1.5">Métricas y exportación de datos</h1>
      </header>

      {error && <div role="alert" className="p-3.5 rounded-xl bg-red-50 border border-red-300 text-sm text-red-900">{error}</div>}

      <section aria-label="Métricas generales" className="grid grid-cols-2 md:grid-cols-3 gap-4">
        {TARJETAS.map((t) => (
          <article key={t.clave} className="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
            <p className="text-xs font-semibold text-slate-600">{t.etiqueta}</p>
            <p className="text-2xl font-bold text-slate-900 mt-1">
              {resumen ? (t.moneda ? `$${Number(resumen[t.clave] ?? 0).toFixed(2)}` : resumen[t.clave] ?? 0) : '…'}
            </p>
          </article>
        ))}
      </section>

      <section aria-labelledby="titulo-export" className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
        <h2 id="titulo-export" className="text-lg font-bold text-slate-900">Exportar a CSV (se abre en Excel)</h2>
        <ul className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {REPORTES.map((r) => (
            <li key={r.tipo} className="p-4 rounded-xl border border-slate-200 space-y-2">
              <p className="text-sm font-bold text-slate-900">{r.titulo}</p>
              <p className="text-xs text-slate-600">{r.detalle}</p>
              <button type="button" onClick={() => descargar(r.tipo)} disabled={descargando !== null}
                className="rounded-lg bg-emerald-700 hover:bg-emerald-800 text-white font-semibold py-2 px-4 text-xs disabled:opacity-60">
                {descargando === r.tipo ? 'Generando...' : 'Descargar CSV'}
              </button>
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}
