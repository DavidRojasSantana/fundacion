import type {
  ChatIADto,
  ContactoMensajeriaDto,
  CrearUsuarioPayload,
  CursoDetalle,
  DocumentoIADto,
  DonacionDetalleDto,
  EditarUsuarioPayload,
  ErrorApi,
  EstadoMotorIADto,
  EstadoPublicacionCurso,
  EstadoSaludSistema,
  EvaluacionEstudianteDto,
  EvaluacionGestionDto,
  GuardarCursoPayload,
  GuardarModuloPayload,
  InscripcionDetalle,
  LogAuditoriaDto,
  MensajeChatIADto,
  MensajeCursoDto,
  ModuloDetalle,
  PaginaRespuesta,
  ParametrosDonacionDto,
  PreguntaDocenteDto,
  RespuestaConversacionIADto,
  RespuestaLogin,
  RespuestaOrientacionIADto,
  ResultadoCalificacionDto,
  SeguimientoAlumnoDto,
  TipoAccesoCurso,
  UsuarioSesion
} from '../tipos/dominio';

const CLAVE_TOKEN = 'fundacion_jwt_token';

export class ErrorPeticionApi extends Error {
  readonly codigo: string;
  readonly estadoHttp: number;
  readonly detalles?: Record<string, string>;

  constructor(mensaje: string, codigo = 'ERROR_RED', estadoHttp = 0, detalles?: Record<string, string>) {
    super(mensaje);
    this.codigo = codigo;
    this.estadoHttp = estadoHttp;
    this.detalles = detalles;
  }
}

export function guardarToken(token: string): void {
  localStorage.setItem(CLAVE_TOKEN, token);
}

export function obtenerToken(): string | null {
  return localStorage.getItem(CLAVE_TOKEN);
}

export function limpiarSesion(): void {
  localStorage.removeItem(CLAVE_TOKEN);
}

export async function peticionApi<T>(ruta: string, opciones: RequestInit = {}): Promise<T> {
  const token = obtenerToken();
  const cabeceras = new Headers(opciones.headers || {});
  if (!cabeceras.has('Content-Type') && !(opciones.body instanceof FormData)) {
    cabeceras.set('Content-Type', 'application/json');
  }
  if (token) {
    cabeceras.set('Authorization', `Bearer ${token}`);
  }

  const respuesta = await fetch(ruta, {
    ...opciones,
    headers: cabeceras
  });

  if (!respuesta.ok) {
    let errJson: ErrorApi | null = null;
    try {
      errJson = (await respuesta.json()) as ErrorApi;
    } catch {
      // Cuerpo vacio o HTML
    }
    throw new ErrorPeticionApi(
      errJson?.mensaje || `Error HTTP ${respuesta.status}`,
      errJson?.codigo || 'ERROR_HTTP',
      respuesta.status,
      errJson?.detalles
    );
  }

  if (respuesta.status === 204) {
    return null as T;
  }

  return (await respuesta.json()) as T;
}

export function consultarSaludBackend(): Promise<EstadoSaludSistema> {
  return peticionApi<EstadoSaludSistema>('/api/v1/sistema/salud');
}

