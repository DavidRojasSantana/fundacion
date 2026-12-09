import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import { apiListarLogsAuditoriaAdmin } from '../servicios/apiCliente';
import type { LogAuditoriaDto, PaginaRespuesta } from '../tipos/dominio';

export default function PaginaSuperadminAuditoria() {
  const navigate = useNavigate();
  const { cerrarSesionContexto } = usarSesion();

  const [pagina, setPagina] = useState(0);
  const [datos, setDatos] = useState<PaginaRespuesta<LogAuditoriaDto> | null>(null);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const cargarLogs = useCallback(async () => {
    setCargando(true);
    setError(null);
    try {
      const res = await apiListarLogsAuditoriaAdmin(pagina, 15);
      setDatos(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al consultar la bitácora de auditoría');
    } finally {
      setCargando(false);
    }
  }, [pagina]);

  useEffect(() => {
    cargarLogs();
  }, [cargarLogs]);

  async function manejarSalir() {
    await cerrarSesionContexto();
    navigate('/login', { replace: true });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
        <Link
          to="/superadmin/usuarios"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          1. Gestión de Usuarios
        </Link>
        <Link
          to="/superadmin/cursos"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          2. Administración de Cursos
        </Link>
        <Link
          to="/superadmin/donaciones"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          3. Validación de Donaciones
        </Link>
        <Link
          to="/superadmin/configuracion"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          4. Configuración Global
        </Link>
        <span className="px-4 py-2 rounded-lg text-sm font-semibold bg-brand-600 text-white">
          5. Auditoría y Respaldos
        </span>
        <Link
          to="/superadmin/chats-ia"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          6. Chats IA &amp; RAG
        </Link>
        <Link
          to="/superadmin/reportes"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          7. Reportes
        </Link>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-emerald-100 text-emerald-900">
            SEGURIDAD Y TRAZABILIDAD (RQ26 / HU-T04)
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">Bitácora de Auditoría y Respaldos Diarios</h1>
          <p className="text-xs text-slate-500">
            Servicio <code>postgres-backup</code> activo en Docker Compose con respaldos diarios comprimidos (
            <code>.sql.gz</code>) y retención automática de 14 días.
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

      {error && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 border-b border-slate-200 text-xs uppercase text-slate-600">
              <tr>
                <th className="px-4 py-3">Fecha y Hora</th>
                <th className="px-4 py-3">Actor ID</th>
                <th className="px-4 py-3">Acción Ejecutada</th>
                <th className="px-4 py-3">Entidad Afectada</th>
                <th className="px-4 py-3">Detalle</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-xs">
              {cargando ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    Consultando eventos de auditoría...
                  </td>
                </tr>
              ) : !datos || datos.content.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    Aún no hay acciones administrativas registradas.
                  </td>
                </tr>
              ) : (
                datos.content.map((logItem) => (
                  <tr key={logItem.id} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3 text-slate-500">
                      {logItem.fechaHora.slice(0, 19).replace('T', ' ')}
                    </td>
                    <td className="px-4 py-3 font-semibold text-slate-700">#{logItem.actorId ?? '-'}</td>
                    <td className="px-4 py-3">
                      <span className="px-2 py-0.5 rounded bg-slate-100 font-bold text-slate-800">
                        {logItem.accion}
                      </span>
                    </td>
                    <td className="px-4 py-3 font-medium text-slate-800">{logItem.entidadAfectada}</td>
                    <td className="px-4 py-3 text-slate-600">{logItem.detalle || '—'}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {datos && datos.totalPages > 1 && (
          <div className="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600">
            <span>
              Página {datos.number + 1} de {datos.totalPages} ({datos.totalElements} eventos)
            </span>
            <div className="space-x-2">
              <button
                type="button"
                disabled={pagina <= 0}
                onClick={() => setPagina((p) => Math.max(0, p - 1))}
                className="px-3 py-1 rounded border border-slate-300 disabled:opacity-40"
              >
                Anterior
              </button>
              <button
                type="button"
                disabled={pagina + 1 >= datos.totalPages}
                onClick={() => setPagina((p) => p + 1)}
                className="px-3 py-1 rounded border border-slate-300 disabled:opacity-40"
              >
                Siguiente
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
