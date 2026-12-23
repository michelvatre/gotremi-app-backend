-- Fase 4.3: Índices de rendimiento y soporte a filtros avanzados para el repositorio documental del condominio
CREATE INDEX IF NOT EXISTS idx_documentos_condominio_tenant_vis_cat_fecha
    ON condominio.documentos_condominio (tenant_id, es_publico_residentes, categoria, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_documentos_condominio_tenant_fecha
    ON condominio.documentos_condominio (tenant_id, created_at DESC);
