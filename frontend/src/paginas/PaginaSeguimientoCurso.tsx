import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import { apiConsultarSeguimientoCurso, apiObtenerCursoGestion } from '../servicios/apiCliente';
import type { CursoDetalle, SeguimientoAlumnoDto } from '../tipos/dominio';

export default function PaginaSeguimientoCurso() {
  const { cursoId } = useParams();
  const navigate = useNavigate();
  const { usuario } = usarSesion();
  const idCurso = Number(cursoId);

  const [curso, setCurso] = useState<CursoDetalle | null>(null);
  const [alumnos, setAlumnos] = useState<SeguimientoAlumnoDto[]>([]);
  const [alumnoDetalle, setAlumnoDetalle] = useState<SeguimientoAlumnoDto | null>(null);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (Number.isNaN(idCurso)) return;
    Promise.all([apiObtenerCursoGestion(idCurso), apiConsultarSeguimientoCurso(idCurso)])
      .then(([c, seg]) => {
        setCurso(c);
        setAlumnos(seg);
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'No se pudo cargar el seguimiento'))
      .finally(() => setCargando(false));
  }, [idCurso]);

  const rutaSalir = usuario?.rol === 'SUPERADMIN' ? '/superadmin/cursos' : '/docente';

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-sky-100 text-brand-700">
            SEGUIMIENTO ACADÉMICO DE ESTUDIANTES (RQ23 / CU20)
          </span>
          <h1 className="text-2xl font-bold text-slate-900 mt-1.5">{curso?.titulo || 'Curso'}</h1>
          <p className="text-xs text-slate-500">
            Estudiantes inscritos: {alumnos.length} · Total de módulos del curso: {curso?.cantidadModulos ?? 0}
          </p>
        </div>

        <button
          type="button"
          onClick={() => navigate(rutaSalir)}
          className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm"
        >
          Salir
        </button>
      </div>

      {error && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      {cargando ? (
        <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-500">
          Cargando avance de los estudiantes...
        </div>
      ) : alumnos.length === 0 ? (
        <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-600">
          Este curso aún no tiene estudiantes inscritos
        </div>
      ) : (
        <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 border-b border-slate-200 text-xs uppercase text-slate-600">
                <tr>
                  <th className="px-4 py-3">Estudiante</th>
                  <th className="px-4 py-3">Membresía</th>
                  <th className="px-4 py-3">Módulo Actual / Avance</th>
                  <th className="px-4 py-3">Examen Final</th>
                  <th className="px-4 py-3 text-right">Acciones</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {alumnos.map((a) => (
                  <tr key={a.inscripcionId} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3">
                      <p className="font-semibold text-slate-900">{a.nombreEstudiante}</p>
                      <p className="text-xs text-slate-500">{a.correoEstudiante}</p>
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`px-2.5 py-0.5 rounded-full text-xs font-bold ${
                          a.tipoMembresia === 'PREMIUM'
                            ? 'bg-amber-100 text-amber-900'
                            : 'bg-slate-100 text-slate-700'
                        }`}
                      >
                        {a.tipoMembresia}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-semibold text-slate-800">
                        Módulo {a.moduloActual} de {a.totalModulos} ({a.porcentajeAvance}%)
                      </p>
                      <div className="w-36 h-2 rounded-full bg-slate-200 mt-1 overflow-hidden">
                        <div
                          className="h-full bg-emerald-500"
                          style={{ width: `${Math.min(100, a.porcentajeAvance)}%` }}
                        />
                      </div>
                    </td>
                    <td className="px-4 py-3 text-xs">
                      {a.estadoCurso === 'COMPLETED' ? (
                        <span className="font-bold text-emerald-700">
                          Aprobado ({a.calificacionFinal}%)
                        </span>
                      ) : a.calificacionFinal != null ? (
                        <span className="text-amber-800">
                          En curso · Mejor intento: {a.calificacionFinal}% ({a.intentosExamen} int.)
                        </span>
                      ) : (
                        <span className="text-slate-400">Pendiente</span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() => setAlumnoDetalle(a)}
                        className="rounded border border-brand-600 text-brand-700 hover:bg-sky-50 px-3 py-1 text-xs font-semibold"
                      >
                        Ver detalle
                      </button>
                      <button
                        type="button"
                        onClick={() =>
                          navigate(`/mensajes?cursoId=${idCurso}&destinatarioId=${a.estudianteId}`)
                        }
                        className="rounded border border-slate-300 hover:bg-slate-100 px-3 py-1 text-xs font-medium text-slate-700"
                      >
                        Mensaje
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Modal de desglose modulo por modulo (CU20 Paso 4) */}
      {alumnoDetalle && (
        <div className="fixed inset-0 z-30 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-lg w-full p-6 shadow-xl space-y-4">
            <div className="flex items-center justify-between border-b border-slate-200 pb-2.5">
              <div>
                <h3 className="text-base font-bold text-slate-900">{alumnoDetalle.nombreEstudiante}</h3>
                <p className="text-xs text-slate-500">{alumnoDetalle.correoEstudiante}</p>
              </div>
              <button
                type="button"
                onClick={() => setAlumnoDetalle(null)}
                className="text-xs font-semibold text-slate-500 hover:text-slate-800"
              >
                Cerrar [X]
              </button>
            </div>

            <div className="space-y-2 max-h-72 overflow-y-auto">
              {alumnoDetalle.desgloseModulos.map((pm) => (
                <div
                  key={pm.moduloId}
                  className="p-3 rounded-xl border border-slate-200 flex items-center justify-between text-xs"
                >
                  <span className="font-semibold text-slate-800">Módulo {pm.numeroOrden}</span>
                  <span>
                    {pm.aprobado
                      ? `Aprobado (${pm.puntajeObtenido ?? 100}%)`
                      : pm.desbloqueado
                        ? 'Desbloqueado (En curso)'
                        : 'Bloqueado'}
                  </span>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
