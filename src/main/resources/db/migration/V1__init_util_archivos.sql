-- ============================================================================
-- Migración Flyway: V1__init_util_archivos.sql
-- Descripción: Creación del esquema 'util', tabla 'archivos' y 'bitacora_auditoria'
-- ============================================================================

-- 1. Creación del esquema util (idempotente)
CREATE SCHEMA IF NOT EXISTS util;
COMMENT ON SCHEMA util IS 'Esquema transversal para servicios y componentes de soporte y utilería';

-- 2. Tabla util.archivos (Metadatos de almacenamiento Cloudflare R2 / S3)
CREATE TABLE IF NOT EXISTS util.archivos (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    modulo VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    nombre_original VARCHAR(255) NOT NULL,
    storage_key VARCHAR(500) NOT NULL,
    bucket_name VARCHAR(100) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    extension VARCHAR(20) NOT NULL,
    tamanio_bytes BIGINT NOT NULL,
    checksum_sha256 VARCHAR(64),
    es_publico BOOLEAN NOT NULL DEFAULT FALSE,
    url_publica VARCHAR(1000),
    eliminado BOOLEAN NOT NULL DEFAULT FALSE,
    creado_por VARCHAR(100) NOT NULL,
    actualizado_por VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_archivos_tamanio CHECK (tamanio_bytes >= 0)
);

-- Comentarios detallados para util.archivos
COMMENT ON TABLE util.archivos IS 'Registro centralizado de metadatos, ubicación en R2 y auditoría de archivos adjuntos';
COMMENT ON COLUMN util.archivos.id IS 'Identificador único universal (UUID v4) del archivo en el sistema';
COMMENT ON COLUMN util.archivos.tenant_id IS 'Identificador del tenant/inquilino propietario del recurso (multitenant)';
COMMENT ON COLUMN util.archivos.modulo IS 'Categoría funcional del archivo (ej. IMAGEN, DOCUMENTO, AVATAR, FISCAL)';
COMMENT ON COLUMN util.archivos.nombre_original IS 'Nombre original que tenía el archivo al momento de ser cargado por el cliente';
COMMENT ON COLUMN util.archivos.storage_key IS 'Ruta o clave única completa de almacenamiento dentro del bucket de Cloudflare R2';
COMMENT ON COLUMN util.archivos.bucket_name IS 'Nombre del bucket de R2 donde se encuentra almacenado físicamente el objeto';
COMMENT ON COLUMN util.archivos.mime_type IS 'Tipo MIME verificado mediante inspección de Magic Bytes (ej. image/png, application/pdf)';
COMMENT ON COLUMN util.archivos.extension IS 'Extensión normalizada y validada del archivo (ej. png, pdf, jpg)';
COMMENT ON COLUMN util.archivos.tamanio_bytes IS 'Peso exacto del archivo expresado en bytes';
COMMENT ON COLUMN util.archivos.checksum_sha256 IS 'Hash criptográfico SHA-256 para validación de integridad y deduplicación';
COMMENT ON COLUMN util.archivos.es_publico IS 'Indica si el archivo cuenta con acceso público directo (true) o requiere URL prefirmada (false)';
COMMENT ON COLUMN util.archivos.url_publica IS 'URL de acceso público directo a través del CDN o subdominio de Cloudflare R2';
COMMENT ON COLUMN util.archivos.eliminado IS 'Bandera de borrado lógico (soft delete) para trazabilidad e historial';
COMMENT ON COLUMN util.archivos.creado_por IS 'UUID o identificador del usuario extraído del JWT de oauth.usuarios que subió el archivo';
COMMENT ON COLUMN util.archivos.actualizado_por IS 'UUID o identificador del último usuario que modificó o reemplazó el archivo';
COMMENT ON COLUMN util.archivos.created_at IS 'Fecha y hora exacta de creación del registro con zona horaria UTC';
COMMENT ON COLUMN util.archivos.updated_at IS 'Fecha y hora de la última modificación con zona horaria UTC';

-- Índices de búsqueda y optimización
CREATE INDEX IF NOT EXISTS idx_archivos_tenant_modulo ON util.archivos (tenant_id, modulo);
CREATE INDEX IF NOT EXISTS idx_archivos_storage_key ON util.archivos (storage_key);
CREATE INDEX IF NOT EXISTS idx_archivos_creado_por ON util.archivos (creado_por);
CREATE INDEX IF NOT EXISTS idx_archivos_eliminado ON util.archivos (eliminado) WHERE eliminado = FALSE;

-- 3. Tabla util.bitacora_auditoria (Auditoría transversal y eventos de negocio)
CREATE TABLE IF NOT EXISTS util.bitacora_auditoria (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(100) NOT NULL,
    modulo VARCHAR(50) NOT NULL,
    accion VARCHAR(50) NOT NULL,
    recurso_id VARCHAR(100),
    usuario VARCHAR(100) NOT NULL,
    ip_origen VARCHAR(45),
    detalles_json JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Comentarios detallados para util.bitacora_auditoria
COMMENT ON TABLE util.bitacora_auditoria IS 'Bitácora transversal de eventos de auditoría y operaciones críticas del sistema';
COMMENT ON COLUMN util.bitacora_auditoria.id IS 'Identificador único UUID de la entrada de auditoría';
COMMENT ON COLUMN util.bitacora_auditoria.tenant_id IS 'Identificador del tenant donde ocurrió el evento';
COMMENT ON COLUMN util.bitacora_auditoria.modulo IS 'Módulo origen del evento (ej. FILES, SECURITY, ORDERS)';
COMMENT ON COLUMN util.bitacora_auditoria.accion IS 'Acción ejecutada (ej. UPLOAD, DELETE, UPDATE, DOWNLOAD_PRESIGNED)';
COMMENT ON COLUMN util.bitacora_auditoria.recurso_id IS 'Identificador del recurso afectado (ej. UUID del archivo)';
COMMENT ON COLUMN util.bitacora_auditoria.usuario IS 'UUID o identificador del usuario que ejecutó la acción';
COMMENT ON COLUMN util.bitacora_auditoria.ip_origen IS 'Dirección IP de origen desde donde se recibió la solicitud';
COMMENT ON COLUMN util.bitacora_auditoria.detalles_json IS 'Metadatos complementarios estructurados en formato JSONB';
COMMENT ON COLUMN util.bitacora_auditoria.created_at IS 'Timestamp de ocurrencia del evento';

-- Índices de bitácora
CREATE INDEX IF NOT EXISTS idx_auditoria_tenant_modulo ON util.bitacora_auditoria (tenant_id, modulo);
CREATE INDEX IF NOT EXISTS idx_auditoria_usuario ON util.bitacora_auditoria (usuario);
CREATE INDEX IF NOT EXISTS idx_auditoria_created_at ON util.bitacora_auditoria (created_at DESC);
