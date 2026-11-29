-- V15: Ampliar tipos de movimiento en ledger de saldo a favor y soportar auditoría de reversas y devoluciones

-- 1. Ampliar longitud de columna de tipo_movimiento a 20 caracteres
ALTER TABLE condominio.saldo_casa_movimientos
    ALTER COLUMN tipo_movimiento TYPE VARCHAR(20);

-- 2. Actualizar constraint de verificación para permitir los nuevos tipos
ALTER TABLE condominio.saldo_casa_movimientos
    DROP CONSTRAINT IF EXISTS chk_saldo_mov_tipo;

ALTER TABLE condominio.saldo_casa_movimientos
    ADD CONSTRAINT chk_saldo_mov_tipo CHECK (tipo_movimiento IN ('ABONO', 'CARGO', 'AJUSTE', 'DEVOLUCION'));

-- 3. Incorporar columnas de auditoría y vinculación de reversa
ALTER TABLE condominio.saldo_casa_movimientos
    ADD COLUMN IF NOT EXISTS es_reversado BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS movimiento_origen_id UUID REFERENCES condominio.saldo_casa_movimientos(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS comprobante_url VARCHAR(500);

-- 4. Índices para acelerar búsquedas de auditoría y trazabilidad
CREATE INDEX IF NOT EXISTS idx_saldo_mov_origen ON condominio.saldo_casa_movimientos (movimiento_origen_id);
CREATE INDEX IF NOT EXISTS idx_saldo_mov_tipo ON condominio.saldo_casa_movimientos (tenant_id, tipo_movimiento);
