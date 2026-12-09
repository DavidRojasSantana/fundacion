import { useState, type FormEvent } from 'react';
import { apiCrearUsuarioAdmin, apiEditarUsuarioAdmin } from '../servicios/apiCliente';
import type { EstadoUsuario, TipoMembresia, UsuarioSesion } from '../tipos/dominio';

interface Props {
  usuarioEditar: UsuarioSesion | null;
  alGuardarExitoso: () => void;
  alCerrar: () => void;
}

function convertirFechaInput(iso: string | null): string {
  if (!iso) return '';
  return iso.slice(0, 16);
}

export default function FormularioUsuarioAdmin({ usuarioEditar, alGuardarExitoso, alCerrar }: Props) {
  const modoEdicion = usuarioEditar !== null;

  const [rol, setRol] = useState<'DOCENTE' | 'ESTUDIANTE'>(
    usuarioEditar?.rol === 'DOCENTE' ? 'DOCENTE' : 'ESTUDIANTE'
  );
  const [correo, setCorreo] = useState(usuarioEditar?.correo || '');
  const [nombres, setNombres] = useState(usuarioEditar?.nombres || '');
  const [apellidos, setApellidos] = useState(usuarioEditar?.apellidos || '');
  const [telefono, setTelefono] = useState(usuarioEditar?.telefono || '');
  const [contrasena, setContrasena] = useState('');
  const [estado, setEstado] = useState<EstadoUsuario>(usuarioEditar?.estado || 'ACTIVO');

  const [especialidad, setEspecialidad] = useState(usuarioEditar?.especialidad || '');
  const [biografia, setBiografia] = useState(usuarioEditar?.biografia || '');

  const [tipoMembresia, setTipoMembresia] = useState<TipoMembresia>(usuarioEditar?.tipoMembresia || 'GENERAL');
  const [fechaFinPremium, setFechaFinPremium] = useState(convertirFechaInput(usuarioEditar?.fechaFinPremium || null));

  const [guardando, setGuardando] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const rolEfectivo = modoEdicion ? usuarioEditar.rol : rol;

  function limpiarFormulario() {
    if (modoEdicion) return;
    setCorreo('');
    setNombres('');
    setApellidos('');
    setTelefono('');
    setContrasena('');
    setEstado('ACTIVO');
    setEspecialidad('');
    setBiografia('');
    setTipoMembresia('GENERAL');
    setFechaFinPremium('');
    setError(null);
  }

  async function manejarGuardar(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setGuardando(true);

    try {
      const isoFechaFin =
        rolEfectivo === 'ESTUDIANTE' && tipoMembresia === 'PREMIUM' && fechaFinPremium
          ? `${fechaFinPremium}:00`
          : null;

      if (modoEdicion) {
        await apiEditarUsuarioAdmin(usuarioEditar.id, {
          correo: correo.trim(),
          nombres: nombres.trim(),
          apellidos: apellidos.trim(),
          telefono: telefono.trim() || undefined,
          estado,
          nuevaContrasena: contrasena.trim() || undefined,
          especialidad: rolEfectivo === 'DOCENTE' ? especialidad.trim() : undefined,
          biografia: rolEfectivo === 'DOCENTE' ? biografia.trim() : undefined,
          tipoMembresia: rolEfectivo === 'ESTUDIANTE' ? tipoMembresia : undefined,
          fechaFinPremium: isoFechaFin
        });
      } else {
        await apiCrearUsuarioAdmin({
          rol,
          correo: correo.trim(),
          contrasenaTemporal: contrasena,
          nombres: nombres.trim(),
          apellidos: apellidos.trim(),
          telefono: telefono.trim() || undefined,
          estado,
          especialidad: rol === 'DOCENTE' ? especialidad.trim() : undefined,
          biografia: rol === 'DOCENTE' ? biografia.trim() : undefined,
          tipoMembresia: rol === 'ESTUDIANTE' ? tipoMembresia : undefined,
          fechaFinPremium: isoFechaFin
        });
      }
      alGuardarExitoso();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al guardar el usuario');
    } finally {
      setGuardando(false);
    }
  }

  return (
    <div className="bg-white rounded-2xl border border-slate-300 p-6 shadow-md space-y-4">
      <div className="flex items-center justify-between border-b border-slate-200 pb-3">
        <h2 className="text-lg font-bold text-slate-900">
          {modoEdicion ? `Editar Usuario #${usuarioEditar.id} (${usuarioEditar.rol})` : 'Crear Nuevo Usuario'}
        </h2>
        <button
          type="button"
          onClick={alCerrar}
          className="text-xs font-semibold text-slate-500 hover:text-slate-800"
        >
          Cerrar [X]
        </button>
      </div>

      {error && (
        <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-800">{error}</div>
      )}

      <form onSubmit={manejarGuardar} className="space-y-4">
        {!modoEdicion && (
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Rol del usuario *</label>
            <select
              value={rol}
              onChange={(e) => setRol(e.target.value as 'DOCENTE' | 'ESTUDIANTE')}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              <option value="ESTUDIANTE">Estudiante</option>
              <option value="DOCENTE">Docente</option>
            </select>
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Correo electrónico *</label>
            <input
              type="email"
              required
              value={correo}
              onChange={(e) => setCorreo(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              {modoEdicion ? 'Nueva contraseña (Opcional)' : 'Contraseña temporal *'}
            </label>
            <input
              type="password"
              required={!modoEdicion}
              value={contrasena}
              onChange={(e) => setContrasena(e.target.value)}
              placeholder={modoEdicion ? 'Dejar vacío para no cambiar' : 'Mín. 8, Mayús, minús y número'}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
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
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Teléfono (Opcional)</label>
            <input
              type="tel"
              value={telefono}
              onChange={(e) => setTelefono(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>

        {rolEfectivo === 'DOCENTE' && (
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 bg-sky-50/60 p-4 rounded-xl border border-sky-200">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Especialidad / Área *</label>
              <input
                type="text"
                required
                value={especialidad}
                onChange={(e) => setEspecialidad(e.target.value)}
                placeholder="Ej. Fonoaudiología, Psicopedagogía"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Biografía corta (Máx. 500)</label>
              <input
                type="text"
                maxLength={500}
                value={biografia}
                onChange={(e) => setBiografia(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              />
            </div>
          </div>
        )}

        {rolEfectivo === 'ESTUDIANTE' && (
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 bg-amber-50/60 p-4 rounded-xl border border-amber-200">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Tipo de Membresía *</label>
              <select
                value={tipoMembresia}
                onChange={(e) => setTipoMembresia(e.target.value as TipoMembresia)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              >
                <option value="GENERAL">General (Cursos gratuitos)</option>
                <option value="PREMIUM">Premium (Cursos gratuitos y de pago)</option>
              </select>
            </div>
            {tipoMembresia === 'PREMIUM' && (
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">
                  Vencimiento Premium (Vacío = +30 días)
                </label>
                <input
                  type="datetime-local"
                  value={fechaFinPremium}
                  onChange={(e) => setFechaFinPremium(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
                />
              </div>
            )}
          </div>
        )}

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Estado de la cuenta *</label>
          <select
            value={estado}
            onChange={(e) => setEstado(e.target.value as EstadoUsuario)}
            className="w-full sm:w-64 rounded-lg border border-slate-300 px-3 py-2 text-sm"
          >
            <option value="ACTIVO">Activo</option>
            <option value="INACTIVO">Inactivo</option>
            {rolEfectivo === 'ESTUDIANTE' && <option value="SUSPENDIDO">Suspendido</option>}
          </select>
        </div>

        {/* Botones exactos RQ05 / RQ06: Guardar, Limpiar y Salir */}
        <div className="flex flex-wrap gap-3 pt-2">
          <button
            type="submit"
            disabled={guardando}
            className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-5 text-sm transition disabled:opacity-60"
          >
            {guardando ? 'Guardando...' : 'Guardar'}
          </button>
          {!modoEdicion && (
            <button
              type="button"
              onClick={limpiarFormulario}
              className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
            >
              Limpiar
            </button>
          )}
          <button
            type="button"
            onClick={alCerrar}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
          >
            Salir
          </button>
        </div>
      </form>
    </div>
  );
}
