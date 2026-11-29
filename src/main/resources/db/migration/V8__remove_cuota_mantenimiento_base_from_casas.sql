-- ============================================================================
-- Migración V8: Desacoplar cuota_mantenimiento_base de casas
-- Módulo: condominio
-- ============================================================================

-- 1. Eliminar columna cuota_mantenimiento_base de la tabla condominio.casas
ALTER TABLE condominio.casas
    DROP COLUMN IF EXISTS cuota_mantenimiento_base;
