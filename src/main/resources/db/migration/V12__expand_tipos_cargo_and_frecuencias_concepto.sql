-- ============================================================================
-- Migración Flyway: V12__expand_tipos_cargo_and_frecuencias_concepto.sql
-- Descripción: Unificación de tipo de cargo a MTTO (eliminando redundancia de
--              MTTO_MENSUAL / MTTO_ANUAL), ampliación de frecuencias reales y
--              unificación de A_DEMANDA_RESIDENTE a EVENTUAL.
-- ============================================================================

-- 1. Migración de datos existentes: Normalizar MTTO_MENSUAL y MTTO_ANUAL a MTTO
UPDATE condominio.catalogo_conceptos 
    SET tipo_cargo = 'MTTO' 
    WHERE tipo_cargo IN ('MTTO_MENSUAL', 'MTTO_ANUAL', 'CUOTA_ORDINARIA');

UPDATE condominio.cargos_casa 
    SET tipo_cargo = 'MTTO' 
    WHERE tipo_cargo IN ('MTTO_MENSUAL', 'MTTO_ANUAL', 'CUOTA_ORDINARIA');

-- 2. Migración de datos existentes: Normalizar A_DEMANDA_RESIDENTE a EVENTUAL
UPDATE condominio.catalogo_conceptos 
    SET frecuencia = 'EVENTUAL' 
    WHERE frecuencia = 'A_DEMANDA_RESIDENTE';

-- 3. Actualizar Check Constraint en condominio.catalogo_conceptos (tipo_cargo)
ALTER TABLE condominio.catalogo_conceptos 
    DROP CONSTRAINT IF EXISTS chk_catalogo_tipo_cargo;

ALTER TABLE condominio.catalogo_conceptos 
    ADD CONSTRAINT chk_catalogo_tipo_cargo CHECK (
        tipo_cargo IN (
            'MTTO',
            'AGUA',
            'MULTA',
            'RECARGO_MORA',
            'CUOTA_EXTRAORDINARIA',
            'SOLICITUD_TAG',
            'RESERVA_AMENIDAD',
            'SERVICIO_EXTRA',
            'PRODUCTO',
            'OTRO'
        )
    );

-- 4. Actualizar Check Constraint en condominio.catalogo_conceptos (frecuencia)
ALTER TABLE condominio.catalogo_conceptos 
    DROP CONSTRAINT IF EXISTS chk_catalogo_frecuencia;

ALTER TABLE condominio.catalogo_conceptos 
    ADD CONSTRAINT chk_catalogo_frecuencia CHECK (
        frecuencia IN (
            'MENSUAL',
            'BIMESTRAL',
            'TRIMESTRAL',
            'CUATRIMESTRAL',
            'SEMESTRAL',
            'ANUAL',
            'EVENTUAL'
        )
    );

-- 5. Actualizar Check Constraint en condominio.cargos_casa (tipo_cargo)
ALTER TABLE condominio.cargos_casa 
    DROP CONSTRAINT IF EXISTS chk_cargos_tipo;

ALTER TABLE condominio.cargos_casa 
    ADD CONSTRAINT chk_cargos_tipo CHECK (
        tipo_cargo IN (
            'MTTO',
            'AGUA',
            'MULTA',
            'RECARGO_MORA',
            'CUOTA_EXTRAORDINARIA',
            'SOLICITUD_TAG',
            'RESERVA_AMENIDAD',
            'SERVICIO_EXTRA',
            'PRODUCTO',
            'OTRO'
        )
    );
