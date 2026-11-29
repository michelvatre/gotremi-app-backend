-- ============================================================================
-- Migración Flyway: V3__init_condominio_modulo.sql
-- Descripción: Creación de tablas, constraints e índices del módulo de Condominios
--              (Casas, Macro/Micro Agua, Morosidad, Mercado Pago, Saldos, Accesos,
--               Amenidades y Egresos de Caja) en esquema 'condominio'.
-- ============================================================================

-- 1. Asegurar la existencia del esquema de negocio condominio
CREATE SCHEMA IF NOT EXISTS condominio;

-- ============================================================================
-- 1. MÓDULO DE CASAS Y GOBERNANZA DE RESIDENTES
-- ============================================================================

-- 1.1. Casas / Departamentos / Unidades Residenciales
CREATE TABLE IF NOT EXISTS condominio.casas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    numero_identificador VARCHAR(50) NOT NULL,
    calle_manzana VARCHAR(100),
    tipo_unidad VARCHAR(30) NOT NULL DEFAULT 'CASA',
    metros_cuadrados NUMERIC(10,2) DEFAULT 0.00,
    cuota_mantenimiento_base NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    numero_medidor_agua VARCHAR(50),
    saldo_a_favor NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    total_adeudo NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    estatus VARCHAR(20) NOT NULL DEFAULT 'ACTIVA',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_casas_tenant_numero UNIQUE (tenant_id, numero_identificador),
    CONSTRAINT chk_casas_saldos CHECK (saldo_a_favor >= 0 AND total_adeudo >= 0),
    CONSTRAINT chk_casas_estatus CHECK (estatus IN ('ACTIVA', 'INACTIVA', 'EN_CONSTRUCCION', 'SUSPENDIDA'))
);

COMMENT ON TABLE condominio.casas IS 'Catálogo maestro de unidades residenciales (casas, lotes o departamentos) por tenant';
COMMENT ON COLUMN condominio.casas.saldo_a_favor IS 'Bolsa de saldo prepagado disponible para cobros automáticos';
COMMENT ON COLUMN condominio.casas.total_adeudo IS 'Suma total de cargos pendientes vencidos o por vencer';

-- 1.2. Vinculación Usuario-Casa y Workflow de Aprobación Dual
CREATE TABLE IF NOT EXISTS condominio.usuario_casas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    usuario_id UUID NOT NULL, -- UUID lógico claim sub del JWT
    casa_id UUID NOT NULL REFERENCES condominio.casas(id) ON DELETE CASCADE,
    tipo_relacion VARCHAR(30) NOT NULL DEFAULT 'PROPIETARIO',
    es_propietario_principal BOOLEAN NOT NULL DEFAULT FALSE,
    estatus_aprobacion VARCHAR(30) NOT NULL DEFAULT 'PENDIENTE',
    documento_acreditacion_url TEXT,
    aprobado_por_usuario_id UUID,
    fecha_aprobacion TIMESTAMPTZ,
    motivo_rechazo TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_usuario_casa UNIQUE (tenant_id, usuario_id, casa_id),
    CONSTRAINT chk_usuario_casa_relacion CHECK (tipo_relacion IN ('PROPIETARIO', 'COPROPIETARIO', 'INQUILINO', 'FAMILIAR', 'ARRENDATARIO')),
    CONSTRAINT chk_usuario_casa_aprobacion CHECK (estatus_aprobacion IN ('PENDIENTE', 'APROBADO_DUENO', 'APROBADO_ADMIN', 'RECHAZADO', 'REVOCADO'))
);

COMMENT ON TABLE condominio.usuario_casas IS 'Relación entre usuarios y casas con gobernanza de aprobación por dueño o administración';

-- ============================================================================
-- 2. MÓDULO DE AGUA: MACRO-MEDIDOR Y MEDIDORES INDIVIDUALES
-- ============================================================================

