import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { apiReenviarOtp, apiVerificarOtp, ErrorPeticionApi } from '../servicios/apiCliente';

export default function PaginaVerificacionOtp() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const [correo, setCorreo] = useState(searchParams.get('correo') || '');
  const [codigoOtp, setCodigoOtp] = useState('');
  const [segundosEspera, setSegundosEspera] = useState(60);
  const [procesando, setProcesando] = useState(false);
  const [mensajeExito, setMensajeExito] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (segundosEspera <= 0) return;
    const timer = setInterval(() => setSegundosEspera((s) => Math.max(0, s - 1)), 1000);
    return () => clearInterval(timer);
  }, [segundosEspera]);

  async function manejarVerificar(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMensajeExito(null);

    if (!/^\d{6}$/.test(codigoOtp.trim())) {
      setError('Debe ingresar el código de 6 dígitos');
      return;
    }

    setProcesando(true);
    try {
      await apiVerificarOtp(correo.trim(), codigoOtp.trim());
      setMensajeExito('Correo verificado correctamente. Redirigiendo al inicio de sesión...');
      setTimeout(() => navigate(`/login?verificado=1&correo=${encodeURIComponent(correo.trim())}`), 1200);
    } catch (err) {
      if (err instanceof ErrorPeticionApi) {
        setError(err.message);
      } else {
        setError('No fue posible verificar el código en este momento.');
      }
    } finally {
      setProcesando(false);
    }
  }

  async function manejarReenviar() {
    if (!correo.trim() || segundosEspera > 0) return;
    setError(null);
    setMensajeExito(null);
    setProcesando(true);
    try {
      const res = await apiReenviarOtp(correo.trim());
      setMensajeExito(res.mensaje);
      setSegundosEspera(60);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al reenviar código');
    } finally {
      setProcesando(false);
    }
  }

  return (
    <div className="max-w-md mx-auto bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm">
      <h1 className="text-2xl font-bold text-slate-900">Verificación de Correo</h1>
      <p className="text-sm text-slate-600 mt-1">
        Ingresa el código numérico de 6 dígitos enviado a tu correo electrónico (vigencia de 15 minutos).
      </p>

      {mensajeExito && (
        <div className="mt-4 p-3.5 rounded-lg bg-emerald-50 border border-emerald-200 text-sm text-emerald-800">
          {mensajeExito}
        </div>
      )}

      {error && (
        <div className="mt-4 p-3.5 rounded-lg bg-red-50 border border-red-200 text-sm text-red-800">
          {error}
        </div>
      )}

      <form onSubmit={manejarVerificar} className="mt-6 space-y-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Correo electrónico registrado</label>
          <input
            type="email"
            required
            value={correo}
            onChange={(e) => setCorreo(e.target.value)}
            className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-brand-600 focus:outline-none"
          />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Código de 6 dígitos</label>
          <input
            type="text"
            inputMode="numeric"
            maxLength={6}
            required
            value={codigoOtp}
            onChange={(e) => setCodigoOtp(e.target.value.replace(/\D/g, ''))}
            placeholder="000000"
            className="w-full tracking-widest text-center text-xl font-bold rounded-lg border border-slate-300 px-3.5 py-2.5 focus:border-brand-600 focus:outline-none"
          />
        </div>

        <button
          type="submit"
          disabled={procesando}
          className="w-full rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-4 text-sm transition disabled:opacity-60"
        >
          {procesando ? 'Verificando...' : 'Verificar cuenta'}
        </button>

        <div className="flex flex-col sm:flex-row gap-3 pt-1">
          <button
            type="button"
            disabled={segundosEspera > 0 || procesando}
            onClick={manejarReenviar}
            className="flex-1 rounded-lg border border-brand-600 text-brand-700 hover:bg-sky-50 font-medium py-2 px-3 text-xs transition disabled:opacity-50"
          >
            {segundosEspera > 0 ? `Reenviar código (${segundosEspera}s)` : 'Reenviar código'}
          </button>
          <button
            type="button"
            onClick={() => navigate('/login')}
            className="flex-1 rounded-lg border border-slate-300 hover:bg-slate-50 text-slate-700 font-medium py-2 px-3 text-xs transition"
          >
            Salir
          </button>
        </div>
      </form>
    </div>
  );
}
