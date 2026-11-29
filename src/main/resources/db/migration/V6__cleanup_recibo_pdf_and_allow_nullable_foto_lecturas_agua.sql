-- ============================================================================
-- Migración V6: Limpieza de recibo_pdf_url y soporte para purga histórica de fotos
-- Módulo: condominio
-- ============================================================================

-- 1. Eliminar columna redundante recibo_pdf_url (los recibos se generan al vuelo con PdfGeneratorService)
ALTER TABLE condominio.lecturas_agua DROP COLUMN IF EXISTS recibo_pdf_url;

-- 2. Permitir NULL en fotos de lecturas cuando son purgadas tras la política de retención de 4 meses
ALTER TABLE condominio.macro_medidores_lecturas ALTER COLUMN foto_macro_medidor_url DROP NOT NULL;
ALTER TABLE condominio.lecturas_agua ALTER COLUMN foto_medidor_url DROP NOT NULL;

-- 3. Actualizar comentarios en el esquema
COMMENT ON COLUMN condominio.macro_medidores_lecturas.foto_macro_medidor_url 
    IS 'URL de la foto de evidencia del macro-medidor en R2. Se establece en NULL tras el ciclo de purga histórica (retención de 4 meses).';

COMMENT ON COLUMN condominio.lecturas_agua.foto_medidor_url 
    IS 'URL de la foto del medidor individual en R2. Se establece en NULL tras el ciclo de purga histórica (retención de 4 meses).';
