export type RolUsuario = 'SUPERADMIN' | 'DOCENTE' | 'ESTUDIANTE';
export type TipoMembresia = 'GENERAL' | 'PREMIUM';
export type EstadoUsuario = 'PENDIENTE' | 'ACTIVO' | 'INACTIVO' | 'SUSPENDIDO';
export type TipoAccesoCurso = 'GRATUITO' | 'PREMIUM';
export type ModalidadCurso = 'VIDEO' | 'VIVO' | 'MIXTO';
export type EstadoPublicacionCurso = 'BORRADOR' | 'PUBLICADO' | 'ARCHIVADO';
export type TipoClaseModulo = 'YOUTUBE' | 'LIVE_MEETING';
export type PlataformaVivo = 'MEET' | 'ZOOM';
export type TipoPreguntaAutocalificable = 'SINGLE_CHOICE' | 'MULTI_CHOICE' | 'TRUE_FALSE';

export interface EstadoSaludSistema {
  estado: string;
  servicio: string;
  arquitectura: string;
  sprintActivo: string;
  montoBaseDonacionUsd: number;
  rolesSoportados: RolUsuario[];
  timestamp: string;
}

export interface ErrorApi {
  timestamp: string;
  estadoHttp: number;
  codigo: string;
  mensaje: string;
  detalles?: Record<string, string>;
}

export interface UsuarioSesion {
  id: number;
  correo: string;
  nombres: string;
  apellidos: string;
  nombreCompleto: string;
  telefono: string | null;
  rol: RolUsuario;
  estado: EstadoUsuario;
  correoVerificado: boolean;
  fechaCreacion: string;
  especialidad: string | null;
  biografia: string | null;
  tipoMembresia: TipoMembresia | null;
  esPremium: boolean;
  fechaFinPremium: string | null;
}

export interface RespuestaLogin {
  token: string;
  tipoToken: string;
  usuario: UsuarioSesion;
  membresiaExpiradaRecien: boolean;
}

export interface PaginaRespuesta<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface CrearUsuarioPayload {
  rol: 'DOCENTE' | 'ESTUDIANTE';
  correo: string;
  contrasenaTemporal: string;
  nombres: string;
  apellidos: string;
  telefono?: string;
  estado: EstadoUsuario;
  especialidad?: string;
  biografia?: string;
  tipoMembresia?: TipoMembresia;
  fechaFinPremium?: string | null;
}

export interface EditarUsuarioPayload {
  correo: string;
  nombres: string;
  apellidos: string;
  telefono?: string;
  estado: EstadoUsuario;
  nuevaContrasena?: string;
  especialidad?: string;
  biografia?: string;
  tipoMembresia?: TipoMembresia;
  fechaFinPremium?: string | null;
}

export interface ModuloDetalle {
  id: number;
  numeroOrden: number;
  titulo: string;
  descripcion: string;
  tipoClase: TipoClaseModulo;
  duracionMinutos: number | null;
  urlYoutube: string | null;
  urlEmbed: string | null;
  plataforma: PlataformaVivo | null;
  enlaceReunion: string | null;
  fechaHoraInicio: string | null;
  zonaHoraria: string | null;
  tieneEvaluacion: boolean;
}

export interface CursoDetalle {
  id: number;
  docenteId: number;
  nombreDocente: string;
  titulo: string;
  descripcion: string;
  categoria: string;
  portadaUrl: string | null;
  modalidad: ModalidadCurso;
  tipoAcceso: TipoAccesoCurso;
  estadoPublicacion: EstadoPublicacionCurso;
  cantidadModulos: number;
  fechaCreacion: string;
  modulos: ModuloDetalle[];
}

export interface GuardarCursoPayload {
  titulo: string;
  descripcion: string;
  categoria: string;
  modalidad: ModalidadCurso;
  portadaUrl?: string | null;
}

export interface GuardarModuloPayload {
  numeroOrden: number;
  titulo: string;
  descripcion: string;
  tipoClase: TipoClaseModulo;
  duracionMinutos?: number | null;
  urlYoutube?: string | null;
  plataforma?: PlataformaVivo | null;
  enlaceReunion?: string | null;
  fechaHoraInicio?: string | null;
  zonaHoraria?: string | null;
}

export interface ProgresoModuloItem {
  moduloId: number;
  numeroOrden: number;
  desbloqueado: boolean;
  contenidoVisto: boolean;
  aprobado: boolean;
  puntajeObtenido: number | null;
}

export interface InscripcionDetalle {
  id: number;
  cursoId: number;
  estado: string;
  calificacionFinal: number | null;
  intentosExamen: number;
  todosModulosAprobados: boolean;
  codigoCertificado: string | null;
  fechaInscripcion: string;
  progresoModulos: ProgresoModuloItem[];
}

// --- Sprint 3: Evaluaciones Autocalificables y Examen Final ---
export interface OpcionDocenteDto {
  id?: number;
  texto: string;
  correcta: boolean;
}

export interface PreguntaDocenteDto {
  id?: number;
  enunciado: string;
  tipoAutocalificable: TipoPreguntaAutocalificable;
  opciones: OpcionDocenteDto[];
}

export interface EvaluacionGestionDto {
  id: number;
  titulo: string | null;
  instrucciones: string | null;
  puntajeMinimo: number;
  intentosPermitidos: number | null;
  preguntas: PreguntaDocenteDto[];
}

export interface OpcionEstudianteDto {
  id: number;
  texto: string;
}