// --- Sprint 1: Autenticacion y OTP ---
export function apiRegistrarEstudiante(datos: {
  correo: string;
  contrasena: string;
  confirmarContrasena: string;
  nombres: string;
  apellidos: string;
  telefono?: string;
  aceptaTerminos: boolean;
}) {
  return peticionApi<{ mensaje: string; correo: string; estado: string }>('/api/v1/auth/registro', {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

export function apiVerificarOtp(correo: string, codigoOtp: string) {
  return peticionApi<{ mensaje: string }>('/api/v1/auth/verificar-correo', {
    method: 'POST',
    body: JSON.stringify({ correo, codigoOtp })
  });
}

export function apiReenviarOtp(correo: string) {
  return peticionApi<{ mensaje: string }>('/api/v1/auth/reenviar-codigo', {
    method: 'POST',
    body: JSON.stringify({ correo })
  });
}

export function apiIniciarSesion(correo: string, contrasena: string) {
  return peticionApi<RespuestaLogin>('/api/v1/auth/login', {
    method: 'POST',
    body: JSON.stringify({ correo, contrasena })
  });
}

export function apiObtenerPerfilActual() {
  return peticionApi<UsuarioSesion>('/api/v1/auth/perfil-actual');
}

export function apiCerrarSesion() {
  return peticionApi<{ mensaje: string }>('/api/v1/auth/salir', { method: 'POST' });
}

// --- Sprint 1: Administracion Superusuario (CRUD Usuarios) ---
export function apiListarUsuariosAdmin(params: {
  busqueda?: string;
  rol?: string;
  estado?: string;
  pagina?: number;
  tamano?: number;
}) {
  const qs = new URLSearchParams();
  if (params.busqueda) qs.set('busqueda', params.busqueda);
  if (params.rol && params.rol !== 'TODOS') qs.set('rol', params.rol);
  if (params.estado && params.estado !== 'TODOS') qs.set('estado', params.estado);
  qs.set('pagina', String(params.pagina ?? 0));
  qs.set('tamano', String(params.tamano ?? 10));
  return peticionApi<PaginaRespuesta<UsuarioSesion>>(`/api/v1/superadmin/usuarios?${qs.toString()}`);
}

export function apiCrearUsuarioAdmin(datos: CrearUsuarioPayload) {
  return peticionApi<UsuarioSesion>('/api/v1/superadmin/usuarios', {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

export function apiEditarUsuarioAdmin(id: number, datos: EditarUsuarioPayload) {
  return peticionApi<UsuarioSesion>(`/api/v1/superadmin/usuarios/${id}`, {
    method: 'PUT',
    body: JSON.stringify(datos)
  });
}

export function apiAlternarEstadoUsuarioAdmin(id: number) {
  return peticionApi<UsuarioSesion>(`/api/v1/superadmin/usuarios/${id}/estado`, {
    method: 'PATCH'
  });
}

export function apiEliminarUsuarioAdmin(id: number) {
  return peticionApi<{ mensaje: string }>(`/api/v1/superadmin/usuarios/${id}`, {
    method: 'DELETE'
  });
}

// --- Sprint 2: Cursos y Modulos (Docente y Superusuario) ---
export function apiListarMisCursosDocente() {
  return peticionApi<CursoDetalle[]>('/api/v1/docente/cursos');
}

export function apiObtenerCursoGestion(cursoId: number) {
  return peticionApi<CursoDetalle>(`/api/v1/docente/cursos/${cursoId}`);
}

export function apiSubirPortadaCurso(archivo: File) {
  const form = new FormData();
  form.append('archivo', archivo);
  return peticionApi<{ portadaUrl: string }>('/api/v1/docente/cursos/portada', {
    method: 'POST',
    body: form
  });
}

export function apiCrearCurso(datos: GuardarCursoPayload) {
  return peticionApi<CursoDetalle>('/api/v1/docente/cursos', {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

export function apiEditarCurso(cursoId: number, datos: GuardarCursoPayload) {
  return peticionApi<CursoDetalle>(`/api/v1/docente/cursos/${cursoId}`, {
    method: 'PUT',
    body: JSON.stringify(datos)
  });
}

export function apiEliminarCurso(cursoId: number) {
  return peticionApi<{ mensaje: string }>(`/api/v1/docente/cursos/${cursoId}`, {
    method: 'DELETE'
  });
}

export function apiAgregarModulo(cursoId: number, datos: GuardarModuloPayload) {
  return peticionApi<CursoDetalle>(`/api/v1/docente/cursos/${cursoId}/modulos`, {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

export function apiEditarModulo(cursoId: number, moduloId: number, datos: GuardarModuloPayload) {
  return peticionApi<CursoDetalle>(`/api/v1/docente/cursos/${cursoId}/modulos/${moduloId}`, {
    method: 'PUT',
    body: JSON.stringify(datos)
  });
}

export function apiEliminarModulo(cursoId: number, moduloId: number) {
  return peticionApi<CursoDetalle>(`/api/v1/docente/cursos/${cursoId}/modulos/${moduloId}`, {
    method: 'DELETE'
  });
}

// --- Sprint 2: Superusuario Administracion de Cursos ---
export function apiListarCursosSuperadmin() {
  return peticionApi<CursoDetalle[]>('/api/v1/superadmin/cursos');
}

export function apiClasificarCursoSuperadmin(
  cursoId: number,
  tipoAcceso: TipoAccesoCurso,
  estadoPublicacion: EstadoPublicacionCurso
) {
  return peticionApi<CursoDetalle>(`/api/v1/superadmin/cursos/${cursoId}/clasificacion`, {
    method: 'PATCH',
    body: JSON.stringify({ tipoAcceso, estadoPublicacion })
  });
}

// --- Sprint 2: Catalogo e Inscripcion de Estudiantes ---
export function apiListarCatalogoPublico() {
  return peticionApi<CursoDetalle[]>('/api/v1/cursos/catalogo');
}

export function apiListarMisInscripciones() {
  return peticionApi<InscripcionDetalle[]>('/api/v1/estudiante/inscripciones');
}

export function apiInscribirseACurso(cursoId: number) {
  return peticionApi<InscripcionDetalle>(`/api/v1/estudiante/cursos/${cursoId}/inscribirse`, {
    method: 'POST'
  });
}

export function apiObtenerAulaCurso(cursoId: number) {
  return peticionApi<{ curso: CursoDetalle; inscripcion: InscripcionDetalle; tieneExamenFinal: boolean }>(
    `/api/v1/estudiante/cursos/${cursoId}/aula`
  );
}

export function apiObtenerModuloDesbloqueado(cursoId: number, orden: number) {
  return peticionApi<ModuloDetalle>(`/api/v1/estudiante/cursos/${cursoId}/modulos/${orden}`);
}

// --- Sprint 3: Evaluaciones Autocalificables (Docente y Estudiante) ---
export function apiObtenerEvaluacionModuloDocente(cursoId: number, moduloId: number) {
  return peticionApi<EvaluacionGestionDto | null>(
    `/api/v1/docente/cursos/${cursoId}/modulos/${moduloId}/evaluacion`
  );
}

export function apiGuardarEvaluacionModuloDocente(
  cursoId: number,
  moduloId: number,
  datos: { puntajeMinimo: number; preguntas: PreguntaDocenteDto[] }
) {
  return peticionApi<EvaluacionGestionDto>(
    `/api/v1/docente/cursos/${cursoId}/modulos/${moduloId}/evaluacion`,
    {
      method: 'PUT',
      body: JSON.stringify(datos)
    }
  );
}

export function apiObtenerExamenFinalDocente(cursoId: number) {
  return peticionApi<EvaluacionGestionDto | null>(`/api/v1/docente/cursos/${cursoId}/examen-final`);
}

export function apiGuardarExamenFinalDocente(
  cursoId: number,
  datos: {
    titulo: string;
    instrucciones?: string | null;
    puntajeMinimo: number;
    intentosPermitidos?: number | null;
    preguntas: PreguntaDocenteDto[];
  }
) {
  return peticionApi<EvaluacionGestionDto>(`/api/v1/docente/cursos/${cursoId}/examen-final`, {
    method: 'PUT',
    body: JSON.stringify(datos)
  });
}

export function apiObtenerEvaluacionModuloEstudiante(cursoId: number, orden: number) {
  return peticionApi<EvaluacionEstudianteDto>(
    `/api/v1/estudiante/cursos/${cursoId}/modulos/${orden}/evaluacion`
  );
}

export function apiEnviarEvaluacionModulo(
  cursoId: number,
  orden: number,
  respuestas: Record<number, number[]>
) {
  return peticionApi<ResultadoCalificacionDto>(
    `/api/v1/estudiante/cursos/${cursoId}/modulos/${orden}/evaluar`,
    {
      method: 'POST',
      body: JSON.stringify(respuestas)
    }
  );
}

export function apiObtenerExamenFinalEstudiante(cursoId: number) {
  return peticionApi<EvaluacionEstudianteDto>(`/api/v1/estudiante/cursos/${cursoId}/examen-final`);
}

export function apiEnviarExamenFinal(cursoId: number, respuestas: Record<number, number[]>) {
  return peticionApi<ResultadoCalificacionDto>(
    `/api/v1/estudiante/cursos/${cursoId}/examen-final/evaluar`,
    {
      method: 'POST',
      body: JSON.stringify(respuestas)
    }
  );
}

// --- Sprint 4: Donaciones Mensuales y Validacion ---
export function apiObtenerParametrosDonacion() {
  return peticionApi<ParametrosDonacionDto>('/api/v1/donaciones/parametros');
}

export function apiIniciarDonacionOnline(datos: {
  montoAdicional: number;
  nombreDonante: string;
  tipoDocumento: string;
  numeroDocumento: string;
  correoRecibo: string;
}) {
  return peticionApi<{ donacion: DonacionDetalleDto; urlCheckout: string }>(
    '/api/v1/donaciones/online',
    {
      method: 'POST',
      body: JSON.stringify(datos)
    }
  );
}

export function apiSubirComprobanteDonacion(archivo: File) {
  const form = new FormData();
  form.append('archivo', archivo);
  return peticionApi<{ comprobanteUrl: string }>('/api/v1/donaciones/comprobante', {
    method: 'POST',
    body: form
  });
}

export function apiRegistrarDonacionManual(datos: {
  montoAdicional: number;
  nombreDonante: string;
  tipoDocumento: string;
  numeroDocumento: string;
  correoRecibo: string;
  referenciaBanco: string;
  fechaPagoManual: string;
  comprobanteUrl: string;
}) {
  return peticionApi<DonacionDetalleDto>('/api/v1/donaciones/manual', {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

export function apiObtenerDonacionPorRef(referencia: string) {
  return peticionApi<DonacionDetalleDto>(`/api/v1/donaciones/referencia/${encodeURIComponent(referencia)}`);
}

export function apiConfirmarCheckoutSandbox(referencia: string, aprobar: boolean) {
  return peticionApi<DonacionDetalleDto>(
    `/api/v1/donaciones/referencia/${encodeURIComponent(referencia)}/confirmar-sandbox`,
    {
      method: 'POST',
      body: JSON.stringify({ aprobar })
    }
  );
}

export function apiListarDonacionesAdmin(estado?: string) {
  const qs = estado && estado !== 'TODOS' ? `?estado=${encodeURIComponent(estado)}` : '';
  return peticionApi<DonacionDetalleDto[]>(`/api/v1/superadmin/donaciones${qs}`);
}

export function apiAprobarDonacionAdmin(donacionId: number) {
  return peticionApi<DonacionDetalleDto>(`/api/v1/superadmin/donaciones/${donacionId}/aprobar`, {
    method: 'POST'
  });
}

export function apiRechazarDonacionAdmin(donacionId: number) {
  return peticionApi<DonacionDetalleDto>(`/api/v1/superadmin/donaciones/${donacionId}/rechazar`, {
    method: 'POST'
  });
}

export async function apiAbrirComprobanteProtegido(rutaComprobante: string) {
  const token = obtenerToken();
  const res = await fetch(rutaComprobante, {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  });
  if (!res.ok) {
    throw new Error('No fue posible abrir el archivo del comprobante');
  }
  const blob = await res.blob();
  const urlTemporal = URL.createObjectURL(blob);
  window.open(urlTemporal, '_blank', 'noopener,noreferrer');
}

// --- Sprint 5: Historial PDF, Recuperacion OTP, Perfil y Configuracion Global ---
export function apiSolicitarRecuperacionClave(correo: string) {
  return peticionApi<{ mensaje: string }>('/api/v1/auth/recuperar-clave/solicitar', {
    method: 'POST',
    body: JSON.stringify({ correo })
  });
}

export function apiRestablecerClaveConOtp(datos: {
  correo: string;
  codigoOtp: string;
  nuevaContrasena: string;
  confirmarContrasena: string;
}) {
  return peticionApi<{ mensaje: string }>('/api/v1/auth/recuperar-clave/restablecer', {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

export function apiActualizarMiPerfil(datos: {
  nombres: string;
  apellidos: string;
  telefono?: string;
  contrasenaActual?: string;
  nuevaContrasena?: string;
  confirmarNuevaContrasena?: string;
}) {
  return peticionApi<UsuarioSesion>('/api/v1/auth/perfil', {
    method: 'PUT',
    body: JSON.stringify(datos)
  });
}

export function apiListarMiHistorialDonaciones(pagina = 0, tamano = 8) {
  return peticionApi<PaginaRespuesta<DonacionDetalleDto>>(
    `/api/v1/donaciones/mis-donaciones?pagina=${pagina}&tamano=${tamano}`
  );
}

export async function apiDescargarReciboDonacionPdf(donacionId: number, referencia: string) {
  const token = obtenerToken();
  const res = await fetch(`/api/v1/donaciones/${donacionId}/recibo-pdf`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  });
  if (!res.ok) {
    throw new Error('No fue posible generar el recibo en PDF en este momento');
  }
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const enlace = document.createElement('a');
  enlace.href = url;
  enlace.download = `recibo-${referencia}.pdf`;
  document.body.appendChild(enlace);
  enlace.click();
  enlace.remove();
  setTimeout(() => URL.revokeObjectURL(url), 5000);
}

export function apiListarCategoriasOficiales() {
  return peticionApi<string[]>('/api/v1/sistema/categorias');
}

export function apiObtenerConfigGlobalAdmin() {
  return peticionApi<{ montoFijoBase: number; categorias: string[] }>('/api/v1/superadmin/configuracion');
}

export function apiGuardarConfigGlobalAdmin(montoFijoBase: number, categorias: string[]) {
  return peticionApi<{ mensaje: string; montoFijoBase: number; categorias: string[] }>(
    '/api/v1/superadmin/configuracion',
    {
      method: 'PUT',
      body: JSON.stringify({ montoFijoBase, categorias })
    }
  );
}

// --- Sprint 6: Mensajeria por Curso, Seguimiento Academico y Logs de Auditoria ---
export function apiListarContactosMensajeria() {
  return peticionApi<ContactoMensajeriaDto[]>('/api/v1/mensajes/contactos');
}

export function apiListarMensajesPorCurso(cursoId: number) {
  return peticionApi<MensajeCursoDto[]>(`/api/v1/mensajes/curso/${cursoId}`);
}

export function apiSubirAdjuntoMensaje(archivo: File) {
  const form = new FormData();
  form.append('archivo', archivo);
  return peticionApi<{ adjuntoUrl: string }>('/api/v1/mensajes/adjunto', {
    method: 'POST',
    body: form
  });
}

export function apiEnviarMensajeCurso(datos: {
  cursoId: number;
  destinatarioId: number;
  asunto: string;
  contenido: string;
  adjuntoUrl?: string | null;
}) {
  return peticionApi<MensajeCursoDto>('/api/v1/mensajes', {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

export function apiConsultarSeguimientoCurso(cursoId: number) {
  return peticionApi<SeguimientoAlumnoDto[]>(`/api/v1/docente/cursos/${cursoId}/seguimiento`);
}

export function apiListarLogsAuditoriaAdmin(pagina = 0, tamano = 15) {
  return peticionApi<PaginaRespuesta<LogAuditoriaDto>>(
    `/api/v1/superadmin/auditoria?pagina=${pagina}&tamano=${tamano}`
  );
}

// --- Sprint 7: Certificado PDF y Administracion Multi-Chat IA + RAG ---
export async function apiDescargarCertificadoCursoPdf(cursoId: number, codigoCertificado: string) {
  const token = obtenerToken();
  const res = await fetch(`/api/v1/estudiante/cursos/${cursoId}/certificado-pdf`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  });
  if (!res.ok) {
    throw new Error('Debe completar todos los módulos y aprobar el examen final para obtener el certificado');
  }
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `certificado-${codigoCertificado || cursoId}.pdf`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 5000);
}

export function apiListarChatsIaAdmin() {
  return peticionApi<ChatIADto[]>('/api/v1/superadmin/chats-ia');
}

export function apiCrearChatIaAdmin(datos: Omit<ChatIADto, 'id'>) {
  return peticionApi<ChatIADto>('/api/v1/superadmin/chats-ia', {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

export function apiEditarChatIaAdmin(chatId: number, datos: Omit<ChatIADto, 'id' | 'documentosIndexados'>) {
  return peticionApi<ChatIADto>(`/api/v1/superadmin/chats-ia/${chatId}`, {
    method: 'PUT',
    body: JSON.stringify(datos)
  });
}

export function apiEliminarChatIaAdmin(chatId: number) {
  return peticionApi<{ mensaje: string }>(`/api/v1/superadmin/chats-ia/${chatId}`, {
    method: 'DELETE'
  });
}

export function apiListarDocumentosChatIa(chatId: number) {
  return peticionApi<DocumentoIADto[]>(`/api/v1/superadmin/chats-ia/${chatId}/documentos`);
}

export function apiSubirDocumentoChatIa(chatId: number, archivo: File) {
  const form = new FormData();
  form.append('archivo', archivo);
  return peticionApi<DocumentoIADto>(`/api/v1/superadmin/chats-ia/${chatId}/documentos`, {
    method: 'POST',
    body: form
  });
}

export function apiEliminarDocumentoChatIa(chatId: number, documentoId: number) {
  return peticionApi<{ mensaje: string }>(`/api/v1/superadmin/chats-ia/${chatId}/documentos/${documentoId}`, {
    method: 'DELETE'
  });
}

export function apiReindexarChatIa(chatId: number) {
  return peticionApi<DocumentoIADto[]>(`/api/v1/superadmin/chats-ia/${chatId}/reindexar`, {
    method: 'POST'
  });
}

export function apiListarChatsIaEstudiante() {
  return peticionApi<ChatIADto[]>('/api/v1/chats-ia');
}

export function apiConsultarChatIa(
  chatId: number,
  datos: {
    aceptoDisclaimer: boolean;
    rangoEdad: string;
    areaConsulta: string;
    sintomas: string;
    tiempoEvolucion: string;
    preguntaAdicional?: string;
  }
) {
  return peticionApi<RespuestaOrientacionIADto>(`/api/v1/chats-ia/${chatId}/consultar`, {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

// --- Sprint 8: Reportes administrativos y exportacion CSV (Excel) ---
export type TipoReporte = 'usuarios' | 'donaciones' | 'cursos';

export function apiObtenerResumenReportes() {
  return peticionApi<Record<string, number>>('/api/v1/reportes/resumen');
}

export async function apiDescargarReporteCsv(tipo: TipoReporte) {
  const token = obtenerToken();
  const res = await fetch(`/api/v1/reportes/${tipo}/csv`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  });
  if (!res.ok) {
    throw new Error('No fue posible generar el reporte solicitado');
  }
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `reporte-${tipo}-${new Date().toISOString().slice(0, 10)}.csv`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 5000);
}

// --- Chat IA Conversacional Hibrido (Gemini API + ML RandomForest + RAG pgvector) ---
export function apiConversarChatIa(
  chatId: number,
  datos: { aceptoDisclaimer: boolean; mensajes: MensajeChatIADto[] }
) {
  return peticionApi<RespuestaConversacionIADto>(`/api/v1/chats-ia/${chatId}/conversar`, {
    method: 'POST',
    body: JSON.stringify(datos)
  });
}

export function apiObtenerEstadoMotorIa() {
  return peticionApi<EstadoMotorIADto>('/api/v1/superadmin/chats-ia/motor');
}

export function apiGuardarConfigMotorIa(datos: { geminiApiKey?: string; modeloGemini?: string }) {
  return peticionApi<EstadoMotorIADto>('/api/v1/superadmin/chats-ia/motor', {
    method: 'PUT',
    body: JSON.stringify(datos)
  });
}

// --- SEO Publico y Configuracion SEO del Superusuario ---
export function apiObtenerConfigSeoPublica() {
  return peticionApi<import('../tipos/dominio').ConfiguracionSeoDto>('/api/v1/sistema/seo');
}

export function apiGuardarConfigSeoAdmin(datos: import('../tipos/dominio').ConfiguracionSeoDto) {
  return peticionApi<import('../tipos/dominio').ConfiguracionSeoDto>('/api/v1/superadmin/configuracion/seo', {
    method: 'PUT',
    body: JSON.stringify(datos)
  });
}

export function apiObtenerCursoPublicoPorId(cursoId: number) {
  return peticionApi<CursoDetalle>(`/api/v1/cursos/publico/${cursoId}`);
}

// --- Integraciones de Produccion (Wompi + SMTP real cifrado AES-256-GCM) ---
export function apiObtenerIntegracionesAdmin() {
  return peticionApi<import('../tipos/dominio').ConfiguracionIntegracionesDto>('/api/v1/superadmin/integraciones');
}

export function apiGuardarIntegracionesAdmin(datos: {
  pagoModo: 'SANDBOX' | 'WOMPI';
  pagoMoneda: 'USD' | 'COP';
  wompiPublicKey: string;
  wompiIntegritySecret?: string;
  wompiEventsSecret?: string;
  instruccionesBanco: string;
  smtpHost: string;
  smtpPort: number;
  smtpUser: string;
  smtpPassword?: string;
  smtpFrom: string;
  smtpTls: boolean;
}) {
  return peticionApi<import('../tipos/dominio').ConfiguracionIntegracionesDto>('/api/v1/superadmin/integraciones', {
    method: 'PUT',
    body: JSON.stringify(datos)
  });
}

export function apiProbarCorreoSmtpAdmin(destino: string) {
  return peticionApi<{ mensaje: string }>('/api/v1/superadmin/integraciones/probar-smtp', {
    method: 'POST',
    body: JSON.stringify({ destino })
  });
}
