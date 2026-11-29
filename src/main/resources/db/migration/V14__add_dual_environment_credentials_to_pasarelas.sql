-- ============================================================================
-- Migración Flyway: V14__add_dual_environment_credentials_to_pasarelas.sql
-- Descripción: Soporte dual de credenciales Sandbox y Producción para pasarelas
--              de pago, permitiendo alternar de entorno sin reingresar claves.
-- ============================================================================

-- 1. Agregar columnas para credenciales de Sandbox (pruebas)
ALTER TABLE condominio.pasarelas_pago_config
    ADD COLUMN IF NOT EXISTS sandbox_public_key VARCHAR(500),
    ADD COLUMN IF NOT EXISTS sandbox_access_token VARCHAR(500),
    ADD COLUMN IF NOT EXISTS sandbox_webhook_secret VARCHAR(500);

-- 2. Agregar columnas para credenciales de Producción
ALTER TABLE condominio.pasarelas_pago_config
    ADD COLUMN IF NOT EXISTS prod_public_key VARCHAR(500),
    ADD COLUMN IF NOT EXISTS prod_access_token VARCHAR(500),
    ADD COLUMN IF NOT EXISTS prod_webhook_secret VARCHAR(500);

-- 3. Backfill seguro: migrar credenciales existentes al ambiente correspondiente
UPDATE condominio.pasarelas_pago_config
SET sandbox_public_key = public_key,
    sandbox_access_token = access_token,
    sandbox_webhook_secret = webhook_secret
WHERE modo_pruebas = TRUE 
  AND (sandbox_access_token IS NULL OR sandbox_access_token = '');

UPDATE condominio.pasarelas_pago_config
SET prod_public_key = public_key,
    prod_access_token = access_token,
    prod_webhook_secret = webhook_secret
WHERE modo_pruebas = FALSE 
  AND (prod_access_token IS NULL OR prod_access_token = '');

-- 4. Relajar restricción NOT NULL de columnas legacy para admitir el nuevo esquema dual
ALTER TABLE condominio.pasarelas_pago_config
    ALTER COLUMN public_key DROP NOT NULL,
    ALTER COLUMN access_token DROP NOT NULL;

-- 5. Documentación de columnas en catálogo de PostgreSQL
COMMENT ON COLUMN condominio.pasarelas_pago_config.sandbox_public_key IS 'Clave pública de pruebas (Sandbox) de la pasarela';
COMMENT ON COLUMN condominio.pasarelas_pago_config.sandbox_access_token IS 'Token privado de pruebas (Sandbox) cifrado con AES-256-GCM';
COMMENT ON COLUMN condominio.pasarelas_pago_config.sandbox_webhook_secret IS 'Secreto de webhook Sandbox cifrado con AES-256-GCM';
COMMENT ON COLUMN condominio.pasarelas_pago_config.prod_public_key IS 'Clave pública de producción de la pasarela';
COMMENT ON COLUMN condominio.pasarelas_pago_config.prod_access_token IS 'Token privado de producción cifrado con AES-256-GCM';
COMMENT ON COLUMN condominio.pasarelas_pago_config.prod_webhook_secret IS 'Secreto de webhook de producción cifrado con AES-256-GCM';