export interface PreguntaEstudianteDto {
  id: number;
  enunciado: string;
  tipoAutocalificable: TipoPreguntaAutocalificable;
  opciones: OpcionEstudianteDto[];
}

export interface EvaluacionEstudianteDto {
  id: number;
  titulo: string;
  instrucciones: string | null;
  puntajeMinimo: number;
  intentosPermitidos: number | null;
  preguntas: PreguntaEstudianteDto[];
}

export interface ResultadoCalificacionDto {
  puntajeObtenido: number;
  puntajeMinimo: number;
  aprobado: boolean;
  cursoCompletado: boolean;
  siguienteOrdenDesbloqueado: number | null;
  examenFinalHabilitado: boolean;
  intentosRealizados: number;
  intentosPermitidos: number | null;
  codigoCertificado: string | null;
  mensaje: string;
}

// --- Sprint 4: Donaciones Mensuales y Verificacion ---
export type EstadoDonacion = 'PENDING' | 'APPROVED' | 'REJECTED';
export type MetodoPagoDonacion = 'PASARELA_ONLINE' | 'TRANSFERENCIA_MANUAL';

export interface ParametrosDonacionDto {
  montoFijoBase: number;
  moneda: string;
  vigenciaDias: number;
}

export interface DonacionDetalleDto {
  id: number;
  estudianteId: number;
  correoEstudiante: string;
  referenciaTransaccion: string;
  montoFijoBase: number;
  montoAdicional: number;
  montoTotal: number;
  moneda: string;
  metodoPago: MetodoPagoDonacion;
  nombreDonante: string;
  tipoDocumento: string;
  numeroDocumento: string;
  correoRecibo: string;
  referenciaBanco: string | null;
  fechaPagoManual: string | null;
  comprobanteUrl: string | null;
  estado: EstadoDonacion;
  periodoInicio: string | null;
  periodoFin: string | null;
  fechaCreacion: string;
}

// --- Sprint 6: Mensajeria Asincrona, Seguimiento Academico y Auditoria ---
export interface ContactoMensajeriaDto {
  cursoId: number;
  tituloCurso: string;
  destinatarioId: number;
  nombreDestinatario: string;
  correoDestinatario: string;
  rolDestinatario: string;
}

export interface MensajeCursoDto {
  id: number;
  cursoId: number;
  remitenteId: number;
  nombreRemitente: string;
  destinatarioId: number;
  nombreDestinatario: string;
  asunto: string;
  contenido: string;
  adjuntoUrl: string | null;
  leido: boolean;
  fechaEnvio: string;
}

export interface SeguimientoAlumnoDto {
  inscripcionId: number;
  estudianteId: number;
  nombreEstudiante: string;
  correoEstudiante: string;
  tipoMembresia: TipoMembresia;
  estadoCurso: string;
  modulosAprobados: number;
  totalModulos: number;
  moduloActual: number;
  porcentajeAvance: number;
  calificacionFinal: number | null;
  intentosExamen: number;
  desgloseModulos: ProgresoModuloItem[];
}

export interface LogAuditoriaDto {
  id: number;
  actorId: number | null;
  accion: string;
  entidadAfectada: string;
  detalle: string | null;
  fechaHora: string;
}

// --- Sprint 7 y 8: Multi-Chat IA, RAG Documental y Orientacion ML ---
export interface ChatIADto {
  id: number;
  nombre: string;
  especialidad: string;
  descripcion: string;
  tipoAcceso: TipoAccesoCurso;
  textoDisclaimer: string;
  activo: boolean;
  documentosIndexados?: number;
}

export interface DocumentoIADto {
  id: number;
  chatIaId: number;
  nombreArchivo: string;
  formato: string;
  estadoIndexacion: 'PENDING' | 'INDEXED' | 'ERROR';
  fragmentosGenerados: number;
  detalleError: string | null;
  fechaCarga: string;
}

export interface RespuestaOrientacionIADto {
  nivelPrioridad: string;
  fragmentosConsultados: number;
  orientacion: string;
  disclaimer: string;
}

export interface MensajeChatIADto {
  rol: 'user' | 'assistant';
  contenido: string;
}

export interface RespuestaConversacionIADto {
  respuesta: string;
  nivelPrioridad: string | null;
  areaDetectada: string | null;
  rangoEdadDetectado: string | null;
  tiempoDetectado: string | null;
  fragmentosConsultados: number;
  fuentesResumen: string[];
  sugerencias: string[];
  motorConversacional: string;
  disclaimer: string;
}

export interface EstadoMotorIADto {
  tieneApiKey: boolean;
  apiKeyEnmascarada: string;
  modeloGemini: string;
  fuenteConfiguracion: 'PANEL_SUPERADMIN' | 'ARCHIVO_ENV' | 'RESPALDO_LOCAL';
}

export interface ConfiguracionSeoDto {
  nombreSitio: string;
  descripcion: string;
  palabrasClave: string;
  ciudadPais: string;
  urlPublica: string;
  googleSiteVerification: string;
}

export interface ConfiguracionIntegracionesDto {
  pagoModo: 'SANDBOX' | 'WOMPI';
  pagoMoneda: 'USD' | 'COP';
  wompiPublicKey: string;
  tieneWompiIntegrity: boolean;
  wompiIntegrityEnmascarada: string;
  tieneWompiEvents: boolean;
  wompiEventsEnmascarada: string;
  instruccionesBanco: string;
  smtpHost: string;
  smtpPort: number;
  smtpUser: string;
  tieneSmtpPassword: boolean;
  smtpFrom: string;
  smtpTls: boolean;
}
