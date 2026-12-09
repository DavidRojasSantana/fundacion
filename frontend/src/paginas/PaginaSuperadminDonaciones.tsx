import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import {
  apiAbrirComprobanteProtegido,
  apiAprobarDonacionAdmin,
  apiListarDonacionesAdmin,
  apiRechazarDonacionAdmin
} from '../servicios/apiCliente';
import type { DonacionDetalleDto } from '../tipos/dominio';

export default function PaginaSuperadminDonaciones() {
  const navigate = useNavigate();
  const { cerrarSesionContexto } = usarSesion();

  const [estadoFiltro, setEstadoFiltro] = useState('TODOS');
  const [donaciones, setDonaciones] = useState<DonacionDetalleDto[]>([]);
  const [cargando, setCargando] = useState(true);
  const [procesandoId, setProcesandoId] = useState<number | null>(null);
  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const cargarDonaciones = useCallback(async () => {
    setCargando(true);
    setError(null);
    try {
      const lista = await apiListarDonacionesAdmin(estadoFiltro);
      setDonaciones(lista);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No fue posible consultar las donaciones');
    } finally {
      setCargando(false);
    }
  }, [estadoFiltro]);

  useEffect(() => {
    cargarDonaciones();
  }, [cargarDonaciones]);

  async function manejarDecision(id: number, aprobar: boolean) {
    setError(null);
    setMensaje(null);
    setProcesandoId(id);
    try {
      const res = aprobar
        ? await apiAprobarDonacionAdmin(id)
        : await apiRechazarDonacionAdmin(id);
      setMensaje(
        aprobar
          ? `Donación ${res.referenciaTransaccion} aprobada (+30 días Premium para ${res.correoEstudiante})`
          : `Donación ${res.referenciaTransaccion} marcada como rechazada`
      );
      cargarDonaciones();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al procesar la validación');
    } finally {
      setProcesandoId(null);
    }
  }

  async function abrirComprobante(url: string) {
    setError(null);
    try {
      await apiAbrirComprobanteProtegido(url);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo visualizar el comprobante');
    }
  }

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
        <span className="px-4 py-2 rounded-lg text-sm font-semibold bg-brand-600 text-white">
          3. Auditoría y Validación de Donaciones
        </span>
        <Link
          to="/superadmin/configuracion"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          4. Configuración Global
        </Link>
        <Link
          to="/superadmin/auditoria"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          5. Auditoría
        </Link>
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
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-amber-100 text-amber-900">
            AUDITORÍA DE PAGOS Y MEMBRESÍAS MENSUALES (30 DÍAS)
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">Control de Donaciones y Comprobantes</h1>
          <p className="text-xs text-slate-500">
            Revisa transacciones automáticas de pasarela y valida transferencias bancarias manuales.
          </p>
        </div>

        <div className="flex items-center gap-3">
          <select
            value={estadoFiltro}
            onChange={(e) => setEstadoFiltro(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
          >
            <option value="TODOS">Todos los estados</option>
            <option value="PENDING">Pendientes de revisión</option>
            <option value="APPROVED">Aprobadas</option>
            <option value="REJECTED">Rechazadas</option>
          </select>

          <button
            type="button"
            onClick={manejarSalir}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm"
          >
            Salir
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

      <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 border-b border-slate-200 text-xs uppercase text-slate-600">
              <tr>
                <th className="px-4 py-3">Referencia / Estudiante</th>
                <th className="px-4 py-3">Montos (Fijo + Extra)</th>
                <th className="px-4 py-3">Método / Comprobante</th>
                <th className="px-4 py-3">Estado / Vigencia</th>
                <th className="px-4 py-3 text-right">Validación</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {cargando ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    Consultando registro de donaciones...
                  </td>
                </tr>
              ) : donaciones.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    No existen donaciones registradas para el filtro seleccionado.
                  </td>
                </tr>
              ) : (
                donaciones.map((d) => (
                  <tr key={d.id} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3">
                      <p className="font-bold text-slate-900">{d.referenciaTransaccion}</p>
                      <p className="text-xs text-slate-600">{d.correoEstudiante}</p>
                      <p className="text-[11px] text-slate-400">
                        Donante: {d.nombreDonante} ({d.tipoDocumento} {d.numeroDocumento})
                      </p>
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-bold text-slate-900">
                        Total: ${d.montoTotal.toFixed(2)} {d.moneda}
                      </p>
                      <p className="text-slate-500">
                        Base: ${d.montoFijoBase.toFixed(2)} + Extra: ${d.montoAdicional.toFixed(2)}
                      </p>
                    </td>
                    <td className="px-4 py-3 text-xs space-y-1">
                      <span className="inline-block px-2 py-0.5 rounded bg-slate-100 font-semibold text-slate-700">
                        {d.metodoPago === 'PASARELA_ONLINE' ? 'Pasarela Online' : 'Transferencia Manual'}
                      </span>
                      {d.referenciaBanco && <p className="text-slate-500">Ref. Banco: {d.referenciaBanco}</p>}
                      {d.comprobanteUrl && (
                        <button
                          type="button"
                          onClick={() => abrirComprobante(d.comprobanteUrl!)}
                          className="block text-brand-700 underline font-semibold"
                        >
                          Ver comprobante adjunto
                        </button>
                      )}
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <span
                        className={`px-2.5 py-0.5 rounded-full font-bold ${
                          d.estado === 'APPROVED'
                            ? 'bg-emerald-100 text-emerald-800'
                            : d.estado === 'PENDING'
                              ? 'bg-amber-100 text-amber-900'
                              : 'bg-red-100 text-red-800'
                        }`}
                      >
                        {d.estado}
                      </span>
                      {d.periodoInicio && d.periodoFin && (
                        <p className="text-[11px] text-slate-500 mt-1">
                          {d.periodoInicio} &rarr; {d.periodoFin}
                        </p>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                      {d.estado === 'PENDING' ? (
                        <>
                          <button
                            type="button"
                            disabled={procesandoId === d.id}
                            onClick={() => manejarDecision(d.id, true)}
                            className="rounded bg-emerald-600 hover:bg-emerald-700 text-white px-3 py-1.5 text-xs font-semibold disabled:opacity-50"
                          >
                            Aprobar (+30d)
                          </button>
                          <button
                            type="button"
                            disabled={procesandoId === d.id}
                            onClick={() => manejarDecision(d.id, false)}
                            className="rounded border border-red-300 hover:bg-red-50 text-red-700 px-3 py-1.5 text-xs font-medium disabled:opacity-50"
                          >
                            Rechazar
                          </button>
                        </>
                      ) : (
                        <span className="text-xs text-slate-400">Auditado</span>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
