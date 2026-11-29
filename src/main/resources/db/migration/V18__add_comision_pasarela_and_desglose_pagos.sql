-- ============================================================================
-- Migración Flyway: V18__add_comision_pasarela_and_desglose_pagos.sql
-- Descripción: Parametrización de comisiones de pasarela (absorbe condominio vs
--              traslada residente) y desglose de montos (subtotal, comisión, total)
--              en transacciones de pago.
-- ============================================================================

-- 1. Agregar columnas de configuración de comisión en pasarelas_pago_config
ALTER TABLE condominio.pasarelas_pago_config
    ADD COLUMN IF NOT EXISTS modo_cobro_comision VARCHAR(30) NOT NULL DEFAULT 'ABSORBE_CONDOMINIO',
    ADD COLUMN IF NOT EXISTS comision_porcentaje NUMERIC(5,2) NOT NULL DEFAULT 3.49,
    ADD COLUMN IF NOT EXISTS comision_fija NUMERIC(12,2) NOT NULL DEFAULT 4.00,
    ADD COLUMN IF NOT EXISTS comision_iva_porcentaje NUMERIC(5,2) NOT NULL DEFAULT 16.00;

-- 2. Agregar columnas de desglose financiero en pagos
ALTER TABLE condominio.pagos
    ADD COLUMN IF NOT EXISTS monto_subtotal NUMERIC(12,2),
    ADD COLUMN IF NOT EXISTS monto_comision NUMERIC(12,2) NOT NULL DEFAULT 0.00;

-- 3. Backfill retrocompatible para pagos existentes
UPDATE condominio.pagos
SET monto_subtotal = monto_total,
    monto_comision = 0.00
WHERE monto_subtotal IS NULL;

-- 4. Comentarios descriptivos en catálogo de PostgreSQL
COMMENT ON COLUMN condominio.pasarelas_pago_config.modo_cobro_comision IS 'Define si la comisión la absorbe el condominio o se traslada al residente (ABSORBE_CONDOMINIO, TRASLADA_RESIDENTE)';
COMMENT ON COLUMN condominio.pasarelas_pago_config.comision_porcentaje IS 'Porcentaje de comisión que cobra la pasarela (ej. 3.49 para 3.49%)';
COMMENT ON COLUMN condominio.pasarelas_pago_config.comision_fija IS 'Cuota fija por transacción de la pasarela (ej. 4.00 MXN)';
COMMENT ON COLUMN condominio.pasarelas_pago_config.comision_iva_porcentaje IS 'Porcentaje de IVA aplicable sobre la comisión de la pasarela (ej. 16.00%)';

COMMENT ON COLUMN condominio.pagos.monto_subtotal IS 'Monto neto correspondiente a la liquidación de cargos o saldo a favor';
COMMENT ON COLUMN condominio.pagos.monto_comision IS 'Monto de comisión cobrado al usuario por procesamiento en pasarela digital';
