import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { apiRestablecerClaveConOtp, apiSolicitarRecuperacionClave } from '../servicios/apiCliente';

export default function PaginaRecuperarClave() {
  const navigate = useNavigate();

  const [paso, setPaso] = useState<1 | 2>(1);
  const [correo, setCorreo] = useState('');
  const [codigoOtp, setCodigoOtp] = useState('');
  const [nuevaContrasena, setNuevaContrasena] = useState('');
  const [confirmarContrasena, setConfirmarContrasena] = useState('');

  const [segundosEspera, setSegundosEspera] = useState(0);
  const [procesando, setProcesando] = useState(false);
  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (segundosEspera <= 0) return;
    const t = setInterval(() => setSegundosEspera((s) => Math.max(0, s - 1)), 1000);
    return () => clearInterval(t);
  }, [segundosEspera]);

  async function manejarSolicitarCodigo(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMensaje(null);
    setProcesando(true);
    try {
      const res = await apiSolicitarRecuperacionClave(correo.trim());
      setMensaje(res.mensaje);
      setPaso(2);
      setSegundosEspera(60);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al solicitar el código');
    } finally {
      setProcesando(false);
    }
  }

  async function manejarRestablecer(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMensaje(null);
    setProcesando(true);
    try {
      const res = await apiRestablecerClaveConOtp({
        correo: correo.trim(),
        codigoOtp: codigoOtp.trim(),
        nuevaContrasena,
        confirmarContrasena
      });
      setMensaje(res.mensaje);
      setTimeout(() => navigate(`/login?correo=${encodeURIComponent(correo.trim())}`), 1300);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al restablecer la contraseña');
    } finally {
      setProcesando(false);
    }
  }

  return (
    <div className="max-w-md mx-auto bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm space-y-5">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Recuperar Contraseña</h1>
        <p className="text-sm text-slate-600 mt-1">
          {paso === 1
            ? 'Ingresa tu correo electrónico registrado para enviarte un código temporal de 6 dígitos.'
            : 'Ingresa el código recibido y define tu nueva contraseña segura.'}
        </p>
      </div>

      {mensaje && (
        <div className="p-3.5 rounded-lg bg-emerald-50 border border-emerald-200 text-xs text-emerald-900">
          {mensaje}
        </div>
      )}
      {error && (
        <div className="p-3.5 rounded-lg bg-red-50 border border-red-200 text-xs text-red-800">{error}</div>
      )}

      {paso === 1 ? (
        <form onSubmit={manejarSolicitarCodigo} className="space-y-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Correo electrónico registrado *</label>
            <input
              type="email"
              required
              value={correo}
              onChange={(e) => setCorreo(e.target.value)}
              placeholder="usuario@correo.com"
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm"
            />
          </div>

          <div className="flex gap-3 pt-1">
            <button
              type="submit"
              disabled={procesando}
              className="flex-1 rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-4 text-sm transition disabled:opacity-60"
            >
              {procesando ? 'Enviando...' : 'Enviar código'}
            </button>
            <button
              type="button"
              onClick={() => navigate('/login')}
              className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2.5 px-4 text-sm"
            >
              Cancelar
            </button>
          </div>
        </form>
      ) : (
        <form onSubmit={manejarRestablecer} className="space-y-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Código temporal (6 dígitos) *</label>
            <input
              type="text"
              inputMode="numeric"
              maxLength={6}
              required
              value={codigoOtp}
              onChange={(e) => setCodigoOtp(e.target.value.replace(/\D/g, ''))}
              placeholder="000000"
              className="w-full text-center tracking-widest text-lg font-bold rounded-lg border border-slate-300 px-3 py-2"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Nueva contraseña *</label>
            <input
              type="password"
              required
              minLength={8}
              value={nuevaContrasena}
              onChange={(e) => setNuevaContrasena(e.target.value)}
              placeholder="Mín. 8, Mayús, minús y número"
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Confirmar nueva contraseña *</label>
            <input
              type="password"
              required
              minLength={8}
              value={confirmarContrasena}
              onChange={(e) => setConfirmarContrasena(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm"
            />
          </div>

          <div className="flex flex-col sm:flex-row gap-3 pt-1">
            <button
              type="submit"
              disabled={procesando}
              className="flex-1 rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-4 text-sm transition disabled:opacity-60"
            >
              {procesando ? 'Actualizando...' : 'Restablecer contraseña'}
            </button>
            <button
              type="button"
              onClick={() => navigate('/login')}
              className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2.5 px-4 text-sm"
            >
              Cancelar
            </button>
          </div>

          {segundosEspera > 0 && (
            <p className="text-[11px] text-center text-slate-500">
              Podrás solicitar otro código en {segundosEspera}s.
            </p>
          )}
        </form>
      )}
    </div>
  );
}
