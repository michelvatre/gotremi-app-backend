-- Inventario y Kardex de Dispositivos de Acceso por Condominio (Módulo 4.1)

CREATE TABLE IF NOT EXISTS condominio.inventario_dispositivos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    tipo_dispositivo VARCHAR(30) NOT NULL CHECK (tipo_dispositivo IN (
        'TAG_RFID_PEATONAL',
        'TAG_RFID_VEHICULAR',
        'CONTROL_REMOTO_PORTON',
        'TARJETA_NFC'
    )),
    stock_fisico INTEGER NOT NULL DEFAULT 0 CHECK (stock_fisico >= 0),
    stock_reservado INTEGER NOT NULL DEFAULT 0 CHECK (stock_reservado >= 0),
    stock_minimo_alerta INTEGER NOT NULL DEFAULT 3 CHECK (stock_minimo_alerta >= 0),
    controlar_stock BOOLEAN NOT NULL DEFAULT TRUE,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    notas TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_inventario_disp_tenant_tipo UNIQUE (tenant_id, tipo_dispositivo),
    CONSTRAINT chk_inventario_disp_reserva CHECK (stock_reservado <= stock_fisico)
);

CREATE INDEX IF NOT EXISTS idx_inventario_disp_tenant
    ON condominio.inventario_dispositivos (tenant_id);

CREATE TABLE IF NOT EXISTS condominio.inventario_dispositivos_movimientos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    inventario_id UUID NOT NULL REFERENCES condominio.inventario_dispositivos(id) ON DELETE CASCADE,
    tipo_dispositivo VARCHAR(30) NOT NULL CHECK (tipo_dispositivo IN (
        'TAG_RFID_PEATONAL',
        'TAG_RFID_VEHICULAR',
        'CONTROL_REMOTO_PORTON',
        'TARJETA_NFC'
    )),
    tipo_movimiento VARCHAR(30) NOT NULL CHECK (tipo_movimiento IN (
        'ENTRADA_COMPRA',
        'AJUSTE_POSITIVO',
        'AJUSTE_NEGATIVO',
        'RESERVA_SOLICITUD',
        'LIBERACION_RESERVA',
        'SALIDA_ENTREGA',
        'SALIDA_ASIGNACION_DIRECTA',
        'DEVOLUCION_STOCK'
    )),
    cantidad INTEGER NOT NULL CHECK (cantidad > 0),
    stock_fisico_anterior INTEGER NOT NULL,
    stock_fisico_nuevo INTEGER NOT NULL,
    stock_reservado_anterior INTEGER NOT NULL,
    stock_reservado_nuevo INTEGER NOT NULL,
    solicitud_id UUID,
    dispositivo_id UUID,
    motivo TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by UUID
);

CREATE INDEX IF NOT EXISTS idx_inv_disp_mov_tenant_inv
    ON condominio.inventario_dispositivos_movimientos (tenant_id, inventario_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_inv_disp_mov_tenant_tipo
    ON condominio.inventario_dispositivos_movimientos (tenant_id, tipo_dispositivo, created_at DESC);
