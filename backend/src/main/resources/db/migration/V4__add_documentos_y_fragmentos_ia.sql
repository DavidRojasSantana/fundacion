-- ============================================================================
-- Migracion V4 (Sprint 7 - Fase 3): Documentos oficiales e indice vectorial RAG
-- sobre PostgreSQL + pgvector (RQ28, RQ30 / CU23, CU25)
-- ============================================================================

CREATE TABLE IF NOT EXISTS ai_documentos (
    id BIGSERIAL PRIMARY KEY,
    chat_ia_id BIGINT NOT NULL REFERENCES chats_ia(id) ON DELETE CASCADE,
    nombre_archivo VARCHAR(255) NOT NULL,
    formato VARCHAR(20) NOT NULL,
    ruta_archivo VARCHAR(500) NOT NULL,
    estado_indexacion VARCHAR(25) NOT NULL DEFAULT 'PENDING',
    fragmentos_generados INTEGER NOT NULL DEFAULT 0,
    detalle_error VARCHAR(500),
    fecha_carga TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ai_fragmentos_documento (
    id BIGSERIAL PRIMARY KEY,
    chat_ia_id BIGINT NOT NULL REFERENCES chats_ia(id) ON DELETE CASCADE,
    documento_id BIGINT NOT NULL REFERENCES ai_documentos(id) ON DELETE CASCADE,
    contenido TEXT NOT NULL,
    embedding vector(128) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_fragmentos_chat ON ai_fragmentos_documento(chat_ia_id);
