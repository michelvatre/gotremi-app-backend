-- ============================================================================
-- Migración V9: Workflow de captura en borrador y aprobación de lecturas de agua
-- Módulo: condominio
-- ============================================================================

-- 1. Agregar columnas estatus, fecha_aprobacion y aprobado_por a lecturas_agua
ALTER TABLE condominio.lecturas_agua
    ADD COLUMN IF NOT EXISTS estatus VARCHAR(30) NOT NULL DEFAULT 'BORRADOR',
    ADD COLUMN IF NOT EXISTS fecha_aprobacion TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS aprobado_por UUID;

-- 2. Marcar lecturas históricas existentes como APROBADA
UPDATE condominio.lecturas_agua
SET estatus = 'APROBADA'
WHERE estatus = 'BORRADOR' AND created_at < NOW();

-- 3. Constraint de verificación de estatus
ALTER TABLE condominio.lecturas_agua
    DROP CONSTRAINT IF EXISTS chk_lecturas_agua_estatus;

ALTER TABLE condominio.lecturas_agua
    ADD CONSTRAINT chk_lecturas_agua_estatus
    CHECK (estatus IN ('BORRADOR', 'APROBADA', 'CANCELADA'));

-- 4. Índice para agilizar consultas de resumen y aprobación de período
CREATE INDEX IF NOT EXISTS idx_lecturas_agua_periodo_estatus
    ON condominio.lecturas_agua (tenant_id, periodo_anio, periodo_mes, estatus);
