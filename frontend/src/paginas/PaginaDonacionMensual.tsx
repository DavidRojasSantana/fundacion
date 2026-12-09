import { useEffect, useState, type ChangeEvent, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import {
  apiIniciarDonacionOnline,
  apiObtenerParametrosDonacion,
  apiRegistrarDonacionManual,
  apiSubirComprobanteDonacion
} from '../servicios/apiCliente';
import type { MetodoPagoDonacion } from '../tipos/dominio';

export default function PaginaDonacionMensual() {
  const navigate = useNavigate();
  const { usuario } = usarSesion();

  const [montoFijoBase, setMontoFijoBase] = useState<number>(25);
  const [moneda, setMoneda] = useState<string>('USD');
  const [vigenciaDias, setVigenciaDias] = useState<number>(30);

  const [montoAdicionalTexto, setMontoAdicionalTexto] = useState<string>('0');
  const [metodoPago, setMetodoPago] = useState<MetodoPagoDonacion>('PASARELA_ONLINE');
  const [nombreDonante, setNombreDonante] = useState(usuario?.nombreCompleto || '');
  const [tipoDocumento, setTipoDocumento] = useState('CC');
  const [numeroDocumento, setNumeroDocumento] = useState('');
  const [correoRecibo, setCorreoRecibo] = useState(usuario?.correo || '');

  // Campos exclusivos de transferencia manual (RQ14)
  const [referenciaBanco, setReferenciaBanco] = useState('');
  const [fechaPagoManual, setFechaPagoManual] = useState(() => new Date().toISOString().slice(0, 10));
  const [comprobanteUrl, setComprobanteUrl] = useState('');
  const [nombreArchivoSubido, setNombreArchivoSubido] = useState('');

  const [subiendoArchivo, setSubiendoArchivo] = useState(false);
  const [procesando, setProcesando] = useState(false);
  const [exitoManual, setExitoManual] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiObtenerParametrosDonacion()
      .then((p) => {
        setMontoFijoBase(p.montoFijoBase);
        setMoneda(p.moneda);
        setVigenciaDias(p.vigenciaDias);
      })
      .catch(() => {
        // Conserva valor base por defecto si falla la consulta inicial
      });
  }, []);

  const montoAdicionalNum = Number(montoAdicionalTexto || '0');
  const montoTotal = Math.max(0, montoFijoBase + (Number.isNaN(montoAdicionalNum) ? 0 : montoAdicionalNum));

  async function manejarArchivoComprobante(e: ChangeEvent<HTMLInputElement>) {
    const archivo = e.target.files?.[0];
    if (!archivo) return;
    setError(null);

    if (archivo.size > 5 * 1024 * 1024) {
      setError('El comprobante debe ser PDF, JPG o PNG con peso máximo de 5 MB');
      e.target.value = '';
      return;
    }

    setSubiendoArchivo(true);
    try {
      const res = await apiSubirComprobanteDonacion(archivo);
      setComprobanteUrl(res.comprobanteUrl);
      setNombreArchivoSubido(archivo.name);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al subir el comprobante');
      e.target.value = '';
    } finally {
      setSubiendoArchivo(false);
    }
  }

  async function manejarEnviarDonacion(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setExitoManual(null);

    if (Number.isNaN(montoAdicionalNum) || montoAdicionalNum < 0) {
      setError('Verifique los datos obligatorios; el monto adicional debe ser mayor o igual a cero');
      return;
    }

    setProcesando(true);
    try {
      if (metodoPago === 'PASARELA_ONLINE') {
        const res = await apiIniciarDonacionOnline({
          montoAdicional: montoAdicionalNum,
          nombreDonante: nombreDonante.trim(),
          tipoDocumento,
          numeroDocumento: numeroDocumento.trim(),
          correoRecibo: correoRecibo.trim()
        });
        if (res.urlCheckout.startsWith('http://') || res.urlCheckout.startsWith('https://')) {
          window.location.href = res.urlCheckout;
        } else {
          navigate(res.urlCheckout);
        }
      } else {
        if (!comprobanteUrl) {
          setError('Debe adjuntar el comprobante de pago (PDF, JPG o PNG máx. 5 MB)');
          setProcesando(false);
          return;
        }
        const don = await apiRegistrarDonacionManual({
          montoAdicional: montoAdicionalNum,
          nombreDonante: nombreDonante.trim(),
          tipoDocumento,
          numeroDocumento: numeroDocumento.trim(),
          correoRecibo: correoRecibo.trim(),
          referenciaBanco: referenciaBanco.trim(),
          fechaPagoManual,
          comprobanteUrl
        });
        setExitoManual(
          `Comprobante registrado con éxito (Ref: ${don.referenciaTransaccion}). Quedó en estado Pendiente de verificación por el Superusuario.`
        );
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No fue posible procesar la donación');
    } finally {
      setProcesando(false);
    }
  }

  return (
    <div className="max-w-2xl mx-auto bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm space-y-5">
      <div>
        <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-amber-100 text-amber-900">
          DONACIÓN MENSUAL · ACTIVACIÓN PREMIUM ({vigenciaDias} DÍAS)
        </span>
        <h1 className="text-2xl font-bold text-slate-900 mt-2">Apoya a la Fundación y Accede a Todos los Cursos</h1>
        <p className="text-sm text-slate-600 mt-1">
          Tu donación mensual cubre el monto fijo base establecido por la fundación y puedes sumar un aporte voluntario
          adicional si así lo deseas.
        </p>
      </div>

      {exitoManual && (
        <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-300 text-sm text-emerald-900 space-y-2">
          <p className="font-semibold">{exitoManual}</p>
          <button
            type="button"
            onClick={() => navigate('/estudiante/bienvenida')}
            className="rounded-lg bg-emerald-600 text-white font-semibold px-4 py-1.5 text-xs"
          >
            Volver a mi panel
          </button>
        </div>
      )}

      {error && (
        <div className="p-3.5 rounded-xl bg-red-50 border border-red-200 text-sm text-red-800">{error}</div>
      )}

      <form onSubmit={manejarEnviarDonacion} className="space-y-4">
        {/* Calculo en tiempo real: monto fijo base (solo lectura) + monto adicional voluntario */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 bg-amber-50/70 p-4 rounded-xl border border-amber-200">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              Monto fijo mensual base (Fijo)
            </label>
            <input
              type="text"
              readOnly
              value={`$${montoFijoBase.toFixed(2)} ${moneda}`}
              className="w-full rounded-lg border border-slate-300 bg-slate-100 px-3 py-2 text-sm font-bold text-slate-700 cursor-not-allowed"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              Monto adicional voluntario (&ge; 0)
            </label>
            <input
              type="number"
              min={0}
              step="0.50"
              value={montoAdicionalTexto}
              onChange={(e) => setMontoAdicionalTexto(e.target.value)}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-amber-900 mb-1">Total a pagar / donar</label>
            <div className="w-full rounded-lg border border-amber-400 bg-white px-3 py-2 text-base font-extrabold text-amber-900">
              ${montoTotal.toFixed(2)} {moneda}
            </div>
          </div>
        </div>

        {/* Metodo de pago */}
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Método de pago *</label>
          <select
            value={metodoPago}
            onChange={(e) => setMetodoPago(e.target.value as MetodoPagoDonacion)}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          >
            <option value="PASARELA_ONLINE">Pasarela en línea (Tarjeta / PSE · Activación automática)</option>
            <option value="TRANSFERENCIA_MANUAL">Transferencia bancaria (Adjuntar comprobante)</option>
          </select>
        </div>

        {/* Datos del donante para recibo oficial */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Nombre completo del donante *</label>
            <input
              type="text"
              required
              value={nombreDonante}
              onChange={(e) => setNombreDonante(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Correo para recibo *</label>
            <input
              type="email"
              required
              value={correoRecibo}
              onChange={(e) => setCorreoRecibo(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Tipo de documento *</label>
            <select
              value={tipoDocumento}
              onChange={(e) => setTipoDocumento(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              <option value="CC">Cédula de Ciudadanía (CC)</option>
              <option value="CE">Cédula de Extranjería (CE)</option>
              <option value="NIT">NIT</option>
              <option value="PASAPORTE">Pasaporte</option>
              <option value="TI">Tarjeta de Identidad (TI)</option>
            </select>
          </div>
          <div className="sm:col-span-2">
            <label className="block text-xs font-semibold text-slate-700 mb-1">Número de documento *</label>
            <input
              type="text"
              required
              value={numeroDocumento}
              onChange={(e) => setNumeroDocumento(e.target.value)}
              placeholder="Ej. 1020304050"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>

        {metodoPago === 'TRANSFERENCIA_MANUAL' && (
          <div className="space-y-3 bg-slate-50 p-4 rounded-xl border border-slate-200">
            <p className="text-xs font-bold text-slate-800">Datos del Comprobante de Transferencia Bancaria</p>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Número de referencia *</label>
                <input
                  type="text"
                  required
                  value={referenciaBanco}
                  onChange={(e) => setReferenciaBanco(e.target.value)}
                  placeholder="Ej. 009482716"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Fecha del pago *</label>
                <input
                  type="date"
                  required
                  value={fechaPagoManual}
                  onChange={(e) => setFechaPagoManual(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">
                Comprobante adjunto (PDF, JPG o PNG · Máx. 5 MB) *
              </label>
              <input
                type="file"
                accept="application/pdf,image/jpeg,image/png"
                onChange={manejarArchivoComprobante}
                className="block w-full text-xs text-slate-600 file:mr-3 file:py-1.5 file:px-3 file:rounded-md file:border-0 file:text-xs file:font-semibold file:bg-brand-600 file:text-white"
              />
              {subiendoArchivo && <p className="text-xs text-slate-500 mt-1">Subiendo archivo...</p>}
              {nombreArchivoSubido && (
                <p className="text-xs text-emerald-700 font-semibold mt-1">
                  Archivo listo: {nombreArchivoSubido}
                </p>
              )}
            </div>
          </div>
        )}

        {/* Botones exactos RQ14 / CU14: Pagar / Donar y Cancelar */}
        <div className="flex flex-col sm:flex-row gap-3 pt-2">
          <button
            type="submit"
            disabled={procesando || subiendoArchivo}
            className="flex-1 rounded-lg bg-amber-500 hover:bg-amber-600 text-white font-bold py-2.5 px-5 text-sm transition disabled:opacity-60"
          >
            {procesando ? 'Procesando donación...' : `Pagar / Donar ($${montoTotal.toFixed(2)} ${moneda})`}
          </button>
          <button
            type="button"
            onClick={() => navigate('/estudiante/bienvenida')}
            className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2.5 px-5 text-sm transition"
          >
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}
