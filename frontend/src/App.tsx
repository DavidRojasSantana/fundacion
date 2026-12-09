import { useEffect, useState, type ReactNode } from 'react';
import { Link, Navigate, Route, Routes } from 'react-router-dom';
import { ProveedorSesion, rutaInicialPorRol, usarSesion } from './contexto/SesionContext';
import PaginaAulaCursoEstudiante from './paginas/PaginaAulaCursoEstudiante';
import PaginaCatalogoCursos from './paginas/PaginaCatalogoCursos';
import PaginaChatIAEstudiante from './paginas/PaginaChatIAEstudiante';
import PaginaCheckoutPasarela from './paginas/PaginaCheckoutPasarela';
import PaginaConfigurarEvaluaciones from './paginas/PaginaConfigurarEvaluaciones';
import PaginaDetalleCursoPublico from './paginas/PaginaDetalleCursoPublico';
import PaginaDonacionMensual from './paginas/PaginaDonacionMensual';
import PaginaHistorialDonaciones from './paginas/PaginaHistorialDonaciones';
import PaginaLogin from './paginas/PaginaLogin';
import PaginaMembresiaEstudiante from './paginas/PaginaMembresiaEstudiante';
import PaginaMensajesCurso from './paginas/PaginaMensajesCurso';
import PaginaMiPerfil from './paginas/PaginaMiPerfil';
import PaginaModulosCurso from './paginas/PaginaModulosCurso';
import PaginaPanelDocente from './paginas/PaginaPanelDocente';
import PaginaRecuperarClave from './paginas/PaginaRecuperarClave';
import PaginaRegistro from './paginas/PaginaRegistro';
import PaginaSeguimientoCurso from './paginas/PaginaSeguimientoCurso';
import PaginaSuperadminAuditoria from './paginas/PaginaSuperadminAuditoria';
import PaginaSuperadminChatsIA from './paginas/PaginaSuperadminChatsIA';
import PaginaSuperadminConfiguracion from './paginas/PaginaSuperadminConfiguracion';
import PaginaSuperadminCursos from './paginas/PaginaSuperadminCursos';
import PaginaSuperadminDonaciones from './paginas/PaginaSuperadminDonaciones';
import PaginaSuperadminReportes from './paginas/PaginaSuperadminReportes';
import PaginaSuperadminUsuarios from './paginas/PaginaSuperadminUsuarios';
import PaginaVerificacionOtp from './paginas/PaginaVerificacionOtp';
import { apiObtenerConfigSeoPublica } from './servicios/apiCliente';
import type { RolUsuario } from './tipos/dominio';
import { aplicarSeoPagina } from './utilidades/seo';

function RutaProtegida({ rolesPermitidos, children }: { rolesPermitidos: RolUsuario[]; children: ReactNode }) {
  const { usuario, cargandoSesion } = usarSesion();

  if (cargandoSesion) {
    return <div className="text-center py-12 text-sm text-slate-500">Verificando sesión activa...</div>;
  }
  if (!usuario) {
    return <Navigate to="/login" replace />;
  }
  if (!rolesPermitidos.includes(usuario.rol)) {
    return <Navigate to={rutaInicialPorRol(usuario.rol)} replace />;
  }
  return <>{children}</>;
}

