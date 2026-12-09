import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import FormularioCurso from '../componentes/FormularioCurso';
import { usarSesion } from '../contexto/SesionContext';
import { apiEliminarCurso, apiListarMisCursosDocente } from '../servicios/apiCliente';
import type { CursoDetalle } from '../tipos/dominio';

export default function PaginaPanelDocente() {
  const navigate = useNavigate();
  const { usuario, cerrarSesionContexto } = usarSesion();

  const [cursos, setCursos] = useState<CursoDetalle[]>([]);
  const [cargando, setCargando] = useState(true);
  const [mostrarForm, setMostrarForm] = useState(false);
  const [cursoEditar, setCursoEditar] = useState<CursoDetalle | null>(null);
  const [cursoPorEliminar, setCursoPorEliminar] = useState<CursoDetalle | null>(null);

  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const cargarMisCursos = useCallback(async () => {
    setCargando(true);
    try {
      const lista = await apiListarMisCursosDocente();
      setCursos(lista);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudieron cargar tus cursos');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarMisCursos();
  }, [cargarMisCursos]);

  async function confirmarEliminacion() {
    if (!cursoPorEliminar) return;
    setError(null);
    setMensaje(null);
    try {
      const res = await apiEliminarCurso(cursoPorEliminar.id);
      setMensaje(res.mensaje);
      setCursoPorEliminar(null);
      cargarMisCursos();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No fue posible eliminar el curso');
      setCursoPorEliminar(null);
    }
  }

  async function manejarSalir() {
    await cerrarSesionContexto();
    navigate('/login', { replace: true });
  }

  if (!usuario) return null;

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-sky-100 text-brand-700">
            PANEL DOCENTE · MIS CURSOS
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">{usuario.nombreCompleto}</h1>
          <p className="text-xs text-slate-500">
            {usuario.correo} {usuario.especialidad ? `· Especialidad: ${usuario.especialidad}` : ''}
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
            cargarMisCursos();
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

      {/* Listado de cursos propios del Docente (RQ08 / CU08) */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
        {cargando ? (
          <div className="col-span-full bg-white rounded-xl border border-slate-200 p-8 text-center text-sm text-slate-500">
            Cargando tus cursos...
          </div>
        ) : cursos.length === 0 ? (
          <div className="col-span-full bg-white rounded-xl border border-slate-200 p-8 text-center text-sm text-slate-600">
            Aún no has creado cursos. Haz clic en <strong>+ Crear curso</strong> para estructurar tu primera clase.
          </div>
        ) : (
          cursos.map((c) => (
            <article key={c.id} className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm flex flex-col justify-between space-y-4">
              <div className="space-y-2">
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs font-semibold">
                  <span className="px-2.5 py-0.5 rounded-full bg-slate-100 text-slate-700">{c.categoria}</span>
                  <div className="flex items-center gap-2">
                    <span
                      className={`px-2.5 py-0.5 rounded-full ${
                        c.tipoAcceso === 'PREMIUM'
                          ? 'bg-amber-100 text-amber-900'
                          : 'bg-emerald-100 text-emerald-800'
                      }`}
                    >
                      {c.tipoAcceso}
                    </span>
                    <span className="px-2.5 py-0.5 rounded-full bg-sky-50 text-brand-700 border border-sky-200">
                      {c.estadoPublicacion}
                    </span>
                  </div>
                </div>

                <h2 className="text-lg font-bold text-slate-900">{c.titulo}</h2>
                <p className="text-xs text-slate-600 line-clamp-3">{c.descripcion}</p>
                <p className="text-xs text-slate-500">
                  Modalidad: <strong>{c.modalidad}</strong> · Módulos cargados: <strong>{c.cantidadModulos}</strong>
                </p>
              </div>

              {/* Botones exactos RQ08: Editar, Gestionar modulos, Eliminar */}
              <div className="flex flex-wrap gap-2 pt-2 border-t border-slate-100">
                <button
                  type="button"
                  onClick={() => navigate(`/docente/cursos/${c.id}/modulos`)}
                  className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold px-3.5 py-1.5 text-xs transition"
                >
                  Gestionar módulos ({c.cantidadModulos})
                </button>
                <button
                  type="button"
                  onClick={() => navigate(`/docente/cursos/${c.id}/seguimiento`)}
                  className="rounded-lg border border-brand-600 text-brand-700 hover:bg-sky-50 font-semibold px-3 py-1.5 text-xs transition"
                >
                  Seguimiento alumnos
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setCursoEditar(c);
                    setMostrarForm(true);
                  }}
                  className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium px-3 py-1.5 text-xs transition"
                >
                  Editar
                </button>
                <button
                  type="button"
                  onClick={() => setCursoPorEliminar(c)}
                  className="rounded-lg border border-red-300 hover:bg-red-50 text-red-700 font-medium px-3 py-1.5 text-xs transition"
                >
                  Eliminar
                </button>
              </div>
            </article>
          ))
        )}
      </div>

      {cursoPorEliminar && (
        <div className="fixed inset-0 z-30 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl space-y-4">
            <h3 className="text-lg font-bold text-slate-900">Confirmar eliminación de curso</h3>
            <p className="text-sm text-slate-600">
              ¿Deseas eliminar el curso <strong>{cursoPorEliminar.titulo}</strong> y todos sus módulos asociados?
            </p>
            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={() => setCursoPorEliminar(null)}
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
