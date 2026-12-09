import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { apiRegistrarEstudiante, ErrorPeticionApi } from '../servicios/apiCliente';

export default function PaginaRegistro() {
  const navigate = useNavigate();
  const [correo, setCorreo] = useState('');
  const [contrasena, setContrasena] = useState('');
  const [confirmarContrasena, setConfirmarContrasena] = useState('');
  const [nombres, setNombres] = useState('');
  const [apellidos, setApellidos] = useState('');
  const [telefono, setTelefono] = useState('');
  const [aceptaTerminos, setAceptaTerminos] = useState(false);

  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [correoDuplicado, setCorreoDuplicado] = useState(false);

  async function manejarEnvio(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setCorreoDuplicado(false);

    if (!correo.trim() || !contrasena || !confirmarContrasena || !nombres.trim() || !apellidos.trim() || !aceptaTerminos) {
      setError('Por favor complete todos los campos obligatorios y acepte los términos y condiciones');
      return;
    }

    setEnviando(true);
    try {
      const res = await apiRegistrarEstudiante({
        correo: correo.trim(),
        contrasena,
        confirmarContrasena,
        nombres: nombres.trim(),
        apellidos: apellidos.trim(),
        telefono: telefono.trim() || undefined,
        aceptaTerminos
      });
      navigate(`/verificar-correo?correo=${encodeURIComponent(res.correo)}`);
    } catch (err) {
      if (err instanceof ErrorPeticionApi) {
        setError(err.message);
        if (err.codigo === 'CORREO_DUPLICADO') {
          setCorreoDuplicado(true);
        }
      } else {
        setError('No fue posible procesar el registro en este momento.');
      }
    } finally {
      setEnviando(false);
    }
  }

  return (
    <div className="max-w-lg mx-auto bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm">
      <h1 className="text-2xl font-bold text-slate-900">Registro de Estudiante</h1>
      <p className="text-sm text-slate-600 mt-1">
        Tu correo electrónico será tu usuario único. Te enviaremos un código de 6 dígitos para verificarlo.
      </p>

      {error && (
        <div className="mt-4 p-3.5 rounded-lg bg-red-50 border border-red-200 text-sm text-red-800 space-y-1">
          <p>{error}</p>
          {correoDuplicado && (
            <p className="text-xs font-medium">
              <Link to="/login" className="underline text-brand-700">Ir a iniciar sesión</Link>
            </p>
          )}
        </div>
      )}

      <form onSubmit={manejarEnvio} className="mt-6 space-y-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Correo electrónico (Usuario) *</label>
          <input
            type="email"
            required
            value={correo}
            onChange={(e) => setCorreo(e.target.value)}
            placeholder="estudiante@correo.com"
            className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-brand-600 focus:outline-none"
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Nombres *</label>
            <input
              type="text"
              required
              minLength={2}
              maxLength={80}
              value={nombres}
              onChange={(e) => setNombres(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-brand-600 focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Apellidos *</label>
            <input
              type="text"
              required
              minLength={2}
              maxLength={80}
              value={apellidos}
              onChange={(e) => setApellidos(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-brand-600 focus:outline-none"
            />
          </div>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Teléfono (Opcional)</label>
          <input
            type="tel"
            value={telefono}
            onChange={(e) => setTelefono(e.target.value)}
            placeholder="+57 300 000 0000"
            className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-brand-600 focus:outline-none"
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Contraseña *</label>
            <input
              type="password"
              required
              minLength={8}
              value={contrasena}
              onChange={(e) => setContrasena(e.target.value)}
              placeholder="Mín. 8, Mayús, minús y número"
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-brand-600 focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Confirmar contraseña *</label>
            <input
              type="password"
              required
              minLength={8}
              value={confirmarContrasena}
              onChange={(e) => setConfirmarContrasena(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2 text-sm focus:border-brand-600 focus:outline-none"
            />
          </div>
        </div>

        <label className="flex items-start gap-2.5 text-xs text-slate-700 pt-1 cursor-pointer">
          <input
            type="checkbox"
            checked={aceptaTerminos}
            onChange={(e) => setAceptaTerminos(e.target.checked)}
            className="mt-0.5 rounded border-slate-300 text-brand-600"
          />
          <span>Acepto los términos de uso y la política de tratamiento de datos personales de la fundación. *</span>
        </label>

        <div className="pt-2 flex flex-col sm:flex-row gap-3">
          <button
            type="submit"
            disabled={enviando}
            className="flex-1 rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-4 text-sm transition disabled:opacity-60"
          >
            {enviando ? 'Registrando...' : 'Registrarse'}
          </button>
          <Link
            to="/login"
            className="flex-1 text-center rounded-lg border border-slate-300 hover:bg-slate-50 text-slate-700 font-medium py-2.5 px-4 text-sm transition"
          >
            Volver al inicio de sesión
          </Link>
        </div>
      </form>
    </div>
  );
}