-- 2.1. Tarifas y Reglas de Agua por Condominio
CREATE TABLE IF NOT EXISTS condominio.tarifas_agua_config (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    nombre_tarifa VARCHAR(100) NOT NULL,
    precio_m3_base NUMERIC(10,2) NOT NULL DEFAULT 15.00,
    cuota_fija_mantenimiento NUMERIC(10,2) NOT NULL DEFAULT 0.00,
    precio_m3_excedente NUMERIC(10,2) DEFAULT 0.00,
    limite_m3_base NUMERIC(10,2) DEFAULT 20.00,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID
);

-- 2.2. Lecturas del Macro-Medidor General del Condominio
CREATE TABLE IF NOT EXISTS condominio.macro_medidores_lecturas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    periodo_anio INT NOT NULL,
    periodo_mes INT NOT NULL,
    fecha_lectura DATE NOT NULL,
    lectura_anterior_m3 NUMERIC(12,2) NOT NULL,
    lectura_actual_m3 NUMERIC(12,2) NOT NULL,
    consumo_total_m3 NUMERIC(12,2) NOT NULL,
    monto_recibo_oficial NUMERIC(12,2) NOT NULL,
    costo_promedio_m3 NUMERIC(10,4) NOT NULL,
    foto_macro_medidor_url TEXT NOT NULL,
    foto_recibo_oficial_url TEXT,
    suma_consumo_casas_m3 NUMERIC(12,2) DEFAULT 0.00,
    diferencia_m3_fuga NUMERIC(12,2) DEFAULT 0.00,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_macro_medidor_periodo UNIQUE (tenant_id, periodo_anio, periodo_mes),
    CONSTRAINT chk_macro_consumo CHECK (consumo_total_m3 >= 0 AND monto_recibo_oficial >= 0)
);

COMMENT ON TABLE condominio.macro_medidores_lecturas IS 'Registro del macro-medidor central del condominio y costo oficial facturado por el organismo de agua';

-- 2.3. Lecturas de Medidores Individuales por Casa
CREATE TABLE IF NOT EXISTS condominio.lecturas_agua (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    casa_id UUID NOT NULL REFERENCES condominio.casas(id) ON DELETE CASCADE,
    macro_lectura_id UUID REFERENCES condominio.macro_medidores_lecturas(id) ON DELETE SET NULL,
    tarifa_id UUID REFERENCES condominio.tarifas_agua_config(id),
    periodo_anio INT NOT NULL,
    periodo_mes INT NOT NULL,
    fecha_lectura DATE NOT NULL,
    lectura_anterior_m3 NUMERIC(10,2) NOT NULL,
    lectura_actual_m3 NUMERIC(10,2) NOT NULL,
    consumo_m3 NUMERIC(10,2) NOT NULL,
    subtotal_consumo NUMERIC(12,2) NOT NULL,
    cuota_fija NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    monto_total NUMERIC(12,2) NOT NULL,
    foto_medidor_url TEXT NOT NULL,
    recibo_pdf_url TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_lectura_casa_periodo UNIQUE (tenant_id, casa_id, periodo_anio, periodo_mes),
    CONSTRAINT chk_lectura_agua_monto CHECK (monto_total >= 0)
);

-- ============================================================================
-- 3. MÓDULO DE MOROSIDAD, RECARGOS Y PASARELA MERCADO PAGO
-- ============================================================================

-- 3.1. Reglas de Morosidad y Recargos Automáticos
CREATE TABLE IF NOT EXISTS condominio.reglas_morosidad (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    casa_id UUID REFERENCES condominio.casas(id) ON DELETE CASCADE,
    porcentaje_recargo_mensual NUMERIC(5,2) NOT NULL DEFAULT 5.00,
    monto_fijo_recargo NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    dias_gracia INT NOT NULL DEFAULT 10,
    tipo_calculo VARCHAR(30) NOT NULL DEFAULT 'PORCENTAJE_SALDO',
    aplica_recargo_automatico BOOLEAN NOT NULL DEFAULT TRUE,
    motivo_personalizacion TEXT,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_regla_morosidad_tenant_casa UNIQUE (tenant_id, casa_id)
);

