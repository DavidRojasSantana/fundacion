import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { rutaInicialPorRol, usarSesion } from '../contexto/SesionContext';
import { apiActualizarMiPerfil } from '../servicios/apiCliente';

export default function PaginaMiPerfil() {
  const navigate = useNavigate();
  const { usuario, refrescarPerfilSesion } = usarSesion();

  const [nombres, setNombres] = useState(usuario?.nombres || '');
  const [apellidos, setApellidos] = useState(usuario?.apellidos || '');
  const [telefono, setTelefono] = useState(usuario?.telefono || '');

  const [contrasenaActual, setContrasenaActual] = useState('');
  const [nuevaContrasena, setNuevaContrasena] = useState('');
  const [confirmarNuevaContrasena, setConfirmarNuevaContrasena] = useState('');

  const [guardando, setGuardando] = useState(false);
  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  if (!usuario) return null;

  async function manejarGuardar(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMensaje(null);
    setGuardando(true);
    try {
      await apiActualizarMiPerfil({
        nombres: nombres.trim(),
        apellidos: apellidos.trim(),
        telefono: telefono.trim() || undefined,
        contrasenaActual: nuevaContrasena ? contrasenaActual : undefined,
        nuevaContrasena: nuevaContrasena || undefined,
        confirmarNuevaContrasena: nuevaContrasena ? confirmarNuevaContrasena : undefined
      });
      await refrescarPerfilSesion();
      setContrasenaActual('');
      setNuevaContrasena('');
      setConfirmarNuevaContrasena('');
      setMensaje('Perfil actualizado correctamente');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al actualizar el perfil');
    } finally {
      setGuardando(false);
    }
  }

  return (
    <div className="max-w-xl mx-auto bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm space-y-5">
      <div>
        <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-slate-100 text-slate-700">
          MI PERFIL ({usuario.rol})
        </span>
        <h1 className="text-2xl font-bold text-slate-900 mt-1.5">Datos Personales y Seguridad</h1>
        <p className="text-xs text-slate-500 mt-0.5">
          Usuario registrado: <strong>{usuario.correo}</strong>
        </p>
      </div>

      {mensaje && (
        <div className="p-3.5 rounded-lg bg-emerald-50 border border-emerald-200 text-sm text-emerald-800">
          {mensaje}
        </div>
      )}
      {error && (
        <div className="p-3.5 rounded-lg bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      <form onSubmit={manejarGuardar} className="space-y-4">
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Nombres *</label>
            <input
              type="text"
              required
              value={nombres}
              onChange={(e) => setNombres(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Apellidos *</label>
            <input
              type="text"
              required
              value={apellidos}
              onChange={(e) => setApellidos(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Teléfono (Opcional)</label>
          <input
            type="tel"
            value={telefono}
            onChange={(e) => setTelefono(e.target.value)}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <div className="border-t border-slate-200 pt-4 space-y-3">
          <p className="text-xs font-bold text-slate-800">Cambiar Contraseña (Opcional)</p>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Contraseña actual</label>
            <input
              type="password"
              value={contrasenaActual}
              onChange={(e) => setContrasenaActual(e.target.value)}
              placeholder="Requerida solo si vas a definir una nueva contraseña"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Nueva contraseña</label>
              <input
                type="password"
                value={nuevaContrasena}
                onChange={(e) => setNuevaContrasena(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Confirmar nueva contraseña</label>
              <input
                type="password"
                value={confirmarNuevaContrasena}
                onChange={(e) => setConfirmarNuevaContrasena(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>
        </div>

        <div className="flex gap-3 pt-2">
          <button
            type="submit"
            disabled={guardando}
            className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-5 text-sm transition disabled:opacity-60"
          >
            {guardando ? 'Guardando...' : 'Guardar cambios'}
          </button>
          <button
            type="button"
            onClick={() => navigate(rutaInicialPorRol(usuario.rol))}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2.5 px-5 text-sm transition"
          >
            Salir
          </button>
        </div>
      </form>
    </div>
  );
}
