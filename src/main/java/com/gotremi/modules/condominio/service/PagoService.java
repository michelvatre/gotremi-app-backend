package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoOperacionPago;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

public interface PagoService {

    PreferenciaPagoResponseDTO crearPreferenciaCheckoutPro(CrearPreferenciaPagoRequestDTO request, String tenantId, UUID usuarioId);

    PagoResponseDTO registrarPagoOffline(PagoOfflineRequestDTO request, String tenantId, UUID usuarioId, boolean esAdmin);

    default PagoResponseDTO registrarPagoOffline(PagoOfflineRequestDTO request, String tenantId, UUID usuarioId) {
        return registrarPagoOffline(request, tenantId, usuarioId, false);
    }

    PagoResponseDTO conciliarPagoManual(UUID pagoId, ConciliacionManualRequestDTO request, String tenantId, UUID usuarioId);

    void procesarWebhookMercadoPago(String xSignature, String xRequestId, Map<String, String> queryParams, MercadoPagoWebhookDTO payload);

    void procesarWebhookMercadoPago(String tenantId, String xSignature, String xRequestId, Map<String, String> queryParams, MercadoPagoWebhookDTO payload);

    PagoResponseDTO verificarYConciliarConPasarela(UUID pagoId, String tenantId, UUID usuarioId);

    int reconciliarPagosPendientesPasarela();

    PagoResponseDTO obtenerPagoPorId(UUID pagoId, String tenantId);

    Page<PagoResponseDTO> listarPagos(UUID casaId, EstatusPago estatus, LocalDate fechaInicio, LocalDate fechaFin, String search, String tenantId, Pageable pageable);

    default Page<PagoResponseDTO> listarPagos(
            UUID casaId,
            EstatusPago estatus,
            MetodoPago metodoPago,
            TipoOperacionPago tipoOperacion,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            String search,
            String tenantId,
            Pageable pageable) {
        return listarPagos(casaId, estatus, fechaInicio, fechaFin, search, tenantId, pageable);
    }

    PagoKpiResponseDTO obtenerKpisPagos(String tenantId, UUID casaId, LocalDate fechaInicio, LocalDate fechaFin);

    default Page<PagoResponseDTO> listarPagos(UUID casaId, EstatusPago estatus, LocalDate fechaInicio, LocalDate fechaFin, String tenantId, Pageable pageable) {
        return listarPagos(casaId, estatus, fechaInicio, fechaFin, null, tenantId, pageable);
    }

    default Page<PagoResponseDTO> listarPagos(UUID casaId, EstatusPago estatus, String tenantId, Pageable pageable) {
        return listarPagos(casaId, estatus, null, null, null, tenantId, pageable);
    }

    Page<PagoResponseDTO> listarMisPagos(UUID usuarioId, UUID casaId, EstatusPago estatus, LocalDate fechaInicio, LocalDate fechaFin, String search, String tenantId, Pageable pageable);

    default Page<PagoResponseDTO> listarMisPagos(UUID usuarioId, UUID casaId, EstatusPago estatus, LocalDate fechaInicio, LocalDate fechaFin, String tenantId, Pageable pageable) {
        return listarMisPagos(usuarioId, casaId, estatus, fechaInicio, fechaFin, null, tenantId, pageable);
    }

    default Page<PagoResponseDTO> listarMisPagos(UUID usuarioId, UUID casaId, EstatusPago estatus, String tenantId, Pageable pageable) {
        return listarMisPagos(usuarioId, casaId, estatus, null, null, null, tenantId, pageable);
    }

    byte[] generarPdfComprobantePago(UUID pagoId, String tenantId);
}
