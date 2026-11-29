-- ============================================================================
-- V4: Agregar estatus 'CANCELADO' a solicitudes de dispositivos
-- ============================================================================

ALTER TABLE condominio.solicitudes_dispositivos 
    DROP CONSTRAINT IF EXISTS chk_solicitud_disp_estatus;

ALTER TABLE condominio.solicitudes_dispositivos 
    ADD CONSTRAINT chk_solicitud_disp_estatus 
    CHECK (estatus IN ('SOLICITADO', 'APROBADO_PARA_PAGO', 'PAGADO', 'ENTREGADO', 'RECHAZADO', 'CANCELADO'));
