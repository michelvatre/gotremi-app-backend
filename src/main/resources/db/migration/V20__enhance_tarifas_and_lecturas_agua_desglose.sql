-- ============================================================================
-- Migración Flyway: V20__enhance_tarifas_and_lecturas_agua_desglose.sql
-- Descripción: Agrega soporte para desglose oficial de cuotas fijas
--              (Alcantarillado, Saneamiento y Mantenimiento de Red) y modo de
--              cálculo tarifario dinámico (ESCALONADO / PERDIDA_SUBSIDIO).
-- ============================================================================

-- 1. Nuevas columnas en condominio.tarifas_agua_config
ALTER TABLE condominio.tarifas_agua_config
    ADD COLUMN IF NOT EXISTS cuota_alcantarillado NUMERIC(10,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS cuota_saneamiento NUMERIC(10,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS modo_calculo VARCHAR(30) NOT NULL DEFAULT 'ESCALONADO';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_tarifas_agua_alcantarillado_non_neg') THEN
        ALTER TABLE condominio.tarifas_agua_config
            ADD CONSTRAINT chk_tarifas_agua_alcantarillado_non_neg CHECK (cuota_alcantarillado >= 0);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_tarifas_agua_saneamiento_non_neg') THEN
        ALTER TABLE condominio.tarifas_agua_config
            ADD CONSTRAINT chk_tarifas_agua_saneamiento_non_neg CHECK (cuota_saneamiento >= 0);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_tarifas_agua_modo_calculo') THEN
        ALTER TABLE condominio.tarifas_agua_config
            ADD CONSTRAINT chk_tarifas_agua_modo_calculo CHECK (modo_calculo IN ('ESCALONADO', 'PERDIDA_SUBSIDIO'));
    END IF;
END $$;

COMMENT ON COLUMN condominio.tarifas_agua_config.cuota_alcantarillado IS 'Cuota fija mensual por servicio de alcantarillado en MXN';
COMMENT ON COLUMN condominio.tarifas_agua_config.cuota_saneamiento IS 'Cuota fija mensual por servicio de saneamiento en MXN';
COMMENT ON COLUMN condominio.tarifas_agua_config.modo_calculo IS 'Modalidad de cálculo por m3: ESCALONADO (por bloques) o PERDIDA_SUBSIDIO (si supera límite aplica tarifa sin subsidio a todo el consumo)';

-- 2. Nuevas columnas de snapshot financiero en condominio.lecturas_agua
ALTER TABLE condominio.lecturas_agua
    ADD COLUMN IF NOT EXISTS cuota_alcantarillado NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS cuota_saneamiento NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS cuota_mantenimiento_red NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS modo_calculo_aplicado VARCHAR(30) NOT NULL DEFAULT 'ESCALONADO';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_lecturas_agua_alcantarillado_non_neg') THEN
        ALTER TABLE condominio.lecturas_agua
            ADD CONSTRAINT chk_lecturas_agua_alcantarillado_non_neg CHECK (cuota_alcantarillado >= 0);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_lecturas_agua_saneamiento_non_neg') THEN
        ALTER TABLE condominio.lecturas_agua
            ADD CONSTRAINT chk_lecturas_agua_saneamiento_non_neg CHECK (cuota_saneamiento >= 0);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_lecturas_agua_mtto_red_non_neg') THEN
        ALTER TABLE condominio.lecturas_agua
            ADD CONSTRAINT chk_lecturas_agua_mtto_red_non_neg CHECK (cuota_mantenimiento_red >= 0);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_lecturas_agua_modo_calculo') THEN
        ALTER TABLE condominio.lecturas_agua
            ADD CONSTRAINT chk_lecturas_agua_modo_calculo CHECK (modo_calculo_aplicado IN ('ESCALONADO', 'PERDIDA_SUBSIDIO'));
    END IF;
END $$;

-- 3. Backfill idempotente para lecturas históricas
UPDATE condominio.lecturas_agua
SET cuota_mantenimiento_red = cuota_fija
WHERE cuota_fija > 0
  AND cuota_alcantarillado = 0
  AND cuota_saneamiento = 0
  AND cuota_mantenimiento_red = 0;

COMMENT ON COLUMN condominio.lecturas_agua.cuota_alcantarillado IS 'Snapshot de cuota fija de alcantarillado aplicada a la lectura';
COMMENT ON COLUMN condominio.lecturas_agua.cuota_saneamiento IS 'Snapshot de cuota fija de saneamiento aplicada a la lectura';
COMMENT ON COLUMN condominio.lecturas_agua.cuota_mantenimiento_red IS 'Snapshot de cuota fija de mantenimiento de red aplicada a la lectura';
COMMENT ON COLUMN condominio.lecturas_agua.modo_calculo_aplicado IS 'Modalidad de cálculo tarifario aplicada al calcular la lectura';
