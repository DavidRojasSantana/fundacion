import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { rutaInicialPorRol, usarSesion } from '../contexto/SesionContext';
import { ErrorPeticionApi } from '../servicios/apiCliente';

export default function PaginaLogin() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { iniciarSesionContexto } = usarSesion();

  const [correo, setCorreo] = useState(searchParams.get('correo') || '');
  const [contrasena, setContrasena] = useState('');
  const [cargando, setCargando] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const recienVerificado = searchParams.get('verificado') === '1';

  async function manejarLogin(e: FormEvent) {
    e.preventDefault();
    setError(null);

    if (!correo.trim() || !contrasena) {
      setError('Debe ingresar correo electrónico y contraseña');
      return;
    }

    setCargando(true);
    try {
      const usuario = await iniciarSesionContexto(correo.trim(), contrasena);
      navigate(rutaInicialPorRol(usuario.rol), { replace: true });
    } catch (err) {
      if (err instanceof ErrorPeticionApi) {
        if (err.codigo === 'CORREO_NO_VERIFICADO') {
          navigate(`/verificar-correo?correo=${encodeURIComponent(correo.trim())}`);
          return;
        }
        setError(err.message);
      } else {
        setError('No fue posible iniciar sesión. Verifique la conexión con el servidor.');
      }
    } finally {
      setCargando(false);
    }
  }

  return (
    <div className="max-w-md mx-auto bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm">
      <h1 className="text-2xl font-bold text-slate-900">Iniciar Sesión</h1>
      <p className="text-sm text-slate-600 mt-1">
        Acceso para Estudiantes, Docentes y Superusuario.
      </p>

      {recienVerificado && (
        <div className="mt-4 p-3.5 rounded-lg bg-emerald-50 border border-emerald-200 text-sm text-emerald-800">
          ¡Tu correo fue verificado con éxito! Ingresa tu contraseña para continuar.
        </div>
      )}

      {error && (
        <div className="mt-4 p-3.5 rounded-lg bg-red-50 border border-red-200 text-sm text-red-800">
          {error}
        </div>
      )}

      <form onSubmit={manejarLogin} className="mt-6 space-y-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Usuario (Correo electrónico)</label>
          <input
            type="email"
            required
            value={correo}
            onChange={(e) => setCorreo(e.target.value)}
            placeholder="usuario@fundacion.org"
            className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-600 focus:outline-none"
          />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Contraseña</label>
          <input
            type="password"
            required
            value={contrasena}
            onChange={(e) => setContrasena(e.target.value)}
            placeholder="••••••••"
            className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm focus:border-brand-600 focus:outline-none"
          />
        </div>

        <button
          type="submit"
          disabled={cargando}
          className="w-full rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-4 text-sm transition disabled:opacity-60"
        >
          {cargando ? 'Validando credenciales...' : 'Ingresar'}
        </button>

        <div className="flex flex-col sm:flex-row items-center justify-between gap-3 pt-2 text-xs font-medium">
          <Link to="/recuperar-clave" className="text-slate-600 hover:text-brand-700 underline">
            Olvidé mi contraseña
          </Link>
          <Link
            to="/registro"
            className="rounded-lg border border-brand-600 text-brand-700 hover:bg-sky-50 px-3.5 py-1.5 transition"
          >
            Crear cuenta (Estudiante)
          </Link>
        </div>
      </form>
    </div>
  );
}
