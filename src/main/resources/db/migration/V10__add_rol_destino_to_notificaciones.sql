-- ============================================================================
-- Migración Flyway: V10__add_rol_destino_to_notificaciones.sql
-- Descripción: Agregar columna rol_destino a util.notificaciones para notificaciones dirigidas a roles (ej. ADMIN)
-- ============================================================================

ALTER TABLE util.notificaciones ADD COLUMN IF NOT EXISTS rol_destino VARCHAR(50);

COMMENT ON COLUMN util.notificaciones.rol_destino IS 'Rol específico del tenant al que va dirigida la notificación (ej. ADMIN). NULL para notificaciones personales directas o broadcast general';

CREATE INDEX IF NOT EXISTS idx_notif_tenant_rol ON util.notificaciones(tenant_id, rol_destino) WHERE rol_destino IS NOT NULL;
