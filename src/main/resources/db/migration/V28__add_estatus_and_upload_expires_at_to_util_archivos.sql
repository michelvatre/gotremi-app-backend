ALTER TABLE util.archivos
    ADD COLUMN IF NOT EXISTS estatus VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN IF NOT EXISTS upload_expires_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_util_archivos_estatus_expires
    ON util.archivos (estatus, upload_expires_at)
    WHERE estatus = 'PENDING' AND eliminado = FALSE;
