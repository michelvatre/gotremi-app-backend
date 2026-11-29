-- ============================================================================
-- Migración Flyway: V17__add_evidencia_url_and_fecha_pago_to_cargos_casa.sql
-- Descripción: Agrega soporte para evidencias multimedia (fotos/videos) en cuentas por cobrar
--              y fecha de liquidación completa para ciclo de vida y purga automática en Cloudflare R2
-- Módulo: Condominio / Finanzas y Cobranza (cargos_casa)
-- ============================================================================

-- 1. Agregar columnas para evidencia y fecha de pago completo
ALTER TABLE condominio.cargos_casa
    ADD COLUMN IF NOT EXISTS evidencia_url VARCHAR(1000) NULL,
    ADD COLUMN IF NOT EXISTS fecha_pago_completo TIMESTAMP WITH TIME ZONE NULL;

-- 2. Poblar retroactivamente fecha_pago_completo para cargos previamente liquidados
UPDATE condominio.cargos_casa
SET fecha_pago_completo = updated_at
WHERE estatus = 'PAGADO'
  AND fecha_pago_completo IS NULL;

-- 3. Índice parcial para optimizar al milisegundo la purga programada en el Scheduler (cargos pagados con evidencia)
CREATE INDEX IF NOT EXISTS idx_cargos_casa_evidencia_pago
    ON condominio.cargos_casa (estatus, fecha_pago_completo)
    WHERE evidencia_url IS NOT NULL;

-- 4. Documentación de columnas
COMMENT ON COLUMN condominio.cargos_casa.evidencia_url IS 'URL pública en Cloudflare R2 de la foto o video de evidencia que sustenta el cargo o sanción (opcional)';
COMMENT ON COLUMN condominio.cargos_casa.fecha_pago_completo IS 'Marca de tiempo en que el cargo fue liquidado en su totalidad (estatus PAGADO), utilizada para política de purga de 30 días';
