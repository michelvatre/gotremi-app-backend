-- Mejoras Módulo 4.2: Amenidades y Reservaciones
-- 1. Reemplaza el unique constraint rígido por un índice único parcial que excluye CANCELADA/RECHAZADA para permitir re-reservar horarios liberados.
-- 2. Agrega columna motivo_rechazo_cancelacion e índice compuesto por fecha para calendarios y auditoría.

ALTER TABLE condominio.reservas_amenidad
    DROP CONSTRAINT IF EXISTS uq_amenidad_fecha_horario;

CREATE UNIQUE INDEX IF NOT EXISTS uq_amenidad_fecha_horario_activa
    ON condominio.reservas_amenidad (tenant_id, amenidad_id, fecha_evento, hora_inicio, hora_fin)
    WHERE estatus NOT IN ('CANCELADA', 'RECHAZADA');

ALTER TABLE condominio.reservas_amenidad
    ADD COLUMN IF NOT EXISTS motivo_rechazo_cancelacion TEXT;

CREATE INDEX IF NOT EXISTS idx_reservas_amenidad_tenant_fecha
    ON condominio.reservas_amenidad (tenant_id, amenidad_id, fecha_evento, estatus);
