import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  apiDescargarReciboDonacionPdf,
  apiListarMiHistorialDonaciones
} from '../servicios/apiCliente';
import type { DonacionDetalleDto, PaginaRespuesta } from '../tipos/dominio';

export default function PaginaHistorialDonaciones() {
  const navigate = useNavigate();

  const [pagina, setPagina] = useState(0);
  const [datos, setDatos] = useState<PaginaRespuesta<DonacionDetalleDto> | null>(null);
  const [cargando, setCargando] = useState(true);
  const [descargandoId, setDescargandoId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const cargarHistorial = useCallback(async () => {
    setCargando(true);
    setError(null);
    try {
      const res = await apiListarMiHistorialDonaciones(pagina, 8);
      setDatos(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No fue posible consultar tu historial de donaciones');
    } finally {
      setCargando(false);
    }
  }, [pagina]);

  useEffect(() => {
    cargarHistorial();
  }, [cargarHistorial]);

  async function manejarDescargaPdf(d: DonacionDetalleDto) {
    setError(null);
    setDescargandoId(d.id);
    try {
      await apiDescargarReciboDonacionPdf(d.id, d.referenciaTransaccion);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo generar el recibo en este momento');
    } finally {
      setDescargandoId(null);
    }
  }

  const hoyIso = new Date().toISOString().slice(0, 10);

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-amber-100 text-amber-900">
            MIS APORTES · HISTORIAL Y RECIBOS PDF (RQ19 / CU16)
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">Historial de Donaciones Mensuales</h1>
          <p className="text-xs text-slate-500">
            Consulta tus aportes mensuales, fechas de vigencia Premium y descarga tus comprobantes oficiales en PDF.
          </p>
        </div>

        <div className="flex gap-3">
          <button
            type="button"
            onClick={() => navigate('/estudiante/donar')}
            className="rounded-lg bg-amber-500 hover:bg-amber-600 text-white font-semibold py-2 px-4 text-sm transition"
          >
            + Nueva donación
          </button>
          <button
            type="button"
            onClick={() => navigate('/estudiante/bienvenida')}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
          >
            Salir
          </button>
        </div>
      </div>

      {error && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      {cargando ? (
        <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-500">
          Cargando historial de donaciones...
        </div>
      ) : !datos || datos.content.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-10 text-center space-y-4">
          <p className="text-sm text-slate-600 font-medium">Aún no registra donaciones</p>
          <button
            type="button"
            onClick={() => navigate('/estudiante/donar')}
            className="rounded-lg bg-amber-500 hover:bg-amber-600 text-white font-semibold py-2.5 px-5 text-sm transition"
          >
            Hacer donación
          </button>
        </div>
      ) : (
        <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 border-b border-slate-200 text-xs uppercase text-slate-600">
                <tr>
                  <th className="px-4 py-3">ID Transacción / Fecha</th>
                  <th className="px-4 py-3">Montos (Fijo + Adicional)</th>
                  <th className="px-4 py-3">Método</th>
                  <th className="px-4 py-3">Periodo Vigencia</th>
                  <th className="px-4 py-3">Estado</th>
                  <th className="px-4 py-3 text-right">Recibo</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {datos.content.map((d) => {
                  const vencido = d.estado === 'APPROVED' && d.periodoFin !== null && d.periodoFin < hoyIso;
                  const etiquetaEstado = vencido
                    ? 'Vencido'
                    : d.estado === 'APPROVED'
                      ? 'Aprobado'
                      : d.estado === 'PENDING'
                        ? 'Pendiente'
                        : 'Rechazado';

                  return (
                    <tr key={d.id} className="hover:bg-slate-50/70">
                      <td className="px-4 py-3">
                        <p className="font-bold text-slate-900">{d.referenciaTransaccion}</p>
                        <p className="text-xs text-slate-500">{d.fechaCreacion.slice(0, 16).replace('T', ' ')}</p>
                      </td>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-bold text-slate-900">
                          ${d.montoTotal.toFixed(2)} {d.moneda}
                        </p>
                        <p className="text-slate-500">
                          Base ${d.montoFijoBase.toFixed(2)} + Extra ${d.montoAdicional.toFixed(2)}
                        </p>
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-700">
                        {d.metodoPago === 'PASARELA_ONLINE' ? 'Pasarela Online' : 'Transferencia'}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {d.periodoInicio && d.periodoFin ? `${d.periodoInicio} al ${d.periodoFin}` : '—'}
                      </td>
                      <td className="px-4 py-3">
                        <span
                          className={`px-2.5 py-0.5 rounded-full text-xs font-bold ${
                            etiquetaEstado === 'Aprobado'
                              ? 'bg-emerald-100 text-emerald-800'
                              : etiquetaEstado === 'Vencido'
                                ? 'bg-slate-200 text-slate-700'
                                : etiquetaEstado === 'Pendiente'
                                  ? 'bg-amber-100 text-amber-900'
                                  : 'bg-red-100 text-red-800'
                          }`}
                        >
                          {etiquetaEstado}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-right whitespace-nowrap">
                        {d.estado === 'APPROVED' ? (
                          <button
                            type="button"
                            disabled={descargandoId === d.id}
                            onClick={() => manejarDescargaPdf(d)}
                            className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold px-3 py-1.5 text-xs transition disabled:opacity-50"
                          >
                            {descargandoId === d.id ? 'Generando...' : 'Descargar recibo PDF'}
                          </button>
                        ) : (
                          <span className="text-xs text-slate-400">No disponible</span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {datos.totalPages > 1 && (
            <div className="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600">
              <span>
                Página {datos.number + 1} de {datos.totalPages} ({datos.totalElements} registros)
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
      )}
    </div>
  );
}