-- 3.2. Configuración Multi-Tenant de Pasarelas de Pago (Mercado Pago por Tenant)
CREATE TABLE IF NOT EXISTS condominio.pasarelas_pago_config (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    proveedor VARCHAR(30) NOT NULL DEFAULT 'MERCADO_PAGO',
    public_key VARCHAR(255) NOT NULL,
    access_token VARCHAR(255) NOT NULL,
    webhook_secret VARCHAR(255),
    moneda VARCHAR(3) NOT NULL DEFAULT 'MXN',
    modo_pruebas BOOLEAN NOT NULL DEFAULT TRUE,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_pasarela_tenant_proveedor UNIQUE (tenant_id, proveedor),
    CONSTRAINT chk_pasarela_proveedor CHECK (proveedor IN ('MERCADO_PAGO', 'STRIPE', 'OPENPAY'))
);

COMMENT ON TABLE condominio.pasarelas_pago_config IS 'Credenciales y configuración de pasarela de pago (Mercado Pago) aislada por cada condominio/tenant';

-- ============================================================================
-- 4. CUENTAS POR COBRAR (CARGOS), PAGOS Y SALDO A FAVOR
-- ============================================================================

-- 4.1. Cargos y Cuentas por Cobrar por Casa
CREATE TABLE IF NOT EXISTS condominio.cargos_casa (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    casa_id UUID NOT NULL REFERENCES condominio.casas(id) ON DELETE CASCADE,
    tipo_cargo VARCHAR(40) NOT NULL,
    id_referencia UUID,
    concepto VARCHAR(255) NOT NULL,
    periodo_anio INT,
    periodo_mes INT,
    monto_original NUMERIC(12,2) NOT NULL,
    monto_recargo NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    monto_descuento NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    monto_total NUMERIC(12,2) NOT NULL,
    monto_pagado NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    monto_pendiente NUMERIC(12,2) NOT NULL,
    fecha_emision DATE NOT NULL DEFAULT CURRENT_DATE,
    fecha_vencimiento DATE NOT NULL,
    estatus VARCHAR(30) NOT NULL DEFAULT 'PENDIENTE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT chk_cargos_montos CHECK (monto_total >= 0 AND monto_pagado >= 0 AND monto_pendiente >= 0),
    CONSTRAINT chk_cargos_tipo CHECK (tipo_cargo IN ('MTTO_MENSUAL', 'MTTO_ANUAL', 'AGUA', 'MULTA', 'RECARGO_MORA', 'CUOTA_EXTRAORDINARIA', 'SOLICITUD_TAG', 'RESERVA_AMENIDAD')),
    CONSTRAINT chk_cargos_estatus CHECK (estatus IN ('PENDIENTE', 'PAGADO_PARCIAL', 'PAGADO', 'VENCIDO', 'CANCELADO'))
);

