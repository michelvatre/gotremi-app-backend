ALTER TABLE condominio.movimientos_caja_condominio
    ADD COLUMN IF NOT EXISTS fondo VARCHAR(20) NOT NULL DEFAULT 'BANCO',
    ADD COLUMN IF NOT EXISTS es_traspaso BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS traspaso_grupo_id UUID;

CREATE INDEX IF NOT EXISTS idx_mov_caja_tenant_fondo
    ON condominio.movimientos_caja_condominio (tenant_id, fondo, tipo_movimiento);

CREATE INDEX IF NOT EXISTS idx_mov_caja_traspaso_grupo
    ON condominio.movimientos_caja_condominio (tenant_id, traspaso_grupo_id)
    WHERE traspaso_grupo_id IS NOT NULL;
