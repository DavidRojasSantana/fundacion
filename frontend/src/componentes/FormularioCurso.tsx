import { useEffect, useState, type ChangeEvent, type FormEvent } from 'react';
import {
  apiCrearCurso,
  apiEditarCurso,
  apiListarCategoriasOficiales,
  apiSubirPortadaCurso
} from '../servicios/apiCliente';
import type { CursoDetalle, ModalidadCurso } from '../tipos/dominio';

const CATEGORIAS_RESPALDO = [
  'Fonoaudiología',
  'Lenguaje y Habla',
  'Psicopedagogía',
  'Inclusión Educativa',
  'Salud y Bienestar'
];

interface Props {
  cursoEditar: CursoDetalle | null;
  alGuardar: (cursoGuardado: CursoDetalle, irAModulos: boolean) => void;
  alSalir: () => void;
}

export default function FormularioCurso({ cursoEditar, alGuardar, alSalir }: Props) {
  const [categoriasDisponibles, setCategoriasDisponibles] = useState<string[]>(CATEGORIAS_RESPALDO);
  const [titulo, setTitulo] = useState(cursoEditar?.titulo || '');
  const [descripcion, setDescripcion] = useState(cursoEditar?.descripcion || '');
  const [categoria, setCategoria] = useState(cursoEditar?.categoria || CATEGORIAS_RESPALDO[0]);
  const [modalidad, setModalidad] = useState<ModalidadCurso>(cursoEditar?.modalidad || 'VIDEO');
  const [portadaUrl, setPortadaUrl] = useState(cursoEditar?.portadaUrl || '');

  useEffect(() => {
    apiListarCategoriasOficiales()
      .then((cats) => {
        if (cats.length > 0) {
          setCategoriasDisponibles(cats);
          if (!cursoEditar) setCategoria(cats[0]);
        }
      })
      .catch(() => {});
  }, [cursoEditar]);

  const [cursoRecienCreado, setCursoRecienCreado] = useState<CursoDetalle | null>(cursoEditar);
  const [subiendoImagen, setSubiendoImagen] = useState(false);
  const [guardando, setGuardando] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [exito, setExito] = useState<string | null>(null);

  async function manejarArchivoPortada(e: ChangeEvent<HTMLInputElement>) {
    const archivo = e.target.files?.[0];
    if (!archivo) return;
    setError(null);

    if (archivo.size > 2 * 1024 * 1024) {
      setError('La imagen debe ser JPG, PNG o WebP y pesar máximo 2 MB');
      e.target.value = '';
      return;
    }

    setSubiendoImagen(true);
    try {
      const res = await apiSubirPortadaCurso(archivo);
      setPortadaUrl(res.portadaUrl);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al subir la portada');
    } finally {
      setSubiendoImagen(false);
    }
  }

  async function manejarSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setExito(null);
    setGuardando(true);

    try {
      const payload = {
        titulo: titulo.trim(),
        descripcion: descripcion.trim(),
        categoria,
        modalidad,
        portadaUrl: portadaUrl.trim() || null
      };
      const resultado = cursoRecienCreado
        ? await apiEditarCurso(cursoRecienCreado.id, payload)
        : await apiCrearCurso(payload);

      setCursoRecienCreado(resultado);
      setExito('Curso guardado correctamente. Ahora puedes agregar o gestionar sus módulos.');
      alGuardar(resultado, false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al guardar el curso');
    } finally {
      setGuardando(false);
    }
  }

  return (
    <div className="bg-white rounded-2xl border border-slate-300 p-6 shadow-md space-y-4">
      <div className="flex items-center justify-between border-b border-slate-200 pb-3">
        <div>
          <h2 className="text-lg font-bold text-slate-900">
            {cursoEditar ? `Editar Curso: ${cursoEditar.titulo}` : 'Crear Nuevo Curso'}
          </h2>
          <p className="text-xs text-slate-500">
            Nota: La clasificación como Gratuito o Premium y su publicación final la define el Superusuario.
          </p>
        </div>
        <button type="button" onClick={alSalir} className="text-xs font-semibold text-slate-500 hover:text-slate-800">
          Cerrar [X]
        </button>
      </div>

      {error && (
        <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-800">{error}</div>
      )}
      {exito && (
        <div className="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-xs text-emerald-800">{exito}</div>
      )}

      <form onSubmit={manejarSubmit} className="space-y-4">
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Título del curso (5–120) *</label>
            <input
              type="text"
              required
              minLength={5}
              maxLength={120}
              value={titulo}
              onChange={(e) => setTitulo(e.target.value)}
              placeholder="Ej. Estimulación Temprana del Lenguaje"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Categoría *</label>
              <select
                value={categoria}
                onChange={(e) => setCategoria(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              >
                {categoriasDisponibles.map((cat) => (
                  <option key={cat} value={cat}>
                    {cat}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Modalidad *</label>
              <select
                value={modalidad}
                onChange={(e) => setModalidad(e.target.value as ModalidadCurso)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="VIDEO">Videos YouTube</option>
                <option value="VIVO">Videollamada en Vivo</option>
                <option value="MIXTO">Mixto</option>
              </select>
            </div>
          </div>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Descripción (Máx. 2000) *</label>
          <textarea
            required
            rows={3}
            maxLength={2000}
            value={descripcion}
            onChange={(e) => setDescripcion(e.target.value)}
            placeholder="Describe los objetivos y temáticas que aprenderá el estudiante..."
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-center bg-slate-50 p-3.5 rounded-xl border border-slate-200">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              Imagen de portada (Opcional · JPG/PNG/WebP máx. 2 MB)
            </label>
            <input
              type="file"
              accept="image/jpeg,image/png,image/webp"
              onChange={manejarArchivoPortada}
              className="block w-full text-xs text-slate-600 file:mr-3 file:py-1.5 file:px-3 file:rounded-md file:border-0 file:text-xs file:font-semibold file:bg-brand-600 file:text-white hover:file:bg-brand-700"
            />
          </div>
          <div className="text-xs text-slate-600">
            {subiendoImagen ? (
              <span>Subiendo imagen al servidor...</span>
            ) : portadaUrl ? (
              <div className="flex items-center gap-3">
                <img src={portadaUrl} alt="Portada" className="h-12 w-20 object-cover rounded border border-slate-300" />
                <button
                  type="button"
                  onClick={() => setPortadaUrl('')}
                  className="text-red-600 underline font-medium"
                >
                  Quitar portada
                </button>
              </div>
            ) : (
              <span>Sin imagen seleccionada (se mostrará portada institucional).</span>
            )}
          </div>
        </div>

        {/* Botones exactos RQ07: Guardar curso, Agregar modulos y Salir */}
        <div className="flex flex-wrap gap-3 pt-2">
          <button
            type="submit"
            disabled={guardando || subiendoImagen}
            className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2 px-5 text-sm transition disabled:opacity-60"
          >
            {guardando ? 'Guardando...' : 'Guardar curso'}
          </button>

          <button
            type="button"
            disabled={!cursoRecienCreado}
            onClick={() => cursoRecienCreado && alGuardar(cursoRecienCreado, true)}
            className="rounded-lg border border-brand-600 text-brand-700 hover:bg-sky-50 font-semibold py-2 px-4 text-sm transition disabled:opacity-40"
          >
            Agregar módulos
          </button>

          <button
            type="button"
            onClick={alSalir}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2 px-4 text-sm transition"
          >
            Salir
          </button>
        </div>
      </form>
    </div>
  );
}