-- 4.2. Registro de Transacciones de Pago (Mercado Pago / Transferencia / Efectivo)
CREATE TABLE IF NOT EXISTS condominio.pagos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    casa_id UUID NOT NULL REFERENCES condominio.casas(id) ON DELETE CASCADE,
    usuario_paga_id UUID NOT NULL,
    folio_transaccion VARCHAR(60) NOT NULL,
    metodo_pago VARCHAR(30) NOT NULL,
    tipo_operacion VARCHAR(30) NOT NULL DEFAULT 'PAGO_CARGOS',
    preference_id_pasarela VARCHAR(100),
    transaccion_pasarela_id VARCHAR(100),
    init_point_url TEXT,
    banco_origen VARCHAR(100),
    cuenta_bancaria_destino VARCHAR(100),
    clave_rastreo_spei VARCHAR(100),
    referencia_bancaria VARCHAR(100),
    fecha_operacion TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    monto_total NUMERIC(12,2) NOT NULL,
    comprobante_url TEXT,
    recibo_pdf_url TEXT,
    estatus_pago VARCHAR(30) NOT NULL DEFAULT 'INICIADO',
    conciliado_por_usuario_id UUID,
    fecha_conciliacion TIMESTAMPTZ,
    motivo_rechazo TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_pago_tenant_folio UNIQUE (tenant_id, folio_transaccion),
    CONSTRAINT chk_pago_monto CHECK (monto_total > 0),
    CONSTRAINT chk_pago_metodo CHECK (metodo_pago IN ('MERCADO_PAGO', 'TRANSFERENCIA_SPEI', 'DEPOSITO_VENTANILLA', 'TARJETA_STRIPE', 'EFECTIVO_ADMIN', 'SALDO_A_FAVOR')),
    CONSTRAINT chk_pago_tipo_operacion CHECK (tipo_operacion IN ('PAGO_CARGOS', 'RECARGA_SALDO_A_FAVOR')),
    CONSTRAINT chk_pago_estatus CHECK (estatus_pago IN ('INICIADO', 'PENDIENTE_CONCILIACION', 'APROBADO', 'RECHAZADO', 'CANCELADO'))
);

-- 4.3. Desglose de Aplicación de Pagos a Cargos (Amortización)
CREATE TABLE IF NOT EXISTS condominio.pago_detalles_cargo (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    pago_id UUID NOT NULL REFERENCES condominio.pagos(id) ON DELETE CASCADE,
    cargo_casa_id UUID NOT NULL REFERENCES condominio.cargos_casa(id) ON DELETE CASCADE,
    monto_aplicado NUMERIC(12,2) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_pago_detalle_monto CHECK (monto_aplicado > 0)
);

-- 4.4. Historial de Bolsa / Movimientos de Saldo a Favor por Casa
CREATE TABLE IF NOT EXISTS condominio.saldo_casa_movimientos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    casa_id UUID NOT NULL REFERENCES condominio.casas(id) ON DELETE CASCADE,
    tipo_movimiento VARCHAR(10) NOT NULL,
    monto NUMERIC(12,2) NOT NULL,
    saldo_anterior NUMERIC(12,2) NOT NULL,
    saldo_nuevo NUMERIC(12,2) NOT NULL,
    motivo VARCHAR(255) NOT NULL,
    pago_id UUID REFERENCES condominio.pagos(id) ON DELETE SET NULL,
    cargo_casa_id UUID REFERENCES condominio.cargos_casa(id) ON DELETE SET NULL,
    fecha_movimiento TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    CONSTRAINT chk_saldo_mov_tipo CHECK (tipo_movimiento IN ('ABONO', 'CARGO')),
    CONSTRAINT chk_saldo_mov_montos CHECK (monto > 0 AND saldo_anterior >= 0 AND saldo_nuevo >= 0)
);

COMMENT ON TABLE condominio.saldo_casa_movimientos IS 'Ledger transparente de movimientos de saldo a favor / prepago por casa';

-- 4.5. Flujo Financiero de Caja (Ingresos y Gastos/Egresos del Condominio)
CREATE TABLE IF NOT EXISTS condominio.movimientos_caja_condominio (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    tipo_movimiento VARCHAR(10) NOT NULL,
    categoria VARCHAR(50) NOT NULL,
    concepto VARCHAR(255) NOT NULL,
    monto NUMERIC(12,2) NOT NULL,
    fecha_movimiento TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    pago_id UUID REFERENCES condominio.pagos(id) ON DELETE SET NULL,
    proveedor_nombre VARCHAR(150),
    factura_folio VARCHAR(100),
    factura_xml_url TEXT,
    factura_pdf_url TEXT,
    usuario_registro_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT chk_movimiento_monto CHECK (monto > 0),
    CONSTRAINT chk_movimiento_tipo CHECK (tipo_movimiento IN ('INGRESO', 'EGRESO'))
);

