-- Fase 4.4: Constancias de No Adeudo (Configuración dinámica, Firmantes de Mesa Directiva y Expedientes con Snapshot/QR)

-- 1. Ampliar Check Constraints para permitir CONSTANCIA_NO_ADEUDO en catálogo y cargos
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
            'CONSTANCIA_NO_ADEUDO',
            'SERVICIO_EXTRA',
            'PRODUCTO',
            'OTRO'
        )
    );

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
            'CONSTANCIA_NO_ADEUDO',
            'SERVICIO_EXTRA',
            'PRODUCTO',
            'OTRO'
        )
    );

-- 2. Configuración y plantilla editable por condominio
CREATE TABLE IF NOT EXISTS condominio.constancia_no_adeudo_config (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    razon_social VARCHAR(250) NOT NULL,
    rfc VARCHAR(20),
    domicilio_fiscal VARCHAR(400),
    ciudad_estado VARCHAR(150) NOT NULL DEFAULT 'Santiago de Querétaro, Querétaro',
    telefono_contacto VARCHAR(50),
    correo_contacto VARCHAR(150),
    titulo_documento VARCHAR(150) NOT NULL DEFAULT 'CONSTANCIA DE NO ADEUDO',
    cuerpo_plantilla TEXT NOT NULL,
    pie_pagina TEXT,
    costo_expedicion NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    url_base_verificacion VARCHAR(300),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_constancia_config_tenant UNIQUE (tenant_id),
    CONSTRAINT chk_constancia_config_costo CHECK (costo_expedicion >= 0)
);

-- 3. Catálogo de firmantes autorizados (Mesa Directiva / Administración)
CREATE TABLE IF NOT EXISTS condominio.constancia_firmantes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    nombre_completo VARCHAR(150) NOT NULL,
    cargo VARCHAR(150) NOT NULL,
    firma_imagen_url TEXT,
    es_predeterminado BOOLEAN NOT NULL DEFAULT FALSE,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID
);

CREATE INDEX IF NOT EXISTS idx_constancia_firmantes_tenant_activo
    ON condominio.constancia_firmantes (tenant_id, activo, es_predeterminado DESC, nombre_completo ASC);

-- 4. Expediente de solicitudes y constancias emitidas con snapshot inmutable
CREATE TABLE IF NOT EXISTS condominio.constancias_no_adeudo (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    casa_id UUID NOT NULL,
    usuario_solicitante_id UUID NOT NULL,
    folio VARCHAR(60),
    nombre_propietario VARCHAR(200),
    motivo_solicitud VARCHAR(300),
    estatus VARCHAR(35) NOT NULL DEFAULT 'PENDIENTE_APROBACION',
    firmante_id UUID,
    firmante_nombre_snapshot VARCHAR(150),
    firmante_cargo_snapshot VARCHAR(150),
    firma_imagen_url_snapshot TEXT,
    cuerpo_renderizado_snapshot TEXT,
    pie_pagina_snapshot TEXT,
    fecha_emision DATE,
    fecha_corte DATE,
    costo_expedicion NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    cargo_casa_id UUID,
    aprobado_por_usuario_id UUID,
    fecha_aprobacion TIMESTAMPTZ,
    motivo_rechazo_cancelacion TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT fk_constancia_casa FOREIGN KEY (casa_id) REFERENCES condominio.casas (id),
    CONSTRAINT fk_constancia_firmante FOREIGN KEY (firmante_id) REFERENCES condominio.constancia_firmantes (id),
    CONSTRAINT uq_constancia_folio UNIQUE (folio),
    CONSTRAINT chk_constancia_costo CHECK (costo_expedicion >= 0)
);

CREATE INDEX IF NOT EXISTS idx_constancias_tenant_estatus_fecha
    ON condominio.constancias_no_adeudo (tenant_id, estatus, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_constancias_casa_estatus
    ON condominio.constancias_no_adeudo (tenant_id, casa_id, estatus);
