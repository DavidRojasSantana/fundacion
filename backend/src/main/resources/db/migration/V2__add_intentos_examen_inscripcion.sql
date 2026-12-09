-- ============================================================================
-- Migracion V2 (Sprint 3): Control persistente de intentos de Examen Final
-- e indice unico de Examen Final por curso (RQ12, RQ13 / CU12, CU13)
-- ============================================================================

ALTER TABLE inscripciones
    ADD COLUMN IF NOT EXISTS intentos_examen INTEGER NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX IF NOT EXISTS uk_examen_final_curso
    ON evaluaciones(curso_id)
    WHERE tipo_evaluacion = 'EXAMEN_FINAL';
