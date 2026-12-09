-- ============================================================================
-- Migracion V1: Esquema base PostgreSQL 16 + pgvector
-- Alineado con DIAGRAMA_CLASES_POO.md y ARQUITECTURA.md
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS vector;

-- 1. Jerarquia polimorfica de Usuario (Superusuario, Docente, Estudiante)
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    role VARCHAR(20) NOT NULL,
    correo VARCHAR(150) NOT NULL UNIQUE,
    contrasena_hash VARCHAR(255) NOT NULL,
    nombres VARCHAR(80) NOT NULL,
    apellidos VARCHAR(80) NOT NULL,
    telefono VARCHAR(30),
    correo_verificado BOOLEAN NOT NULL DEFAULT FALSE,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- Campos especificos Superusuario
    nivel_auditoria INTEGER,
    -- Campos especificos Docente
    especialidad VARCHAR(120),
    biografia VARCHAR(500),
    -- Campos especificos Estudiante
    tipo_membresia VARCHAR(20),
    fecha_fin_premium TIMESTAMP
);

CREATE INDEX idx_users_role ON users(role);
CREATE INDEX idx_users_membresia_exp ON users(tipo_membresia, fecha_fin_premium);

-- 2. Codigos OTP de verificacion y recuperacion
CREATE TABLE codigos_verificacion (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    codigo VARCHAR(6) NOT NULL,
    proposito VARCHAR(30) NOT NULL,
    fecha_expiracion TIMESTAMP NOT NULL,
    usado BOOLEAN NOT NULL DEFAULT FALSE,
    intentos_fallidos INTEGER NOT NULL DEFAULT 0,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 3. Cursos
CREATE TABLE cursos (
    id BIGSERIAL PRIMARY KEY,
    docente_id BIGINT NOT NULL REFERENCES users(id),
    titulo VARCHAR(120) NOT NULL,
    descripcion VARCHAR(2000) NOT NULL,
    categoria VARCHAR(80) NOT NULL,
    portada_url VARCHAR(500),
    modalidad VARCHAR(30) NOT NULL,
    tipo_acceso VARCHAR(20) NOT NULL DEFAULT 'GRATUITO',
    estado_publicacion VARCHAR(20) NOT NULL DEFAULT 'BORRADOR',
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_cursos_publicados ON cursos(estado_publicacion, tipo_acceso);

-- 4. Jerarquia polimorfica ContenidoModulo (ClaseVideoYouTube | ClaseEnVivo)
CREATE TABLE contenidos_modulo (
    id BIGSERIAL PRIMARY KEY,
    tipo_clase VARCHAR(25) NOT NULL,
    duracion_minutos INTEGER,
    -- ClaseVideoYouTube
    url_youtube VARCHAR(500),
    -- ClaseEnVivo (Google Meet / Zoom)
    plataforma VARCHAR(20),
    enlace_reunion VARCHAR(500),
    fecha_hora_inicio TIMESTAMP,
    zona_horaria VARCHAR(60)
);

-- 5. Jerarquia polimorfica EvaluacionBase (EvaluacionModulo | ExamenFinal)
CREATE TABLE evaluaciones (
    id BIGSERIAL PRIMARY KEY,
    tipo_evaluacion VARCHAR(25) NOT NULL,
    puntaje_minimo DOUBLE PRECISION NOT NULL DEFAULT 70.0,
    curso_id BIGINT REFERENCES cursos(id) ON DELETE CASCADE,
    titulo VARCHAR(150),
    instrucciones VARCHAR(1000),
    intentos_permitidos INTEGER
);

-- 6. Modulos ordenados secuencialmente (1..N)
CREATE TABLE modulos (
    id BIGSERIAL PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE CASCADE,
    numero_orden INTEGER NOT NULL,
    titulo VARCHAR(150) NOT NULL,
    descripcion VARCHAR(2000) NOT NULL,
    contenido_id BIGINT NOT NULL UNIQUE REFERENCES contenidos_modulo(id) ON DELETE CASCADE,
    evaluacion_id BIGINT UNIQUE REFERENCES evaluaciones(id) ON DELETE SET NULL,
    CONSTRAINT uk_modulo_curso_orden UNIQUE (curso_id, numero_orden)
);

-- 7. Preguntas autocalificables y Opciones
CREATE TABLE preguntas (
    id BIGSERIAL PRIMARY KEY,
    evaluacion_id BIGINT NOT NULL REFERENCES evaluaciones(id) ON DELETE CASCADE,
    enunciado VARCHAR(1000) NOT NULL,
    tipo_autocalificable VARCHAR(30) NOT NULL
);

CREATE TABLE opciones_respuesta (
    id BIGSERIAL PRIMARY KEY,
    pregunta_id BIGINT NOT NULL REFERENCES preguntas(id) ON DELETE CASCADE,
    texto VARCHAR(500) NOT NULL,
    correcta BOOLEAN NOT NULL DEFAULT FALSE
);

-- 8. Inscripciones y Progreso Secuencial por Modulo
CREATE TABLE inscripciones (
    id BIGSERIAL PRIMARY KEY,
    estudiante_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE CASCADE,
    estado VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    calificacion_final DOUBLE PRECISION,
    codigo_certificado VARCHAR(64) UNIQUE,
    fecha_inscripcion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_completado TIMESTAMP,
    CONSTRAINT uk_inscripcion_estudiante_curso UNIQUE (estudiante_id, curso_id)
);

CREATE TABLE progreso_modulos (
    id BIGSERIAL PRIMARY KEY,
    inscripcion_id BIGINT NOT NULL REFERENCES inscripciones(id) ON DELETE CASCADE,
    modulo_id BIGINT NOT NULL REFERENCES modulos(id) ON DELETE CASCADE,
    numero_orden INTEGER NOT NULL,
    desbloqueado BOOLEAN NOT NULL DEFAULT FALSE,
    contenido_visto BOOLEAN NOT NULL DEFAULT FALSE,
    evaluacion_aprobada BOOLEAN NOT NULL DEFAULT FALSE,
    puntaje_obtenido DOUBLE PRECISION,
    CONSTRAINT uk_progreso_inscripcion_modulo UNIQUE (inscripcion_id, modulo_id)
);

-- 9. Donaciones mensuales (monto fijo base + monto adicional voluntario)
CREATE TABLE donaciones (
    id BIGSERIAL PRIMARY KEY,
    estudiante_id BIGINT NOT NULL REFERENCES users(id),
    referencia_transaccion VARCHAR(100) UNIQUE,
    monto_fijo_base DOUBLE PRECISION NOT NULL,
    monto_adicional DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    monto_total DOUBLE PRECISION NOT NULL,
    moneda VARCHAR(10) NOT NULL DEFAULT 'USD',
    metodo_pago VARCHAR(40) NOT NULL,
    nombre_donante VARCHAR(150) NOT NULL,
    tipo_documento VARCHAR(20) NOT NULL,
    numero_documento VARCHAR(40) NOT NULL,
    correo_recibo VARCHAR(150) NOT NULL,
    comprobante_url VARCHAR(500),
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    periodo_inicio DATE,
    periodo_fin DATE,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 10. Mensajeria asincrona por curso (Fase 2)
CREATE TABLE mensajes (
    id BIGSERIAL PRIMARY KEY,
    curso_id BIGINT NOT NULL REFERENCES cursos(id) ON DELETE CASCADE,
    remitente_id BIGINT NOT NULL REFERENCES users(id),
    destinatario_id BIGINT NOT NULL REFERENCES users(id),
    asunto VARCHAR(120) NOT NULL,
    contenido VARCHAR(2000) NOT NULL,
    adjunto_url VARCHAR(500),
    leido BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_envio TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 11. Multi-Chat IA / ML (Fase 3: Fonoaudiologia y futuros temas)
CREATE TABLE chats_ia (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(120) NOT NULL,
    especialidad VARCHAR(100) NOT NULL,
    descripcion VARCHAR(1000) NOT NULL,
    tipo_acceso VARCHAR(20) NOT NULL DEFAULT 'GRATUITO',
    texto_disclaimer VARCHAR(1000) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    creado_por BIGINT REFERENCES users(id),
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 12. Configuracion global y Logs de auditoria
CREATE TABLE configuracion_sistema (
    clave VARCHAR(80) PRIMARY KEY,
    valor VARCHAR(500) NOT NULL,
    actualizado_por BIGINT REFERENCES users(id),
    fecha_actualizacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE logs_auditoria (
    id BIGSERIAL PRIMARY KEY,
    actor_id BIGINT REFERENCES users(id),
    accion VARCHAR(120) NOT NULL,
    entidad_afectada VARCHAR(120) NOT NULL,
    detalle VARCHAR(1000),
    fecha_hora TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