function InicioPublico() {
  const { usuario } = usarSesion();

  useEffect(() => {
    apiObtenerConfigSeoPublica()
      .then((seo) => {
        aplicarSeoPagina({
          titulo: seo.nombreSitio,
          descripcion: seo.descripcion,
          palabrasClave: seo.palabrasClave,
          urlCanonica: `${seo.urlPublica}/`,
          googleVerification: seo.googleSiteVerification,
          jsonLd: {
            '@context': 'https://schema.org',
            '@type': 'EducationalOrganization',
            name: seo.nombreSitio,
            description: seo.descripcion,
            url: seo.urlPublica,
            address: {
              '@type': 'PostalAddress',
              addressCountry: seo.ciudadPais || 'Colombia'
            }
          }
        });
      })
      .catch(() => {});
  }, []);

  return (
    <div className="space-y-8">
      <section className="bg-white rounded-2xl border border-slate-200 p-6 sm:p-10 shadow-sm">
        <div className="max-w-3xl space-y-4">
          <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-semibold bg-emerald-100 text-emerald-800">
            Plataforma Activa · Cursos Secuenciales, Donaciones, Certificados PDF y Asistentes IA (RAG + ML)
          </span>
          <h1 className="text-2xl sm:text-4xl font-bold tracking-tight text-slate-900">
            Plataforma Web Educativa para la Fundación
          </h1>
          <p className="text-slate-600 text-sm sm:text-base leading-relaxed">
            Accede a clases grabadas y sesiones en vivo con progreso módulo a módulo, consulta nuestros Asistentes de
            Orientación con Inteligencia Artificial, obtén tu certificado PDF al aprobar y apoya nuestra labor con una
            donación mensual para desbloquear todos los cursos Premium.
          </p>

          <div className="pt-2 flex flex-wrap gap-3">
            <Link
              to="/cursos"
              className="rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white font-semibold py-2.5 px-5 text-sm transition"
            >
              Explorar cursos y Asistentes IA
            </Link>
            <Link
              to={usuario ? '/asistente-ia' : '/login'}
              className="rounded-lg bg-purple-600 hover:bg-purple-700 text-white font-semibold py-2.5 px-5 text-sm transition"
            >
              Consultar Asistente IA
            </Link>
            {usuario ? (
              <Link
                to={rutaInicialPorRol(usuario.rol)}
                className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-5 text-sm transition"
              >
                Ir a mi panel ({usuario.rol})
              </Link>
            ) : (
              <>
                <Link
                  to="/login"
                  className="rounded-lg bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 px-5 text-sm transition"
                >
                  Iniciar sesión
                </Link>
                <Link
                  to="/registro"
                  className="rounded-lg border border-brand-600 text-brand-700 hover:bg-sky-50 font-semibold py-2.5 px-5 text-sm transition"
                >
                  Crear cuenta de Estudiante
                </Link>
              </>
            )}
          </div>
        </div>
      </section>

      <section className="grid grid-cols-1 sm:grid-cols-3 gap-5">
        <article className="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
          <h2 className="font-semibold text-slate-900">1. Cursos Secuenciales y Certificados PDF</h2>
          <p className="text-xs text-slate-600 mt-1.5">
            Avanza módulo a módulo con videos YouTube o sesiones Meet/Zoom, evaluaciones autocalificables y certificado oficial.
          </p>
        </article>
        <article className="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
          <h2 className="font-semibold text-slate-900">2. Membresía General o Premium</h2>
          <p className="text-xs text-slate-600 mt-1.5">
            Apoya a la fundación con tu donación mensual, descarga tu recibo PDF y accede durante 30 días a todo el contenido Premium.
          </p>
        </article>
        <article className="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
          <h2 className="font-semibold text-slate-900">3. Orientación con IA (RAG + Machine Learning)</h2>
          <p className="text-xs text-slate-600 mt-1.5">
            Asistentes especializados entrenados con documentación oficial de la fundación y clasificación supervisada de prioridad.
          </p>
        </article>
      </section>
    </div>
  );
}

