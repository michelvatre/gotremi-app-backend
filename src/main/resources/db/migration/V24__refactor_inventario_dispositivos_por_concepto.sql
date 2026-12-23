-- Refactor del Inventario de Dispositivos de Acceso para operar 100% dinámico por Catálogo de Conceptos (conceptoId + requiere_inventario)

ALTER TABLE condominio.catalogo_conceptos
    ADD COLUMN IF NOT EXISTS requiere_inventario BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE condominio.catalogo_conceptos
SET requiere_inventario = TRUE
WHERE tipo_cargo = 'SOLICITUD_TAG';

ALTER TABLE condominio.solicitudes_dispositivos
    ADD COLUMN IF NOT EXISTS concepto_id UUID REFERENCES condominio.catalogo_conceptos(id);

CREATE INDEX IF NOT EXISTS idx_sol_disp_tenant_concepto
    ON condominio.solicitudes_dispositivos (tenant_id, concepto_id);

-- Limpiar posibles registros iniciales basados únicamente en enum de V23 antes de exigir concepto_id NOT NULL
DELETE FROM condominio.inventario_dispositivos_movimientos;
DELETE FROM condominio.inventario_dispositivos;

ALTER TABLE condominio.inventario_dispositivos
    DROP CONSTRAINT IF EXISTS uq_inventario_disp_tenant_tipo;

ALTER TABLE condominio.inventario_dispositivos
    ALTER COLUMN tipo_dispositivo DROP NOT NULL,
    ADD COLUMN IF NOT EXISTS concepto_id UUID NOT NULL REFERENCES condominio.catalogo_conceptos(id) ON DELETE CASCADE;

ALTER TABLE condominio.inventario_dispositivos
    ADD CONSTRAINT uq_inventario_disp_tenant_concepto UNIQUE (tenant_id, concepto_id);

ALTER TABLE condominio.inventario_dispositivos_movimientos
    ALTER COLUMN tipo_dispositivo DROP NOT NULL,
    ADD COLUMN IF NOT EXISTS concepto_id UUID NOT NULL REFERENCES condominio.catalogo_conceptos(id) ON DELETE CASCADE;

CREATE INDEX IF NOT EXISTS idx_inv_disp_mov_tenant_concepto
    ON condominio.inventario_dispositivos_movimientos (tenant_id, concepto_id, created_at DESC);
