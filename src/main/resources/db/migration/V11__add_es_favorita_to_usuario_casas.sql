-- ============================================================================
-- Migración Flyway: V11__add_es_favorita_to_usuario_casas.sql
-- Descripción: Agrega soporte para marcar una casa como favorita / predeterminada
--              en el carrusel de propiedades del residente.
-- ============================================================================

ALTER TABLE condominio.usuario_casas
ADD COLUMN IF NOT EXISTS es_favorita BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN condominio.usuario_casas.es_favorita IS 'Indica si la vinculación es la casa favorita/predeterminada del usuario en el tenant';

-- Índice para optimizar consultas de ordenamiento y filtrado por casa favorita
CREATE INDEX IF NOT EXISTS idx_usuario_casas_favorita
ON condominio.usuario_casas (tenant_id, usuario_id, es_favorita);