function LayoutPrincipal() {
  const [menuMovil, setMenuMovil] = useState(false);
  const { usuario, cerrarSesionContexto } = usarSesion();

  return (
    <div className="min-h-screen flex flex-col bg-slate-50">
      <a
        href="#contenido-principal"
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:bg-white focus:text-brand-900 focus:px-4 focus:py-2 focus:rounded-lg focus:shadow"
      >
        Saltar al contenido principal
      </a>
      <header className="bg-brand-900 text-white shadow-sm sticky top-0 z-20">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between">
          <Link to="/" className="flex items-center gap-3">
            <span className="inline-flex h-9 w-9 items-center justify-center rounded-lg bg-brand-600 font-bold text-lg">
              F
            </span>
            <div>
              <p className="font-semibold leading-tight text-sm sm:text-base">Plataforma Educativa</p>
              <p className="text-xs text-sky-200">Fundación</p>
            </div>
          </Link>

          <nav aria-label="Navegación principal" className="hidden md:flex items-center gap-4 text-sm font-medium">
            <Link to="/" className="hover:text-sky-200 transition">Inicio</Link>
            <Link to="/cursos" className="hover:text-sky-200 transition">Cursos</Link>
            <Link
              to={usuario ? '/asistente-ia' : '/login'}
              className="px-2.5 py-1 rounded-md bg-purple-600 hover:bg-purple-500 text-white text-xs font-semibold transition"
            >
              Asistente IA
            </Link>
            {usuario ? (
              <>
                <Link to="/mensajes" className="hover:text-sky-200 transition text-xs">
                  Mensajes
                </Link>
                {usuario.rol === 'SUPERADMIN' && (
                  <Link to="/superadmin/reportes" className="hover:text-sky-200 transition text-xs">
                    Reportes
                  </Link>
                )}
                <Link to="/perfil" className="hover:text-sky-200 transition text-xs">
                  Mi Perfil
                </Link>
                <Link
                  to={rutaInicialPorRol(usuario.rol)}
                  className="px-3 py-1.5 rounded-md bg-brand-700 hover:bg-brand-600 text-xs font-semibold"
                >
                  Mi Panel ({usuario.rol})
                </Link>
                <button
                  type="button"
                  onClick={() => cerrarSesionContexto()}
                  className="px-3 py-1.5 rounded-md border border-sky-300/50 hover:bg-brand-700 text-xs"
                >
                  Salir
                </button>
              </>
            ) : (
              <>
                <Link to="/login" className="hover:text-sky-200 transition">Iniciar sesión</Link>
                <Link
                  to="/registro"
                  className="px-3.5 py-1.5 rounded-md bg-brand-600 hover:bg-brand-700 text-xs font-semibold"
                >
                  Registrarse
                </Link>
              </>
            )}
          </nav>

          <button
            type="button"
            aria-label={menuMovil ? 'Cerrar menú' : 'Abrir menú'}
            aria-expanded={menuMovil}
            aria-controls="menu-movil"
            onClick={() => setMenuMovil((v) => !v)}
            className="md:hidden p-2 rounded-md hover:bg-brand-700"
          >
            <svg className="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d={menuMovil ? 'M6 18L18 6M6 6l12 12' : 'M4 6h16M4 12h16M4 18h16'}
              />
            </svg>
          </button>
        </div>

        {menuMovil && (
          <nav
            id="menu-movil"
            aria-label="Menú móvil"
            className="md:hidden border-t border-brand-700 px-4 py-3 space-y-2 text-sm bg-brand-900"
          >
            <Link to="/" onClick={() => setMenuMovil(false)} className="block py-1">Inicio</Link>
            <Link to="/cursos" onClick={() => setMenuMovil(false)} className="block py-1">Cursos</Link>
            <Link
              to={usuario ? '/asistente-ia' : '/login'}
              onClick={() => setMenuMovil(false)}
              className="block py-1 font-semibold text-purple-200"
            >
              Asistente IA
            </Link>
            {usuario ? (
              <>
                <Link to="/mensajes" onClick={() => setMenuMovil(false)} className="block py-1">
                  Mensajes
                </Link>
                <Link to="/perfil" onClick={() => setMenuMovil(false)} className="block py-1">
                  Mi Perfil
                </Link>
                <Link
                  to={rutaInicialPorRol(usuario.rol)}
                  onClick={() => setMenuMovil(false)}
                  className="block py-1 font-semibold text-sky-200"
                >
                  Mi Panel ({usuario.rol})
                </Link>
                {usuario.rol === 'SUPERADMIN' && (
                  <Link to="/superadmin/reportes" onClick={() => setMenuMovil(false)} className="block py-1">
                    Reportes
                  </Link>
                )}
                <button
                  type="button"
                  onClick={() => {
                    setMenuMovil(false);
                    cerrarSesionContexto();
                  }}
                  className="block py-1 text-left w-full text-red-200"
                >
                  Salir
                </button>
              </>
            ) : (
              <>
                <Link to="/login" onClick={() => setMenuMovil(false)} className="block py-1">Iniciar sesión</Link>
                <Link to="/registro" onClick={() => setMenuMovil(false)} className="block py-1 font-semibold text-sky-200">
                  Registrarse
                </Link>
              </>
            )}
          </nav>
        )}
      </header>

      <main id="contenido-principal" tabIndex={-1} className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8 sm:py-10">
        <Routes>
          <Route path="/" element={<InicioPublico />} />
          <Route path="/cursos" element={<PaginaCatalogoCursos />} />
          <Route path="/cursos/:slugId" element={<PaginaDetalleCursoPublico />} />
          <Route path="/login" element={<PaginaLogin />} />
          <Route path="/recuperar-clave" element={<PaginaRecuperarClave />} />
          <Route path="/registro" element={<PaginaRegistro />} />
          <Route path="/verificar-correo" element={<PaginaVerificacionOtp />} />

          <Route
            path="/perfil"
            element={
              <RutaProtegida rolesPermitidos={['ESTUDIANTE', 'DOCENTE', 'SUPERADMIN']}>
                <PaginaMiPerfil />
              </RutaProtegida>
            }
          />
          <Route
            path="/mensajes"
            element={
              <RutaProtegida rolesPermitidos={['ESTUDIANTE', 'DOCENTE', 'SUPERADMIN']}>
                <PaginaMensajesCurso />
              </RutaProtegida>
            }
          />
          <Route
            path="/asistente-ia"
            element={
              <RutaProtegida rolesPermitidos={['ESTUDIANTE', 'DOCENTE', 'SUPERADMIN']}>
                <PaginaChatIAEstudiante />
              </RutaProtegida>
            }
          />
          <Route
            path="/estudiante/asistente-ia"
            element={
              <RutaProtegida rolesPermitidos={['ESTUDIANTE', 'DOCENTE', 'SUPERADMIN']}>
                <PaginaChatIAEstudiante />
              </RutaProtegida>
            }
          />
          <Route
            path="/estudiante/bienvenida"
            element={
              <RutaProtegida rolesPermitidos={['ESTUDIANTE']}>
                <PaginaMembresiaEstudiante />
              </RutaProtegida>
            }
          />
          <Route
            path="/estudiante/donar"
            element={
              <RutaProtegida rolesPermitidos={['ESTUDIANTE']}>
                <PaginaDonacionMensual />
              </RutaProtegida>
            }
          />
          <Route
            path="/estudiante/pasarela-checkout"
            element={
              <RutaProtegida rolesPermitidos={['ESTUDIANTE']}>
                <PaginaCheckoutPasarela />
              </RutaProtegida>
            }
          />
          <Route
            path="/estudiante/donaciones/historial"
            element={
              <RutaProtegida rolesPermitidos={['ESTUDIANTE']}>
                <PaginaHistorialDonaciones />
              </RutaProtegida>
            }
          />
          <Route
            path="/estudiante/cursos/:cursoId"
            element={
              <RutaProtegida rolesPermitidos={['ESTUDIANTE']}>
                <PaginaAulaCursoEstudiante />
              </RutaProtegida>
            }
          />
          <Route
            path="/docente"
            element={
              <RutaProtegida rolesPermitidos={['DOCENTE', 'SUPERADMIN']}>
                <PaginaPanelDocente />
              </RutaProtegida>
            }
          />
          <Route
            path="/docente/cursos/:cursoId/modulos"
            element={
              <RutaProtegida rolesPermitidos={['DOCENTE', 'SUPERADMIN']}>
                <PaginaModulosCurso />
              </RutaProtegida>
            }
          />
          <Route
            path="/docente/cursos/:cursoId/evaluaciones"
            element={
              <RutaProtegida rolesPermitidos={['DOCENTE', 'SUPERADMIN']}>
                <PaginaConfigurarEvaluaciones />
              </RutaProtegida>
            }
          />
          <Route
            path="/docente/cursos/:cursoId/seguimiento"
            element={
              <RutaProtegida rolesPermitidos={['DOCENTE', 'SUPERADMIN']}>
                <PaginaSeguimientoCurso />
              </RutaProtegida>
            }
          />
          <Route
            path="/superadmin/usuarios"
            element={
              <RutaProtegida rolesPermitidos={['SUPERADMIN']}>
                <PaginaSuperadminUsuarios />
              </RutaProtegida>
            }
          />
          <Route
            path="/superadmin/cursos"
            element={
              <RutaProtegida rolesPermitidos={['SUPERADMIN']}>
                <PaginaSuperadminCursos />
              </RutaProtegida>
            }
          />
          <Route
            path="/superadmin/donaciones"
            element={
              <RutaProtegida rolesPermitidos={['SUPERADMIN']}>
                <PaginaSuperadminDonaciones />
              </RutaProtegida>
            }
          />
          <Route
            path="/superadmin/configuracion"
            element={
              <RutaProtegida rolesPermitidos={['SUPERADMIN']}>
                <PaginaSuperadminConfiguracion />
              </RutaProtegida>
            }
          />
          <Route
            path="/superadmin/auditoria"
            element={
              <RutaProtegida rolesPermitidos={['SUPERADMIN']}>
                <PaginaSuperadminAuditoria />
              </RutaProtegida>
            }
          />
          <Route
            path="/superadmin/chats-ia"
            element={
              <RutaProtegida rolesPermitidos={['SUPERADMIN']}>
                <PaginaSuperadminChatsIA />
              </RutaProtegida>
            }
          />
          <Route
            path="/superadmin/reportes"
            element={
              <RutaProtegida rolesPermitidos={['SUPERADMIN']}>
                <PaginaSuperadminReportes />
              </RutaProtegida>
            }
          />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>

      <footer className="border-t border-slate-200 bg-white py-5 text-center text-xs text-slate-500">
        Plataforma Educativa Fundación · Versión 1.0 (Cursos, Evaluaciones, Donaciones, Certificados PDF, Reportes y Asistentes IA RAG + ML)
      </footer>
    </div>
  );
}

export default function App() {
  return (
    <ProveedorSesion>
      <LayoutPrincipal />
    </ProveedorSesion>
  );
}