-- ============================================================================
-- 5. ACCESOS, SOLICITUDES, MULTAS, AMENIDADES Y DOCUMENTOS
-- ============================================================================

-- 5.1. Dispositivos de Acceso por Casa (Tags RFID y Controles Vehiculares)
CREATE TABLE IF NOT EXISTS condominio.accesos_dispositivos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    casa_id UUID NOT NULL REFERENCES condominio.casas(id) ON DELETE CASCADE,
    tipo_dispositivo VARCHAR(30) NOT NULL,
    numero_serie_codigo VARCHAR(100) NOT NULL,
    descripcion_asignacion VARCHAR(255),
    estatus VARCHAR(20) NOT NULL DEFAULT 'ACTIVO',
    fecha_emision DATE NOT NULL DEFAULT CURRENT_DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_dispositivo_codigo UNIQUE (tenant_id, numero_serie_codigo),
    CONSTRAINT chk_disp_tipo CHECK (tipo_dispositivo IN ('TAG_RFID_PEATONAL', 'TAG_RFID_VEHICULAR', 'CONTROL_REMOTO_PORTON', 'TARJETA_NFC')),
    CONSTRAINT chk_disp_estatus CHECK (estatus IN ('ACTIVO', 'SUSPENDIDO_POR_ADEUDO', 'PERDIDO', 'CANCELADO'))
);

-- 5.2. Solicitudes de Compra de Nuevos Tags / Controles
CREATE TABLE IF NOT EXISTS condominio.solicitudes_dispositivos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    casa_id UUID NOT NULL REFERENCES condominio.casas(id) ON DELETE CASCADE,
    usuario_solicitante_id UUID NOT NULL,
    tipo_dispositivo VARCHAR(30) NOT NULL,
    cantidad INT NOT NULL DEFAULT 1,
    costo_unitario NUMERIC(10,2) NOT NULL,
    monto_total NUMERIC(12,2) NOT NULL,
    motivo TEXT,
    estatus VARCHAR(30) NOT NULL DEFAULT 'SOLICITADO',
    cargo_casa_id UUID REFERENCES condominio.cargos_casa(id) ON DELETE SET NULL,
    aprobado_por_usuario_id UUID,
    fecha_aprobacion TIMESTAMPTZ,
    fecha_entrega TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT chk_solicitud_disp_estatus CHECK (estatus IN ('SOLICITADO', 'APROBADO_PARA_PAGO', 'PAGADO', 'ENTREGADO', 'RECHAZADO', 'CANCELADO'))
);

-- 5.3. Multas y Sanciones por Casa
CREATE TABLE IF NOT EXISTS condominio.multas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    casa_id UUID NOT NULL REFERENCES condominio.casas(id) ON DELETE CASCADE,
    categoria_multa VARCHAR(50) NOT NULL,
    motivo TEXT NOT NULL,
    monto NUMERIC(12,2) NOT NULL,
    fecha_incidencia TIMESTAMPTZ NOT NULL,
    evidencia_imagen_url TEXT NOT NULL,
    evidencia_documento_url TEXT,
    cargo_casa_id UUID REFERENCES condominio.cargos_casa(id) ON DELETE SET NULL,
    estatus VARCHAR(30) NOT NULL DEFAULT 'PENDIENTE_PAGO',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT chk_multa_estatus CHECK (estatus IN ('PENDIENTE_PAGO', 'PAGADO', 'ANULADO_ACUERDO'))
);

-- 5.4. Amenidades y Áreas Comunes
CREATE TABLE IF NOT EXISTS condominio.amenidades (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    descripcion TEXT,
    costo_reserva NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    deposito_garantia NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    capacidad_maxima_personas INT,
    reglamento_pdf_url TEXT,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID
);

