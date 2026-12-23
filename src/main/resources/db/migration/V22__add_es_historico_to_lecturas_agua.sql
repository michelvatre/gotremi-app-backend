-- ============================================================================
-- Migración Flyway: V22__add_es_historico_to_lecturas_agua.sql
-- Descripción: Agrega bandera booleana es_historico en condominio.lecturas_agua
--              para registrar períodos pasados ya liquidados fuera del sistema
--              (gráficas, continuidad de m3 y balance de macro-medidor) sin
--              emitir cargos ni modificar adeudos de las viviendas.
-- ============================================================================

ALTER TABLE condominio.lecturas_agua
    ADD COLUMN IF NOT EXISTS es_historico BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN condominio.lecturas_agua.es_historico IS 'Indica si la lectura se aprobó solo como registro histórico sin emitir CargoCasa cobrable';
