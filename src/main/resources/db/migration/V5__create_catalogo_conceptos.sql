-- ============================================================================
-- Migración Flyway: V5__create_catalogo_conceptos.sql
-- Descripción: Creación de catálogo parametrizable de conceptos, cuotas y
--              servicios por condominio (Multi-tenant) para evitar datos hardcodeados.
-- ============================================================================

CREATE TABLE IF NOT EXISTS condominio.catalogo_conceptos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    clave VARCHAR(50) NOT NULL,
    nombre VARCHAR(150) NOT NULL,
    descripcion TEXT,
    tipo_cargo VARCHAR(40) NOT NULL,
    monto_base NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    es_monto_editable BOOLEAN NOT NULL DEFAULT FALSE,
    es_recurrente BOOLEAN NOT NULL DEFAULT FALSE,
    frecuencia VARCHAR(30) NOT NULL DEFAULT 'EVENTUAL',
    dia_corte_sugerido INT,
    dias_para_vencimiento INT NOT NULL DEFAULT 10,
    permite_solicitud_residente BOOLEAN NOT NULL DEFAULT FALSE,
    icono_url TEXT,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_catalogo_concepto_clave UNIQUE (tenant_id, clave),
    CONSTRAINT chk_catalogo_monto_base CHECK (monto_base >= 0),
    CONSTRAINT chk_catalogo_tipo_cargo CHECK (tipo_cargo IN ('MTTO_MENSUAL', 'MTTO_ANUAL', 'AGUA', 'MULTA', 'RECARGO_MORA', 'CUOTA_EXTRAORDINARIA', 'SOLICITUD_TAG', 'RESERVA_AMENIDAD')),
    CONSTRAINT chk_catalogo_frecuencia CHECK (frecuencia IN ('MENSUAL', 'BIMESTRAL', 'ANUAL', 'EVENTUAL', 'A_DEMANDA_RESIDENTE'))
);

CREATE INDEX IF NOT EXISTS idx_catalogo_conceptos_tenant ON condominio.catalogo_conceptos (tenant_id, activo);
CREATE INDEX IF NOT EXISTS idx_catalogo_conceptos_residente ON condominio.catalogo_conceptos (tenant_id, permite_solicitud_residente, activo);

COMMENT ON TABLE condominio.catalogo_conceptos IS 'Catálogo maestro parametrizable de conceptos de cobro, cuotas y servicios por condominio';
COMMENT ON COLUMN condominio.catalogo_conceptos.clave IS 'Código único identificador del concepto por condominio (ej. MTTO_ORD, TAG_RFID, MULTA_RUIDO)';
COMMENT ON COLUMN condominio.catalogo_conceptos.permite_solicitud_residente IS 'Indica si este concepto aparece como producto/servicio solicitables desde la app del residente';
