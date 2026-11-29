-- ============================================================================
-- Migración Flyway: V16__add_concepto_id_to_cargos_casa.sql
-- Descripción: Vinculación formal entre cargos_casa y catalogo_conceptos
--              para control de tarifas, antifraude, vencimientos automáticos
--              y trazabilidad financiera por concepto.
-- ============================================================================

-- 1. Agregar columna concepto_id con FK a condominio.catalogo_conceptos
ALTER TABLE condominio.cargos_casa
    ADD COLUMN IF NOT EXISTS concepto_id UUID REFERENCES condominio.catalogo_conceptos(id) ON DELETE SET NULL;

-- 2. Crear índice compuesto para búsquedas y agregaciones por tenant y concepto
CREATE INDEX IF NOT EXISTS idx_cargos_casa_concepto 
    ON condominio.cargos_casa (tenant_id, concepto_id);

-- 3. Backfill seguro: Asociar cargos existentes generados previamente por emisión recurrente
UPDATE condominio.cargos_casa c
SET concepto_id = c.id_referencia
FROM condominio.catalogo_conceptos cc
WHERE c.id_referencia = cc.id
  AND c.concepto_id IS NULL;

-- 4. Documentación de columnas
COMMENT ON COLUMN condominio.cargos_casa.concepto_id IS 'UUID del concepto maestro en catalogo_conceptos del que se originó este cargo (NULL para cargos ad-hoc extraordinarios)';
