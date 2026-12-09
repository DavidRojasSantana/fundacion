import { useNavigate } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';

export default function PaginaMembresiaEstudiante() {
  const navigate = useNavigate();
  const { usuario, membresiaExpiradaRecien, cerrarSesionContexto, limpiarAvisoExpiracion } = usarSesion();

  if (!usuario) return null;

  const esPremium = usuario.esPremium && usuario.tipoMembresia === 'PREMIUM';
  const fechaFormateada = usuario.fechaFinPremium
    ? new Date(usuario.fechaFinPremium).toLocaleDateString('es-CO', {
        year: 'numeric',
        month: 'long',
        day: 'numeric'
      })
    : null;

  async function manejarSalir() {
    await cerrarSesionContexto();
    navigate('/login', { replace: true });
  }

  return (
    <div className="max-w-2xl mx-auto space-y-5">
      {membresiaExpiradaRecien && (
        <div className="p-4 rounded-xl bg-amber-50 border border-amber-300 text-sm text-amber-900 flex items-start justify-between gap-3">
          <p>
            <strong>Aviso importante:</strong> Su donación mensual ha vencido. Renueve su donación para recuperar el
            acceso a los cursos Premium.
          </p>
          <button
            type="button"
            onClick={limpiarAvisoExpiracion}
            className="text-xs font-semibold underline shrink-0"
          >
            Entendido
          </button>
        </div>
      )}

      <div
        className={`rounded-2xl border p-6 sm:p-8 shadow-sm bg-white ${
          esPremium ? 'border-amber-300' : 'border-slate-200'
        }`}
      >
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Bienvenido(a)</p>
            <h1 className="text-2xl font-bold text-slate-900 mt-0.5">{usuario.nombreCompleto}</h1>
            <p className="text-xs text-slate-500">{usuario.correo}</p>
          </div>

          <span
            className={`px-4 py-1.5 rounded-full text-xs font-bold tracking-wide ${
              esPremium
                ? 'bg-amber-100 text-amber-900 border border-amber-300'
                : 'bg-slate-100 text-slate-800 border border-slate-300'
            }`}
          >
            {esPremium ? 'USUARIO PREMIUM' : 'USUARIO GENERAL'}
          </span>
        </div>

        <div className="mt-6 p-4 rounded-xl bg-slate-50 border border-slate-200 text-sm text-slate-700 space-y-1.5">
          {esPremium ? (
            <>
              <p className="font-semibold text-slate-900">
                Tu membresía Premium está activa y tienes acceso completo a todos los cursos (gratuitos y de pago).
              </p>
              {fechaFormateada && (
                <p className="text-xs text-slate-600">
                  Fecha de vencimiento de tu periodo mensual actual: <strong>{fechaFormateada}</strong>
                </p>
              )}
            </>
          ) : (
            <>
              <p className="font-semibold text-slate-900">
                Actualmente eres Usuario General y tienes acceso a todos los cursos gratuitos de la fundación.
              </p>
              <p className="text-xs text-slate-600">
                Si deseas acceder también a los cursos exclusivos de pago, realiza una donación mensual para activar tu
                cuenta Premium durante 30 días.
              </p>
            </>
          )}
        </div>

        {/* Botones exactos definidos en RQ04 / CU04 */}
        <div className="mt-6 grid grid-cols-1 sm:grid-cols-3 gap-3">
          {esPremium ? (
            <>
              <button
                type="button"
                onClick={() => navigate('/cursos')}
                className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-4 text-sm transition"
              >
                Ver todos los cursos
              </button>
              <button
                type="button"
                onClick={() => navigate('/estudiante/donaciones/historial')}
                className="rounded-lg border border-amber-400 bg-amber-50 hover:bg-amber-100 text-amber-900 font-semibold py-2.5 px-4 text-sm transition"
              >
                Historial de donaciones
              </button>
            </>
          ) : (
            <>
              <button
                type="button"
                onClick={() => navigate('/estudiante/donar')}
                className="rounded-lg bg-amber-500 hover:bg-amber-600 text-white font-semibold py-2.5 px-4 text-sm transition"
              >
                Hacer donación (Pasar a Premium)
              </button>
              <button
                type="button"
                onClick={() => navigate('/cursos')}
                className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-4 text-sm transition"
              >
                Ver cursos
              </button>
            </>
          )}

          <button
            type="button"
            onClick={manejarSalir}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2.5 px-4 text-sm transition"
          >
            Salir
          </button>
        </div>

        <div className="mt-4 flex flex-wrap items-center justify-between gap-3 pt-3 border-t border-slate-100">
          <button
            type="button"
            onClick={() => navigate('/asistente-ia')}
            className="rounded-lg bg-purple-600 hover:bg-purple-700 text-white font-semibold py-2 px-4 text-xs transition"
          >
            Consultar Asistente de Orientación IA
          </button>

          {!esPremium && (
            <button
              type="button"
              onClick={() => navigate('/estudiante/donaciones/historial')}
              className="text-xs font-semibold text-brand-700 hover:underline"
            >
              Ver mi historial previo de donaciones &rarr;
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
