-- ============================================================================
-- Migración V7: Soporte para cancelación y condonación de multas
-- Módulo: condominio
-- ============================================================================

-- 1. Agregar columnas de auditoría y trazabilidad de cancelación en multas
ALTER TABLE condominio.multas
    ADD COLUMN IF NOT EXISTS motivo_cancelacion TEXT,
    ADD COLUMN IF NOT EXISTS fecha_cancelacion TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS cancelado_por_usuario_id UUID;

-- 2. Actualizar constraint de estatus para soportar todo el ciclo de vida (PENDIENTE_PAGO, PAGADA, CANCELADA, CONDONADA)
ALTER TABLE condominio.multas 
    DROP CONSTRAINT IF EXISTS chk_multa_estatus;

ALTER TABLE condominio.multas 
    ADD CONSTRAINT chk_multa_estatus 
    CHECK (estatus IN ('PENDIENTE_PAGO', 'PAGADA', 'PAGADO', 'CANCELADA', 'CONDONADA', 'ANULADO_ACUERDO'));

-- 3. Documentar nuevas columnas
COMMENT ON COLUMN condominio.multas.motivo_cancelacion 
    IS 'Motivo o justificación por el cual la multa fue cancelada o condonada';

COMMENT ON COLUMN condominio.multas.fecha_cancelacion 
    IS 'Fecha y hora exacta en que se ejecutó la cancelación o condonación';

COMMENT ON COLUMN condominio.multas.cancelado_por_usuario_id 
    IS 'UUID del usuario administrador u operador que canceló o condonó la sanción';
