import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { usarSesion } from '../contexto/SesionContext';
import {
  apiGuardarConfigGlobalAdmin,
  apiGuardarConfigSeoAdmin,
  apiGuardarIntegracionesAdmin,
  apiObtenerConfigGlobalAdmin,
  apiObtenerConfigSeoPublica,
  apiObtenerIntegracionesAdmin,
  apiProbarCorreoSmtpAdmin
} from '../servicios/apiCliente';
import type { ConfiguracionIntegracionesDto } from '../tipos/dominio';

export default function PaginaSuperadminConfiguracion() {
  const navigate = useNavigate();
  const { cerrarSesionContexto } = usarSesion();

  const [montoBase, setMontoBase] = useState('25.00');
  const [categorias, setCategorias] = useState<string[]>([]);
  const [nuevaCategoria, setNuevaCategoria] = useState('');

  const [cargando, setCargando] = useState(true);
  const [guardando, setGuardando] = useState(false);
  const [guardandoSeo, setGuardandoSeo] = useState(false);
  const [mensaje, setMensaje] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  // Configuracion SEO y Google Search Console
  const [seoNombreSitio, setSeoNombreSitio] = useState('Plataforma Educativa Fundación');
  const [seoDescripcion, setSeoDescripcion] = useState('');
  const [seoPalabrasClave, setSeoPalabrasClave] = useState('');
  const [seoCiudadPais, setSeoCiudadPais] = useState('Colombia');
  const [seoUrlPublica, setSeoUrlPublica] = useState('http://localhost');
  const [seoGoogleVerif, setSeoGoogleVerif] = useState('');

  // Integraciones de Produccion (Wompi + SMTP Real)
  const [integraciones, setIntegraciones] = useState<ConfiguracionIntegracionesDto | null>(null);
  const [pagoModo, setPagoModo] = useState<'SANDBOX' | 'WOMPI'>('SANDBOX');
  const [pagoMoneda, setPagoMoneda] = useState<'USD' | 'COP'>('USD');
  const [wompiPublicKey, setWompiPublicKey] = useState('');
  const [wompiIntegritySecret, setWompiIntegritySecret] = useState('');
  const [wompiEventsSecret, setWompiEventsSecret] = useState('');
  const [instruccionesBanco, setInstruccionesBanco] = useState('');
  const [smtpHost, setSmtpHost] = useState('');
  const [smtpPort, setSmtpPort] = useState('587');
  const [smtpUser, setSmtpUser] = useState('');
  const [smtpPassword, setSmtpPassword] = useState('');
  const [smtpFrom, setSmtpFrom] = useState('no-reply@fundacion.org');
  const [smtpTls, setSmtpTls] = useState(true);
  const [correoPrueba, setCorreoPrueba] = useState('');
  const [guardandoInteg, setGuardandoInteg] = useState(false);
  const [probandoSmtp, setProbandoSmtp] = useState(false);

  useEffect(() => {
    Promise.all([
      apiObtenerConfigGlobalAdmin(),
      apiObtenerConfigSeoPublica().catch(() => null),
      apiObtenerIntegracionesAdmin().catch(() => null)
    ])
      .then(([cfg, seo, integ]) => {
        setMontoBase(String(cfg.montoFijoBase));
        setCategorias(cfg.categorias);
        if (seo) {
          setSeoNombreSitio(seo.nombreSitio);
          setSeoDescripcion(seo.descripcion);
          setSeoPalabrasClave(seo.palabrasClave);
          setSeoCiudadPais(seo.ciudadPais);
          setSeoUrlPublica(seo.urlPublica);
          setSeoGoogleVerif(seo.googleSiteVerification || '');
        }
        if (integ) {
          setIntegraciones(integ);
          setPagoModo(integ.pagoModo);
          setPagoMoneda(integ.pagoMoneda);
          setWompiPublicKey(integ.wompiPublicKey || '');
          setInstruccionesBanco(integ.instruccionesBanco || '');
          setSmtpHost(integ.smtpHost || '');
          setSmtpPort(String(integ.smtpPort || 587));
          setSmtpUser(integ.smtpUser || '');
          setSmtpFrom(integ.smtpFrom || 'no-reply@fundacion.org');
          setSmtpTls(integ.smtpTls);
        }
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'No se pudo cargar la configuración'))
      .finally(() => setCargando(false));
  }, []);

  async function manejarGuardarIntegraciones(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMensaje(null);
    setGuardandoInteg(true);
    try {
      const act = await apiGuardarIntegracionesAdmin({
        pagoModo,
        pagoMoneda,
        wompiPublicKey: wompiPublicKey.trim(),
        wompiIntegritySecret: wompiIntegritySecret.trim() || undefined,
        wompiEventsSecret: wompiEventsSecret.trim() || undefined,
        instruccionesBanco: instruccionesBanco.trim(),
        smtpHost: smtpHost.trim(),
        smtpPort: Number(smtpPort) || 587,
        smtpUser: smtpUser.trim(),
        smtpPassword: smtpPassword.trim() || undefined,
        smtpFrom: smtpFrom.trim(),
        smtpTls
      });
      setIntegraciones(act);
      setWompiIntegritySecret('');
      setWompiEventsSecret('');
      setSmtpPassword('');
      setMensaje('Integraciones de producción (Wompi y Correo SMTP) guardadas con cifrado AES-256-GCM');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudieron guardar las integraciones');
    } finally {
      setGuardandoInteg(false);
    }
  }

  async function manejarProbarSmtp() {
    if (!correoPrueba.trim()) {
      setError('Ingresa un correo electrónico para enviar la prueba SMTP');
      return;
    }
    setError(null);
    setMensaje(null);
    setProbandoSmtp(true);
    try {
      const res = await apiProbarCorreoSmtpAdmin(correoPrueba.trim());
      setMensaje(res.mensaje);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Fallo la prueba SMTP');
    } finally {
      setProbandoSmtp(false);
    }
  }

  async function manejarGuardarSeo(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMensaje(null);
    setGuardandoSeo(true);
    try {
      const actualizado = await apiGuardarConfigSeoAdmin({
        nombreSitio: seoNombreSitio.trim(),
        descripcion: seoDescripcion.trim(),
        palabrasClave: seoPalabrasClave.trim(),
        ciudadPais: seoCiudadPais.trim(),
        urlPublica: seoUrlPublica.trim(),
        googleSiteVerification: seoGoogleVerif.trim()
      });
      setSeoUrlPublica(actualizado.urlPublica);
      setMensaje('Configuración SEO y Google Search Console actualizada (sitemap.xml y metadatos actualizados)');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al guardar la configuración SEO');
    } finally {
      setGuardandoSeo(false);
    }
  }

  function agregarCategoriaLocal() {
    const limpia = nuevaCategoria.trim();
    if (!limpia) return;
    if (categorias.some((c) => c.toLowerCase() === limpia.toLowerCase())) {
      setError(`La categoría "${limpia}" ya existe en la lista`);
      return;
    }
    setError(null);
    setCategorias((prev) => [...prev, limpia]);
    setNuevaCategoria('');
  }

  async function manejarGuardar(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMensaje(null);

    const num = Number(montoBase);
    if (Number.isNaN(num) || num <= 0 || categorias.length === 0) {
      setError('El monto fijo mensual debe ser mayor a cero y las categorías no pueden estar vacías');
      return;
    }

    setGuardando(true);
    try {
      const res = await apiGuardarConfigGlobalAdmin(num, categorias);
      setMontoBase(String(res.montoFijoBase));
      setCategorias(res.categorias);
      setMensaje(res.mensaje);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error al guardar la configuración');
    } finally {
      setGuardando(false);
    }
  }

  async function manejarSalir() {
    await cerrarSesionContexto();
    navigate('/login', { replace: true });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
        <Link
          to="/superadmin/usuarios"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          1. Gestión de Usuarios
        </Link>
        <Link
          to="/superadmin/cursos"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          2. Administración de Cursos
        </Link>
        <Link
          to="/superadmin/donaciones"
          className="px-4 py-2 rounded-lg text-sm font-semibold text-slate-600 hover:bg-white border border-transparent hover:border-slate-200"
        >
          3. Validación de Donaciones
        </Link>
        <span className="px-4 py-2 rounded-lg text-sm font-semibold bg-brand-600 text-white">
          4. Configuración Global
        </span>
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

      <div className="bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm space-y-5 max-w-3xl">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-brand-100 text-brand-900">
              PARÁMETROS GLOBALES DE LA PLATAFORMA (RQ25 / CU22)
            </span>
            <h1 className="text-2xl font-bold text-slate-900 mt-1.5">
              Monto Fijo Mensual de Donación y Categorías
            </h1>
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

        {cargando ? (
          <p className="text-sm text-slate-500 py-6">Cargando configuración...</p>
        ) : (
          <form onSubmit={manejarGuardar} className="space-y-6">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">
                Monto fijo mensual base (USD · debe ser mayor a 0) *
              </label>
              <input
                type="number"
                step="0.50"
                min="0.50"
                required
                value={montoBase}
                onChange={(e) => setMontoBase(e.target.value)}
                className="w-full sm:w-64 rounded-lg border border-slate-300 px-3.5 py-2 text-sm font-bold"
              />
              <p className="text-xs text-slate-500 mt-1">
                Todas las nuevas donaciones tomarán inmediatamente este valor como base obligatoria.
              </p>
            </div>

            <div className="space-y-3 border-t border-slate-200 pt-4">
              <label className="block text-xs font-semibold text-slate-700">
                Catálogo oficial de categorías de cursos ({categorias.length})
              </label>

              <div className="flex gap-2">
                <input
                  type="text"
                  value={nuevaCategoria}
                  onChange={(e) => setNuevaCategoria(e.target.value)}
                  placeholder="Nueva categoría (ej. Terapia Ocupacional)"
                  className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
                <button
                  type="button"
                  onClick={agregarCategoriaLocal}
                  className="rounded-lg bg-slate-800 hover:bg-slate-900 text-white font-semibold px-4 py-2 text-xs"
                >
                  + Añadir
                </button>
              </div>

              <div className="flex flex-wrap gap-2 pt-1">
                {categorias.map((cat, idx) => (
                  <span
                    key={cat}
                    className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-slate-100 border border-slate-300 text-xs font-semibold text-slate-800"
                  >
                    {cat}
                    {categorias.length > 1 && (
                      <button
                        type="button"
                        onClick={() => setCategorias((prev) => prev.filter((_, i) => i !== idx))}
                        className="text-red-600 hover:text-red-800 font-bold"
                      >
                        &times;
                      </button>
                    )}
                  </span>
                ))}
              </div>
            </div>

            <div className="flex gap-3 pt-2">
              <button
                type="submit"
                disabled={guardando}
                className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-5 text-sm transition disabled:opacity-60"
              >
                {guardando ? 'Guardando...' : 'Guardar configuración'}
              </button>
              <button
                type="button"
                onClick={manejarSalir}
                className="rounded-lg border border-slate-300 hover:bg-slate-100 text-slate-700 font-medium py-2.5 px-5 text-sm transition"
              >
                Salir
              </button>
            </div>
          </form>
        )}
      </div>

      {/* Configuracion SEO y Google Search Console */}
      <form
        onSubmit={manejarGuardarSeo}
        className="bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm space-y-4 max-w-3xl"
      >
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-emerald-100 text-emerald-900">
            POSICIONAMIENTO EN BUSCADORES (SEO + SITEMAP.XML + GOOGLE SEARCH CONSOLE)
          </span>
          <h2 className="text-xl font-bold text-slate-900 mt-1.5">Identidad SEO de la Fundación</h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Estos datos alimentan automáticamente el título en Google, vista previa de WhatsApp, <code>/robots.txt</code> y <code>/sitemap.xml</code>.
          </p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Nombre oficial del sitio *</label>
            <input
              type="text"
              required
              value={seoNombreSitio}
              onChange={(e) => setSeoNombreSitio(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">URL pública (dominio o subdominio) *</label>
            <input
              type="url"
              required
              value={seoUrlPublica}
              onChange={(e) => setSeoUrlPublica(e.target.value)}
              placeholder="https://cursos.tufundacion.org"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Descripción para Google (120–160 caracteres) *</label>
          <textarea
            required
            rows={2}
            maxLength={250}
            value={seoDescripcion}
            onChange={(e) => setSeoDescripcion(e.target.value)}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Palabras clave (separadas por coma)</label>
          <input
            type="text"
            value={seoPalabrasClave}
            onChange={(e) => setSeoPalabrasClave(e.target.value)}
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Ciudad / País (SEO Local)</label>
            <input
              type="text"
              value={seoCiudadPais}
              onChange={(e) => setSeoCiudadPais(e.target.value)}
              placeholder="Bogotá, Colombia"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Código verificación Google Search Console (opcional)</label>
            <input
              type="text"
              value={seoGoogleVerif}
              onChange={(e) => setSeoGoogleVerif(e.target.value)}
              placeholder="Ej. abc123XYZ..."
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>

        <div className="pt-1 flex flex-wrap items-center gap-4">
          <button
            type="submit"
            disabled={guardandoSeo}
            className="rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white font-semibold py-2 px-5 text-sm transition disabled:opacity-60"
          >
            {guardandoSeo ? 'Guardando SEO...' : 'Guardar configuración SEO'}
          </button>
          <a href="/sitemap.xml" target="_blank" rel="noreferrer" className="text-xs font-semibold text-brand-700 underline">
            Ver /sitemap.xml
          </a>
          <a href="/robots.txt" target="_blank" rel="noreferrer" className="text-xs font-semibold text-brand-700 underline">
            Ver /robots.txt
          </a>
        </div>
      </form>

      {/* Integraciones de Produccion: Pasarela Wompi, Correo SMTP Real y Seguridad Spring Boot */}
      <form
        onSubmit={manejarGuardarIntegraciones}
        className="bg-white rounded-2xl border border-slate-200 p-6 sm:p-8 shadow-sm space-y-6 max-w-3xl"
      >
        <div>
          <span className="inline-block px-3 py-1 rounded-full text-xs font-bold bg-indigo-100 text-indigo-900">
            PRODUCCIÓN EN LA NUBE · CIFRADO AES-256-GCM · SPRING SECURITY RBAC
          </span>
          <h2 className="text-xl font-bold text-slate-900 mt-1.5">
            Pasarela de Pagos (Wompi) y Servidor de Correos (SMTP Real)
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Todos los secretos se cifran con AES-256-GCM en PostgreSQL, nunca se exponen al navegador y cada cambio queda auditado.
          </p>
        </div>

        {/* Bloque 1: Wompi y Transferencia Bancaria */}
        <div className="space-y-4 border-t border-slate-200 pt-4">
          <h3 className="text-sm font-bold text-slate-900">1. Pasarela de Pagos (Wompi Colombia / Sandbox)</h3>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Modo de pasarela</label>
              <select
                value={pagoModo}
                onChange={(e) => setPagoModo(e.target.value as 'SANDBOX' | 'WOMPI')}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold"
              >
                <option value="SANDBOX">SANDBOX (Simulador de pruebas)</option>
                <option value="WOMPI">WOMPI (Pasarela real PSE / Tarjeta / Nequi)</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Moneda de cobro</label>
              <select
                value={pagoMoneda}
                onChange={(e) => setPagoMoneda(e.target.value as 'USD' | 'COP')}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="COP">COP (Pesos Colombianos · Wompi)</option>
                <option value="USD">USD (Dólares)</option>
              </select>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Wompi Public Key</label>
              <input
                type="text"
                value={wompiPublicKey}
                onChange={(e) => setWompiPublicKey(e.target.value)}
                placeholder="pub_prod_... o pub_test_..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">
                Wompi Integrity Secret {integraciones?.tieneWompiIntegrity ? '(Guardada ✓)' : ''}
              </label>
              <input
                type="password"
                value={wompiIntegritySecret}
                onChange={(e) => setWompiIntegritySecret(e.target.value)}
                placeholder={integraciones?.wompiIntegrityEnmascarada || 'prod_integrity_...'}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">
                Wompi Events Secret {integraciones?.tieneWompiEvents ? '(Guardada ✓)' : ''}
              </label>
              <input
                type="password"
                value={wompiEventsSecret}
                onChange={(e) => setWompiEventsSecret(e.target.value)}
                placeholder={integraciones?.wompiEventsEnmascarada || 'prod_events_...'}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">
              Datos bancarios para transferencia manual (visible al donante)
            </label>
            <textarea
              rows={2}
              value={instruccionesBanco}
              onChange={(e) => setInstruccionesBanco(e.target.value)}
              placeholder="Ej. Bancolombia Ahorros #123-456789-00 · Fundación NIT 900.123.456-7 · Nequi 3001234567"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
            />
          </div>
        </div>

        {/* Bloque 2: Servidor de Correos SMTP Real */}
        <div className="space-y-4 border-t border-slate-200 pt-4">
          <h3 className="text-sm font-bold text-slate-900">2. Servidor de Correos Real (SMTP: Brevo / Gmail / Resend)</h3>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="sm:col-span-2">
              <label className="block text-xs font-semibold text-slate-700 mb-1">Servidor SMTP (Host)</label>
              <input
                type="text"
                value={smtpHost}
                onChange={(e) => setSmtpHost(e.target.value)}
                placeholder="Ej. smtp.gmail.com o smtp-relay.brevo.com"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Puerto</label>
              <input
                type="number"
                value={smtpPort}
                onChange={(e) => setSmtpPort(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Usuario SMTP</label>
              <input
                type="text"
                value={smtpUser}
                onChange={(e) => setSmtpUser(e.target.value)}
                placeholder="correo@tufundacion.org"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">
                Clave / App Password {integraciones?.tieneSmtpPassword ? '(Guardada ✓)' : ''}
              </label>
              <input
                type="password"
                value={smtpPassword}
                onChange={(e) => setSmtpPassword(e.target.value)}
                placeholder="Dejar vacío para conservar la actual"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Correo Remitente (From)</label>
              <input
                type="email"
                value={smtpFrom}
                onChange={(e) => setSmtpFrom(e.target.value)}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs"
              />
            </div>
          </div>

          <label className="inline-flex items-center gap-2 text-xs font-semibold text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={smtpTls}
              onChange={(e) => setSmtpTls(e.target.checked)}
              className="h-4 w-4"
            />
            Usar cifrado STARTTLS (recomendado en puerto 587)
          </label>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-slate-200">
          <button
            type="submit"
            disabled={guardandoInteg}
            className="rounded-lg bg-indigo-600 hover:bg-indigo-700 text-white font-semibold py-2.5 px-5 text-sm transition disabled:opacity-60"
          >
            {guardandoInteg ? 'Guardando cifrado...' : 'Guardar Wompi y SMTP'}
          </button>

          <div className="flex items-center gap-2">
            <input
              type="email"
              value={correoPrueba}
              onChange={(e) => setCorreoPrueba(e.target.value)}
              placeholder="tu-correo@ejemplo.com"
              className="rounded-lg border border-slate-300 px-3 py-2 text-xs w-48"
            />
            <button
              type="button"
              disabled={probandoSmtp}
              onClick={manejarProbarSmtp}
              className="rounded-lg border border-indigo-400 text-indigo-800 hover:bg-indigo-50 font-semibold py-2 px-3 text-xs transition disabled:opacity-50"
            >
              {probandoSmtp ? 'Enviando...' : 'Enviar correo de prueba'}
            </button>
          </div>
        </div>
      </form>
    </div>
  );
}
