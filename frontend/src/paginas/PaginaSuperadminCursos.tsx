import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import FormularioCurso from '../componentes/FormularioCurso';
import { usarSesion } from '../contexto/SesionContext';
import {
  apiClasificarCursoSuperadmin,
  apiEliminarCurso,
  apiListarCursosSuperadmin
} from '../servicios/apiCliente';
import type { CursoDetalle, EstadoPublicacionCurso, TipoAccesoCurso } from '../tipos/dominio';

export default function PaginaSuperadminCursos() {
  const navigate = useNavigate();
  const { cerrarSesionContexto } = usarSesion();

  const [cursos, setCursos] = useState<CursoDetalle[]>([]);
  const [cargando, setCargando] = useState(true);
  const [mostrarForm, setMostrarForm] = useState(false);
  const [cursoEditar, setCursoEditar] = useState<CursoDetalle | null>(null);
  const [cursoEliminar, setCursoEliminar] = useState<CursoDetalle | null>(null);

  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const cargarCursos = useCallback(async () => {
    setCargando(true);
    setError(null);
    try {
      const lista = await apiListarCursosSuperadmin();
      setCursos(lista);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudieron consultar los cursos');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarCursos();
  }, [cargarCursos]);

  async function manejarCambioClasificacion(
    cursoId: number,
    nuevoAcceso: TipoAccesoCurso,
    nuevoEstado: EstadoPublicacionCurso
  ) {
    setError(null);
    setMensaje(null);
    try {
      const act = await apiClasificarCursoSuperadmin(cursoId, nuevoAcceso, nuevoEstado);
      setMensaje(
        `Curso "${act.titulo}" actualizado a ${act.tipoAcceso} · ${act.estadoPublicacion}`
      );
      cargarCursos();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No fue posible actualizar la clasificación');
    }
  }

  async function confirmarEliminacion() {
    if (!cursoEliminar) return;
    setError(null);
    setMensaje(null);
    try {
      const res = await apiEliminarCurso(cursoEliminar.id);
      setMensaje(res.mensaje);
      setCursoEliminar(null);
      cargarCursos();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al eliminar el curso');
      setCursoEliminar(null);
    }
  }

  async function manejarSalir() {
    await cerrarSesionContexto();
    navigate('/login', { replace: true });
  }

  return (
    <div className="space-y-6">
      {/* Navegacion interna del Superusuario */}
      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
        <Link
          to="/superadmin/usuarios"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          1. Gestión de Usuarios
        </Link>
        <Link
          to="/superadmin/cursos"
          className="px-4 py-2 rounded-lg text-sm font-semibold bg-brand-600 text-white"
        >
          2. Administración de Cursos
        </Link>
        <Link
          to="/superadmin/donaciones"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          3. Validación de Donaciones
        </Link>
        <Link
          to="/superadmin/configuracion"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          4. Configuración Global
        </Link>
        <Link
          to="/superadmin/auditoria"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          5. Auditoría
        </Link>
        <Link
          to="/superadmin/chats-ia"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          6. Chats IA &amp; RAG
        </Link>
        <Link
          to="/superadmin/reportes"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          7. Reportes
        </Link>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-brand-100 text-brand-900">
            EXCLUSIVO SUPERUSUARIO · MONETIZACIÓN Y PUBLICACIÓN
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">
            Administración Oficial de Cursos (Gratuito vs. Premium)
          </h1>
          <p className="text-xs text-slate-500">
            Define qué cursos son gratuitos o exclusivos para donantes mensuales y controla su publicación.
          </p>
        </div>

        <div className="flex flex-wrap gap-3">
          <button
            type="button"
            onClick={() => {
              setCursoEditar(null);
              setMostrarForm(true);
            }}
            className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-4 text-sm transition"
          >
            + Crear curso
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

      {mostrarForm && (
        <FormularioCurso
          cursoEditar={cursoEditar}
          alGuardar={(guardado, irAModulos) => {
            cargarCursos();
            if (irAModulos) {
              navigate(`/docente/cursos/${guardado.id}/modulos`);
            }
          }}
          alSalir={() => {
            setMostrarForm(false);
            setCursoEditar(null);
          }}
        />
      )}

      <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 border-b border-slate-200 text-xs uppercase text-slate-600">
              <tr>
                <th className="px-4 py-3">Curso / Docente</th>
                <th className="px-4 py-3">Módulos</th>
                <th className="px-4 py-3">Acceso (Gratuito / Premium)</th>
                <th className="px-4 py-3">Estado Publicación</th>
                <th className="px-4 py-3 text-right">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {cargando ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    Cargando todos los cursos de la plataforma...
                  </td>
                </tr>
              ) : cursos.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-8 text-center text-slate-500">
                    Aún no existen cursos registrados en la plataforma.
                  </td>
                </tr>
              ) : (
                cursos.map((c) => (
                  <tr key={c.id} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3">
                      <p className="font-semibold text-slate-900">{c.titulo}</p>
                      <p className="text-xs text-slate-500">
                        Docente: {c.nombreDocente} · {c.categoria} ({c.modalidad})
                      </p>
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold text-slate-700">{c.cantidadModulos}</td>
                    <td className="px-4 py-3">
                      <select
                        value={c.tipoAcceso}
                        onChange={(e) =>
                          manejarCambioClasificacion(
                            c.id,
                            e.target.value as TipoAccesoCurso,
                            c.estadoPublicacion
                          )
                        }
                        className={`rounded-lg border px-2.5 py-1.5 text-xs font-bold ${
                          c.tipoAcceso === 'PREMIUM'
                            ? 'bg-amber-50 border-amber-300 text-amber-900'
                            : 'bg-emerald-50 border-emerald-300 text-emerald-900'
                        }`}
                      >
                        <option value="GRATUITO">GRATUITO</option>
                        <option value="PREMIUM">DE PAGO / PREMIUM</option>
                      </select>
                    </td>
                    <td className="px-4 py-3">
                      <select
                        value={c.estadoPublicacion}
                        onChange={(e) =>
                          manejarCambioClasificacion(
                            c.id,
                            c.tipoAcceso,
                            e.target.value as EstadoPublicacionCurso
                          )
                        }
                        className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-semibold bg-white"
                      >
                        <option value="BORRADOR">BORRADOR</option>
                        <option value="PUBLICADO">PUBLICADO</option>
                        <option value="ARCHIVADO">ARCHIVADO</option>
                      </select>
                    </td>
                    <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() => navigate(`/docente/cursos/${c.id}/seguimiento`)}
                        className="rounded border border-emerald-300 hover:bg-emerald-50 px-2.5 py-1 text-xs font-medium text-emerald-800"
                      >
                        Alumnos
                      </button>
                      <button
                        type="button"
                        onClick={() => navigate(`/docente/cursos/${c.id}/modulos`)}
                        className="rounded border border-sky-300 hover:bg-sky-50 px-2.5 py-1 text-xs font-medium text-brand-700"
                      >
                        Módulos
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setCursoEditar(c);
                          setMostrarForm(true);
                        }}
                        className="rounded border border-slate-300 hover:bg-slate-100 px-2.5 py-1 text-xs font-medium text-slate-700"
                      >
                        Editar
                      </button>
                      <button
                        type="button"
                        onClick={() => setCursoEliminar(c)}
                        className="rounded border border-red-300 hover:bg-red-50 px-2.5 py-1 text-xs font-medium text-red-700"
                      >
                        Eliminar
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {cursoEliminar && (
        <div className="fixed inset-0 z-30 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl space-y-4">
            <h3 className="text-lg font-bold text-slate-900">Confirmar eliminación administrativa</h3>
            <p className="text-sm text-slate-600">
              ¿Está seguro de eliminar el curso <strong>{cursoEliminar.titulo}</strong> de forma permanente?
            </p>
            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={() => setCursoEliminar(null)}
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
