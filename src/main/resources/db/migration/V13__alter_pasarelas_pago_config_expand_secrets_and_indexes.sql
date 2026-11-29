-- ============================================================================
-- Migración Flyway: V13__alter_pasarelas_pago_config_expand_secrets_and_indexes.sql
-- Descripción: Ampliación de columnas de credenciales para admitir cifrado AES-256-GCM,
--              adición del campo es_predeterminada con índice único parcial por tenant,
--              e índices optimizados para el ciclo de vida de pasarelas de pago.
-- ============================================================================

-- 1. Ampliar longitud de columnas de credenciales a VARCHAR(500) para texto cifrado Base64 + IV
ALTER TABLE condominio.pasarelas_pago_config
    ALTER COLUMN public_key TYPE VARCHAR(500),
    ALTER COLUMN access_token TYPE VARCHAR(500),
    ALTER COLUMN webhook_secret TYPE VARCHAR(500);

-- 2. Agregar columna es_predeterminada para indicar la pasarela principal del condominio
ALTER TABLE condominio.pasarelas_pago_config
    ADD COLUMN IF NOT EXISTS es_predeterminada BOOLEAN NOT NULL DEFAULT FALSE;

-- 3. Garantizar en PostgreSQL que solo UNA pasarela por tenant sea predeterminada (Índice Único Parcial)
CREATE UNIQUE INDEX IF NOT EXISTS uq_pasarela_tenant_predeterminada 
    ON condominio.pasarelas_pago_config (tenant_id) 
    WHERE es_predeterminada = TRUE;

-- 4. Índice para búsquedas rápidas de pasarelas activas por condominio
CREATE INDEX IF NOT EXISTS idx_pasarelas_pago_tenant_activo 
    ON condominio.pasarelas_pago_config(tenant_id, activo);

-- 5. Comentarios de documentación en esquema de base de datos
COMMENT ON COLUMN condominio.pasarelas_pago_config.access_token IS 'Token de acceso privado de la pasarela, cifrado en reposo con AES-256-GCM';
COMMENT ON COLUMN condominio.pasarelas_pago_config.webhook_secret IS 'Secreto de firma de webhook, cifrado en reposo con AES-256-GCM';
COMMENT ON COLUMN condominio.pasarelas_pago_config.es_predeterminada IS 'Bandera de pasarela predeterminada para cobros en línea (única por tenant)';
