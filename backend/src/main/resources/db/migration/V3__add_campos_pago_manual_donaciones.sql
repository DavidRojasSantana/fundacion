-- ============================================================================
-- Migracion V3 (Sprint 4 - Cierre MVP): Campos de transferencia manual en donaciones
-- ============================================================================

ALTER TABLE donaciones
    ADD COLUMN IF NOT EXISTS referencia_banco VARCHAR(100),
    ADD COLUMN IF NOT EXISTS fecha_pago_manual DATE;
