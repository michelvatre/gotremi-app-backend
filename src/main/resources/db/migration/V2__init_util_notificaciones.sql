-- ============================================================================
-- Migración Flyway: V2__init_util_notificaciones.sql
-- Descripción: Creación de tablas de notificaciones multi-tenant, lecturas y plantillas en esquema 'util'
-- ============================================================================

-- 1. Asegurar la existencia del esquema transversal util
CREATE SCHEMA IF NOT EXISTS util;

-- 2. Tabla util.notificaciones (Almacén central de mensajes directos y broadcast)
CREATE TABLE IF NOT EXISTS util.notificaciones (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    usuario_destino_id VARCHAR(100),
    email_destino VARCHAR(255),
    tipo VARCHAR(50) NOT NULL DEFAULT 'INFO',
    canal VARCHAR(50) NOT NULL DEFAULT 'WEBSOCKET',
    titulo VARCHAR(255) NOT NULL,
    contenido TEXT NOT NULL,
    metadatos_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    es_broadcast BOOLEAN NOT NULL DEFAULT FALSE,
    enviado_por VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_notif_canal CHECK (canal IN ('WEBSOCKET', 'EMAIL', 'TODOS')),
    CONSTRAINT chk_notif_tipo CHECK (LENGTH(tipo) > 0)
);

-- Comentarios descriptivos de util.notificaciones
COMMENT ON TABLE util.notificaciones IS 'Almacén centralizado de mensajes de notificación directos y masivos (broadcast) por tenant';
COMMENT ON COLUMN util.notificaciones.id IS 'Identificador único UUID de la notificación';
COMMENT ON COLUMN util.notificaciones.tenant_id IS 'Identificador del tenant/inquilino (client_id extraído del JWT de OAuth2)';
COMMENT ON COLUMN util.notificaciones.usuario_destino_id IS 'UUID (sub) del usuario receptor cuando es un mensaje unicast (1 a 1). Es NULL en mensajes broadcast';
COMMENT ON COLUMN util.notificaciones.email_destino IS 'Dirección de correo electrónico de destino para el canal EMAIL';
COMMENT ON COLUMN util.notificaciones.tipo IS 'Categoría funcional del mensaje (ej. INFO, ALERTA, URGENTE, CAMBIO_PRECIO, COBRO, SISTEMA)';
COMMENT ON COLUMN util.notificaciones.canal IS 'Canal de distribución seleccionado (WEBSOCKET, EMAIL, TODOS)';
COMMENT ON COLUMN util.notificaciones.titulo IS 'Título o encabezado breve de la notificación';
COMMENT ON COLUMN util.notificaciones.contenido IS 'Cuerpo completo o mensaje de texto de la notificación';
COMMENT ON COLUMN util.notificaciones.metadatos_json IS 'Metadatos adicionales en formato JSONB (ej. enlaces de acción, IDs de referencia, rutas)';
COMMENT ON COLUMN util.notificaciones.es_broadcast IS 'Bandera booleana: true indica que es para todos los usuarios del tenant, false indica envío directo';
COMMENT ON COLUMN util.notificaciones.enviado_por IS 'Nombre de usuario o UUID del emisor del mensaje (ej. username del JWT)';
COMMENT ON COLUMN util.notificaciones.created_at IS 'Fecha y hora exacta de emisión de la notificación en UTC';

-- 3. Tabla util.notificaciones_lecturas (Rastreo de lectura independiente por usuario)
CREATE TABLE IF NOT EXISTS util.notificaciones_lecturas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notificacion_id UUID NOT NULL REFERENCES util.notificaciones(id) ON DELETE CASCADE,
    tenant_id VARCHAR(100) NOT NULL,
    usuario_id VARCHAR(100) NOT NULL,
    leida_en TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    oculta_en TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_notif_usuario_lectura UNIQUE (notificacion_id, usuario_id)
);

-- Comentarios descriptivos de util.notificaciones_lecturas
COMMENT ON TABLE util.notificaciones_lecturas IS 'Registro individual de lectura y descarte de notificaciones por usuario (Ledger de recepción)';
COMMENT ON COLUMN util.notificaciones_lecturas.id IS 'Identificador único UUID del registro de lectura';
COMMENT ON COLUMN util.notificaciones_lecturas.notificacion_id IS 'Clave foránea a la notificación leída';
COMMENT ON COLUMN util.notificaciones_lecturas.tenant_id IS 'Identificador del tenant al que pertenece el usuario';
COMMENT ON COLUMN util.notificaciones_lecturas.usuario_id IS 'Identificador UUID (sub) del usuario que leyó o interactuó con la notificación';
COMMENT ON COLUMN util.notificaciones_lecturas.leida_en IS 'Fecha y hora en que el usuario marcó la notificación como leída';
COMMENT ON COLUMN util.notificaciones_lecturas.oculta_en IS 'Fecha y hora en que el usuario descartó u ocultó la notificación de su buzón';
COMMENT ON COLUMN util.notificaciones_lecturas.created_at IS 'Timestamp de creación del registro';

-- 4. Índices de optimización para buzón y consultas de alto rendimiento
CREATE INDEX IF NOT EXISTS idx_notif_tenant_broadcast ON util.notificaciones (tenant_id, es_broadcast, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notif_tenant_usuario ON util.notificaciones (tenant_id, usuario_destino_id, created_at DESC) WHERE usuario_destino_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_notif_lecturas_user ON util.notificaciones_lecturas (usuario_id, tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_lecturas_notif ON util.notificaciones_lecturas (notificacion_id);

