-- ============================================================================
-- Migración Flyway: V21__add_es_area_comun_to_casas.sql
-- Descripción: Agrega bandera booleana es_area_comun en condominio.casas para
--              identificar unidades de servicio del condominio (ej. Caseta,
--              Casa Club, Riego) que sí miden consumo de agua y suman al balance
--              de macro-medidor, pero sin generar adeudos ni aceptar residentes.
-- ============================================================================

ALTER TABLE condominio.casas
    ADD COLUMN IF NOT EXISTS es_area_comun BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_casas_tenant_estatus_area_comun
    ON condominio.casas (tenant_id, estatus, es_area_comun);

COMMENT ON COLUMN condominio.casas.es_area_comun IS 'Indica si la unidad corresponde a un área común del condominio (consumo absorbido por la administración sin cobro ni vinculación residencial)';
