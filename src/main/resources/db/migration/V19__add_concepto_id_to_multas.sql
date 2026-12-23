-- ============================================================================
-- Migración Flyway: V19__add_concepto_id_to_multas.sql
-- Descripción: Vincula cada multa disciplinaria con el Catálogo de Conceptos
--              (condominio.catalogo_conceptos) para heredar tarifas fijas o
--              editables, claves estandarizadas y días de vencimiento.
-- ============================================================================

ALTER TABLE condominio.multas
    ADD COLUMN IF NOT EXISTS concepto_id UUID REFERENCES condominio.catalogo_conceptos(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_multas_tenant_concepto
    ON condominio.multas (tenant_id, concepto_id);

COMMENT ON COLUMN condominio.multas.concepto_id IS 'UUID del concepto de tipo MULTA en catalogo_conceptos utilizado como tarifa base (NULL para multas históricas o ad-hoc)';
