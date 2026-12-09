import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import FormularioUsuarioAdmin from '../componentes/FormularioUsuarioAdmin';
import { usarSesion } from '../contexto/SesionContext';
import {
  apiAlternarEstadoUsuarioAdmin,
  apiEliminarUsuarioAdmin,
  apiListarUsuariosAdmin
} from '../servicios/apiCliente';
import type { PaginaRespuesta, UsuarioSesion } from '../tipos/dominio';

export default function PaginaSuperadminUsuarios() {
  const navigate = useNavigate();
  const { usuario: adminActual, cerrarSesionContexto } = usarSesion();

  const [busqueda, setBusqueda] = useState('');
  const [rolFiltro, setRolFiltro] = useState('TODOS');
  const [estadoFiltro, setEstadoFiltro] = useState('TODOS');
  const [pagina, setPagina] = useState(0);

  const [datosPagina, setDatosPagina] = useState<PaginaRespuesta<UsuarioSesion> | null>(null);
  const [cargando, setCargando] = useState(true);
  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [mostrarFormulario, setMostrarFormulario] = useState(false);
  const [usuarioEnEdicion, setUsuarioEnEdicion] = useState<UsuarioSesion | null>(null);
  const [usuarioPorEliminar, setUsuarioPorEliminar] = useState<UsuarioSesion | null>(null);

  const cargarUsuarios = useCallback(async () => {
    setCargando(true);
    setError(null);
    try {
      const res = await apiListarUsuariosAdmin({
        busqueda: busqueda.trim() || undefined,
        rol: rolFiltro,
        estado: estadoFiltro,
        pagina,
        tamano: 10
      });
      setDatosPagina(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No fue posible consultar los usuarios');
    } finally {
      setCargando(false);
    }
  }, [busqueda, rolFiltro, estadoFiltro, pagina]);

  useEffect(() => {
    cargarUsuarios();
  }, [cargarUsuarios]);

  function manejarBuscar(e: FormEvent) {
    e.preventDefault();
    setPagina(0);
    cargarUsuarios();
  }

  async function manejarAlternarEstado(u: UsuarioSesion) {
    setError(null);
    setMensaje(null);
    try {
      const act = await apiAlternarEstadoUsuarioAdmin(u.id);
      setMensaje(`Estado de ${act.correo} cambiado a ${act.estado}`);
      cargarUsuarios();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo cambiar el estado');
    }
  }

  async function confirmarEliminacion() {
    if (!usuarioPorEliminar) return;
    setError(null);
    setMensaje(null);
    try {
      const res = await apiEliminarUsuarioAdmin(usuarioPorEliminar.id);
      setMensaje(res.mensaje);
      setUsuarioPorEliminar(null);
      cargarUsuarios();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al eliminar usuario');
      setUsuarioPorEliminar(null);
    }
  }

  async function manejarSalir() {
    await cerrarSesionContexto();
    navigate('/login', { replace: true });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
        <span className="px-4 py-2 rounded-lg text-sm font-semibold bg-brand-600 text-white">
          1. Gestión de Usuarios
        </span>
        <button
          type="button"
          onClick={() => navigate('/superadmin/cursos')}
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          2. Administración de Cursos
        </button>
        <button
          type="button"
          onClick={() => navigate('/superadmin/donaciones')}
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          3. Validación de Donaciones
        </button>
        <button
          type="button"
          onClick={() => navigate('/superadmin/configuracion')}
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          4. Configuración Global
        </button>
        <button
          type="button"
          onClick={() => navigate('/superadmin/auditoria')}
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          5. Auditoría
        </button>
        <button
          type="button"
          onClick={() => navigate('/superadmin/chats-ia')}
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          6. Chats IA &amp; RAG
        </button>
        <button
          type="button"
          onClick={() => navigate('/superadmin/reportes')}
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          7. Reportes
        </button>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-brand-100 text-brand-900">
            PANEL SUPERUSUARIO · CONTROL TOTAL
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">Gestión de Estudiantes y Docentes</h1>
          <p className="text-xs text-slate-500">Sesión activa: {adminActual?.correo}</p>
        </div>

        <div className="flex flex-wrap gap-3">
          <button
            type="button"
            onClick={() => {
              setUsuarioEnEdicion(null);
              setMostrarFormulario(true);
            }}
            className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-4 text-sm transition"
          >
            + Crear usuario
          </button>
          <button
            type="button"
            onClick={manejarSalir}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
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

      {mostrarFormulario && (
        <FormularioUsuarioAdmin
          usuarioEditar={usuarioEnEdicion}
          alGuardarExitoso={() => {
            setMostrarFormulario(false);
            setUsuarioEnEdicion(null);
            setMensaje(usuarioEnEdicion ? 'Usuario actualizado correctamente' : 'Usuario creado correctamente');
            cargarUsuarios();
          }}
          alCerrar={() => {
            setMostrarFormulario(false);
            setUsuarioEnEdicion(null);
          }}
        />
      )}

      {/* Barra de busqueda y filtros por rol/estado (RQ06) */}
      <form
        onSubmit={manejarBuscar}
        className="bg-white rounded-xl border border-slate-200 p-4 shadow-sm grid grid-cols-1 sm:grid-cols-4 gap-3 items-end"
      >
        <div className="sm:col-span-2">
          <label className="block text-xs font-semibold text-slate-700 mb-1">Buscar por correo o nombre</label>
          <input
            type="text"
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Ej. ana@correo.com o Gómez..."
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Filtrar por Rol</label>
          <select
            value={rolFiltro}
            onChange={(e) => {
              setRolFiltro(e.target.value);
              setPagina(0);
            }}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          >
            <option value="TODOS">Todos los roles</option>
            <option value="ESTUDIANTE">Estudiantes</option>
            <option value="DOCENTE">Docentes</option>
            <option value="SUPERADMIN">Superusuario</option>
          </select>
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Filtrar por Estado</label>
          <select
            value={estadoFiltro}
            onChange={(e) => {
              setEstadoFiltro(e.target.value);
              setPagina(0);
            }}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          >
            <option value="TODOS">Todos los estados</option>
            <option value="ACTIVO">Activo</option>
            <option value="INACTIVO">Inactivo</option>
            <option value="SUSPENDIDO">Suspendido</option>
            <option value="PENDIENTE">Pendiente OTP</option>
          </select>
        </div>
      </form>

      {/* Tabla de usuarios */}
      <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 border-b border-slate-200 text-xs uppercase text-slate-600">
              <tr>
                <th className="px-4 py-3">Usuario / Correo</th>
                <th className="px-4 py-3">Rol</th>
                <th className="px-4 py-3">Detalle (Membresía / Especialidad)</th>
                <th className="px-4 py-3">Estado</th>
                <th className="px-4 py-3 text-right">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {cargando ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    Cargando listado de usuarios...
                  </td>
                </tr>
              ) : !datosPagina || datosPagina.content.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    No se encontraron usuarios con los criterios seleccionados.
                  </td>
                </tr>
              ) : (
                datosPagina.content.map((u) => {
                  const esMismoAdmin = adminActual?.id === u.id;
                  return (
                    <tr key={u.id} className="hover:bg-slate-50/70">
                      <td className="px-4 py-3">
                        <p className="font-semibold text-slate-900">{u.nombreCompleto}</p>
                        <p className="text-xs text-slate-500">{u.correo}</p>
                      </td>
                      <td className="px-4 py-3">
                        <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-slate-100 text-slate-800">
                          {u.rol}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {u.rol === 'ESTUDIANTE' && (
                          <span
                            className={`font-semibold ${
                              u.esPremium ? 'text-amber-700' : 'text-slate-600'
                            }`}
                          >
                            {u.esPremium ? 'Premium activo' : 'General'}
                          </span>
                        )}
                        {u.rol === 'DOCENTE' && <span>{u.especialidad || 'Sin especialidad'}</span>}
                        {u.rol === 'SUPERADMIN' && <span>Control total</span>}
                      </td>
                      <td className="px-4 py-3">
                        <span
                          className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${
                            u.estado === 'ACTIVO'
                              ? 'bg-emerald-100 text-emerald-800'
                              : u.estado === 'PENDIENTE'
                                ? 'bg-amber-100 text-amber-800'
                                : 'bg-red-100 text-red-800'
                          }`}
                        >
                          {u.estado}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() => {
                            setUsuarioEnEdicion(u);
                            setMostrarFormulario(true);
                          }}
                          className="rounded border border-slate-300 hover:bg-slate-100 px-2.5 py-1 text-xs font-medium text-slate-700"
                        >
                          Editar
                        </button>
                        <button
                          type="button"
                          disabled={esMismoAdmin}
                          onClick={() => manejarAlternarEstado(u)}
                          className="rounded border border-sky-300 hover:bg-sky-50 px-2.5 py-1 text-xs font-medium text-brand-700 disabled:opacity-40"
                        >
                          {u.estado === 'ACTIVO' ? 'Desactivar' : 'Activar'}
                        </button>
                        <button
                          type="button"
                          disabled={esMismoAdmin}
                          onClick={() => setUsuarioPorEliminar(u)}
                          className="rounded border border-red-300 hover:bg-red-50 px-2.5 py-1 text-xs font-medium text-red-700 disabled:opacity-40"
                        >
                          Eliminar
                        </button>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        {datosPagina && datosPagina.totalPages > 1 && (
          <div className="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600">
            <span>
              Página {datosPagina.number + 1} de {datosPagina.totalPages} ({datosPagina.totalElements} usuarios)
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
                disabled={pagina + 1 >= datosPagina.totalPages}
                onClick={() => setPagina((p) => p + 1)}
                className="px-3 py-1 rounded border border-slate-300 disabled:opacity-40"
              >
                Siguiente
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Ventana modal de confirmacion para eliminar (RQ06 / CU06) */}
      {usuarioPorEliminar && (
        <div className="fixed inset-0 z-30 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl space-y-4">
            <h3 className="text-lg font-bold text-slate-900">Confirmar eliminación de usuario</h3>
            <p className="text-sm text-slate-600">
              ¿Está seguro de eliminar permanentemente la cuenta de{' '}
              <strong>{usuarioPorEliminar.nombreCompleto}</strong> ({usuarioPorEliminar.correo})? Esta acción quedará
              registrada en auditoría.
            </p>
            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={() => setUsuarioPorEliminar(null)}
                className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={confirmarEliminacion}
                className="rounded-lg bg-red-600 hover:bg-red-700 text-white px-4 py-2 text-sm font-semibold"
              >
                Sí, eliminar
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
