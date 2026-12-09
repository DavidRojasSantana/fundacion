-- ============================================================================
-- Migracion V5: Permitir eliminacion limpia de Estudiantes/Docentes por el
-- Superusuario preservando bitacora de auditoria (CU06 / HU06).
-- ============================================================================

ALTER TABLE donaciones
    DROP CONSTRAINT IF EXISTS donaciones_estudiante_id_fkey,
    ADD CONSTRAINT donaciones_estudiante_id_fkey
        FOREIGN KEY (estudiante_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE mensajes
    DROP CONSTRAINT IF EXISTS mensajes_remitente_id_fkey,
    ADD CONSTRAINT mensajes_remitente_id_fkey
        FOREIGN KEY (remitente_id) REFERENCES users(id) ON DELETE CASCADE,
    DROP CONSTRAINT IF EXISTS mensajes_destinatario_id_fkey,
    ADD CONSTRAINT mensajes_destinatario_id_fkey
        FOREIGN KEY (destinatario_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE cursos
    DROP CONSTRAINT IF EXISTS cursos_docente_id_fkey,
    ADD CONSTRAINT cursos_docente_id_fkey
        FOREIGN KEY (docente_id) REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE chats_ia
    DROP CONSTRAINT IF EXISTS chats_ia_creado_por_fkey,
    ADD CONSTRAINT chats_ia_creado_por_fkey
        FOREIGN KEY (creado_por) REFERENCES users(id) ON DELETE SET NULL;

ALTER TABLE configuracion_sistema
    DROP CONSTRAINT IF EXISTS configuracion_sistema_actualizado_por_fkey,
    ADD CONSTRAINT configuracion_sistema_actualizado_por_fkey
        FOREIGN KEY (actualizado_por) REFERENCES users(id) ON DELETE SET NULL;

ALTER TABLE logs_auditoria
    DROP CONSTRAINT IF EXISTS logs_auditoria_actor_id_fkey,
    ADD CONSTRAINT logs_auditoria_actor_id_fkey
        FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE SET NULL;