-- 5.5. Reservaciones de Amenidades
CREATE TABLE IF NOT EXISTS condominio.reservas_amenidad (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    amenidad_id UUID NOT NULL REFERENCES condominio.amenidades(id) ON DELETE CASCADE,
    casa_id UUID NOT NULL REFERENCES condominio.casas(id) ON DELETE CASCADE,
    usuario_solicitante_id UUID NOT NULL,
    fecha_evento DATE NOT NULL,
    hora_inicio TIME NOT NULL,
    hora_fin TIME NOT NULL,
    motivo_evento VARCHAR(255),
    costo_reserva NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    deposito_garantia NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    monto_total NUMERIC(12,2) NOT NULL,
    cargo_casa_id UUID REFERENCES condominio.cargos_casa(id) ON DELETE SET NULL,
    estatus VARCHAR(30) NOT NULL DEFAULT 'PENDIENTE_APROBACION',
    aprobado_por_usuario_id UUID,
    fecha_aprobacion TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID,
    CONSTRAINT uq_amenidad_fecha_horario UNIQUE (tenant_id, amenidad_id, fecha_evento, hora_inicio, hora_fin),
    CONSTRAINT chk_reserva_estatus CHECK (estatus IN ('PENDIENTE_APROBACION', 'APROBADA', 'PAGADA', 'CONFIRMADA', 'RECHAZADA', 'CANCELADA'))
);

-- 5.6. Repositorio de Documentos del Condominio
CREATE TABLE IF NOT EXISTS condominio.documentos_condominio (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    titulo VARCHAR(150) NOT NULL,
    categoria VARCHAR(50) NOT NULL,
    descripcion TEXT,
    archivo_url TEXT NOT NULL,
    es_publico_residentes BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    updated_by UUID
);

-- ============================================================================
-- 6. ÍNDICES DE ALTO RENDIMIENTO (OPTIMIZACIÓN POSTGRESQL)
-- ============================================================================

CREATE INDEX IF NOT EXISTS idx_casas_tenant ON condominio.casas (tenant_id);
CREATE INDEX IF NOT EXISTS idx_usuario_casas_user ON condominio.usuario_casas (tenant_id, usuario_id);
CREATE INDEX IF NOT EXISTS idx_usuario_casas_casa ON condominio.usuario_casas (casa_id, estatus_aprobacion);
CREATE INDEX IF NOT EXISTS idx_cargos_casa_status ON condominio.cargos_casa (casa_id, estatus, fecha_vencimiento);
CREATE INDEX IF NOT EXISTS idx_cargos_casa_tenant_periodo ON condominio.cargos_casa (tenant_id, periodo_anio, periodo_mes);
CREATE INDEX IF NOT EXISTS idx_pagos_casa ON condominio.pagos (casa_id, estatus_pago);
CREATE INDEX IF NOT EXISTS idx_pagos_tenant_fecha ON condominio.pagos (tenant_id, fecha_operacion DESC);
CREATE INDEX IF NOT EXISTS idx_pagos_pasarela_pref ON condominio.pagos (tenant_id, preference_id_pasarela);
CREATE INDEX IF NOT EXISTS idx_saldo_mov_casa ON condominio.saldo_casa_movimientos (casa_id, fecha_movimiento DESC);
CREATE INDEX IF NOT EXISTS idx_lecturas_agua_periodo ON condominio.lecturas_agua (tenant_id, periodo_anio, periodo_mes);
CREATE INDEX IF NOT EXISTS idx_movimientos_caja_tenant_fecha ON condominio.movimientos_caja_condominio (tenant_id, fecha_movimiento DESC);
CREATE INDEX IF NOT EXISTS idx_accesos_disp_casa ON condominio.accesos_dispositivos (casa_id, estatus);
CREATE INDEX IF NOT EXISTS idx_multas_casa_estatus ON condominio.multas (casa_id, estatus);
CREATE INDEX IF NOT EXISTS idx_reservas_amenidad_fecha ON condominio.reservas_amenidad (tenant_id, fecha_evento);
