import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import { apiConfirmarCheckoutSandbox, apiObtenerDonacionPorRef } from '../servicios/apiCliente';
import type { DonacionDetalleDto } from '../tipos/dominio';

export default function PaginaCheckoutPasarela() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { refrescarPerfilSesion } = usarSesion();

  const ref = searchParams.get('ref') || '';
  const [donacion, setDonacion] = useState<DonacionDetalleDto | null>(null);
  const [cargando, setCargando] = useState(true);
  const [procesando, setProcesando] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!ref) {
      setError('No se especificó una referencia de transacción válida.');
      setCargando(false);
      return;
    }
    apiObtenerDonacionPorRef(ref)
      .then(setDonacion)
      .catch((err) => setError(err instanceof Error ? err.message : 'Error al consultar la transacción'))
      .finally(() => setCargando(false));
  }, [ref]);

  async function procesarEnPasarela(aprobar: boolean) {
    setError(null);
    setProcesando(true);
    try {
      const actualizada = await apiConfirmarCheckoutSandbox(ref, aprobar);
      setDonacion(actualizada);
      if (aprobar) {
        await refrescarPerfilSesion();
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al confirmar la transacción');
    } finally {
      setProcesando(false);
    }
  }

  if (cargando) {
    return <div className="text-center py-12 text-sm text-slate-500">Conectando con pasarela de pagos...</div>;
  }

  return (
    <div className="max-w-lg mx-auto bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm space-y-5">
      <div>
        <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-sky-100 text-brand-700">
          PASARELA DE PAGOS SEGURA (PCI-DSS · WEBHOOK HMAC-SHA256)
        </span>
        <h1 className="text-xl font-bold text-slate-900 mt-2">Confirmación de Donación en Línea</h1>
        <p className="text-xs text-slate-500 mt-1">
          Los datos financieros se procesan en la pasarela certificada; el servidor de la fundación solo recibe la
          notificación firmada del resultado.
        </p>
      </div>

      {error && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      {donacion && (
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 text-xs space-y-1.5 text-slate-700">
          <p>
            Referencia de transacción: <strong>{donacion.referenciaTransaccion}</strong>
          </p>
          <p>
            Donante: <strong>{donacion.nombreDonante}</strong> ({donacion.tipoDocumento} {donacion.numeroDocumento})
          </p>
          <p>
            Desglose: Base <strong>${donacion.montoFijoBase.toFixed(2)}</strong> + Adicional{' '}
            <strong>${donacion.montoAdicional.toFixed(2)}</strong>
          </p>
          <p className="text-sm font-extrabold text-slate-900 pt-1">
            Total: ${donacion.montoTotal.toFixed(2)} {donacion.moneda}
          </p>
          <p>
            Estado actual:{' '}
            <strong
              className={
                donacion.estado === 'APPROVED'
                  ? 'text-emerald-700'
                  : donacion.estado === 'REJECTED'
                    ? 'text-red-700'
                    : 'text-amber-700'
              }
            >
              {donacion.estado}
            </strong>
          </p>
        </div>
      )}

      {donacion?.estado === 'PENDING' && (
        <div className="space-y-3 pt-1">
          <button
            type="button"
            disabled={procesando}
            onClick={() => procesarEnPasarela(true)}
            className="w-full rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white font-bold py-2.5 px-4 text-sm transition disabled:opacity-60"
          >
            {procesando ? 'Verificando firma HMAC...' : 'Confirmar Pago Aprobado (+30 días Premium)'}
          </button>
          <button
            type="button"
            disabled={procesando}
            onClick={() => procesarEnPasarela(false)}
            className="w-full rounded-lg border border-red-300 hover:bg-red-50 text-red-700 font-medium py-2 px-4 text-xs transition disabled:opacity-60"
          >
            Simular Pago Rechazado / Cancelado
          </button>
        </div>
      )}

      {donacion?.estado === 'APPROVED' && (
        <div className="space-y-3">
          <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-300 text-sm text-emerald-900">
            <strong>¡Pago aprobado!</strong> Tu membresía <strong>Usuario Premium</strong> está activa desde{' '}
            {donacion.periodoInicio} hasta <strong>{donacion.periodoFin}</strong>.
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <button
              type="button"
              onClick={() => navigate('/cursos')}
              className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-4 text-sm"
            >
              Explorar Cursos Premium
            </button>
            <button
              type="button"
              onClick={() => navigate('/estudiante/bienvenida')}
              className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2.5 px-4 text-sm"
            >
              Ver mi Membresía
            </button>
          </div>
        </div>
      )}

      {donacion?.estado === 'REJECTED' && (
        <div className="space-y-3">
          <div className="p-4 rounded-xl bg-red-50 border border-red-200 text-xs text-red-800">
            La transacción fue rechazada. Tu cuenta permanece como Usuario General sin cargos aplicados.
          </div>
          <button
            type="button"
            onClick={() => navigate('/estudiante/donar')}
            className="w-full rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-4 text-sm"
          >
            Intentar nuevamente
          </button>
        </div>
      )}
    </div>
  );
}
