package com.gotremi.modules.condominio.service;

import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.enums.EstatusLecturaAgua;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface AguaService {

    // --- Tarifas ---
    TarifaAguaDTO crearTarifa(TarifaAguaDTO dto, String tenantId, UUID usuarioId);

    TarifaAguaDTO actualizarTarifa(UUID id, TarifaAguaDTO dto, String tenantId, UUID usuarioId);

    void eliminarTarifa(UUID id, String tenantId, UUID usuarioId);

    TarifaAguaDTO obtenerTarifaActiva(String tenantId);

    List<TarifaAguaDTO> listarTarifas(String tenantId);

    // --- Macro-Medidor Central ---
    MacroLecturaResponseDTO registrarMacroMedidor(MacroLecturaRequestDTO dto, String tenantId, UUID usuarioId);

    MacroLecturaResponseDTO actualizarMacroMedidor(UUID id, MacroLecturaRequestDTO dto, String tenantId, UUID usuarioId);

    void eliminarMacroMedidor(UUID id, String tenantId, UUID usuarioId);

    MacroLecturaResponseDTO obtenerMacroLecturaPeriodo(Integer anio, Integer mes, String tenantId);

    MacroLecturaResponseDTO obtenerMacroLecturaPorId(UUID id, String tenantId);

    MacroLecturaAnteriorDTO obtenerMacroLecturaAnterior(Integer anio, Integer mes, String tenantId);

    // --- Lecturas Individuales por Casa (Captura en Borrador) ---
    List<HojaCapturaAguaItemDTO> obtenerHojaCapturaPeriodo(Integer anio, Integer mes, String tenantId);

    LecturaAguaResponseDTO registrarLecturaIndividual(LecturaAguaIndividualRequestDTO dto, String tenantId, UUID usuarioId);

    LecturaAguaResponseDTO actualizarLecturaIndividual(UUID id, LecturaAguaIndividualRequestDTO dto, String tenantId, UUID usuarioId);

    void eliminarLecturaIndividual(UUID id, String tenantId, UUID usuarioId);

    LecturaAguaResponseDTO obtenerLecturaPorId(UUID id, String tenantId);

    Page<LecturaAguaResponseDTO> listarLecturasPorCasa(UUID casaId, String tenantId, Pageable pageable);

    Page<LecturaAguaResponseDTO> listarLecturasResidente(UUID casaId, Integer anio, Integer mes, String tenantId, UUID usuarioId, boolean esAdmin, Pageable pageable);

    Page<LecturaAguaResponseDTO> listarLecturasPeriodo(Integer anio, Integer mes, String tenantId, Pageable pageable);

    Page<LecturaAguaResponseDTO> listarLecturasPeriodo(
            Integer anio,
            Integer mes,
            String search,
            EstatusLecturaAgua estatus,
            Boolean esAreaComun,
            BigDecimal consumoMin,
            BigDecimal consumoMax,
            BigDecimal montoMin,
            BigDecimal montoMax,
            String tenantId,
            Pageable pageable);

    // --- Workflow de Auditoría y Aprobación Administrativa de Período ---
    PeriodoAguaResumenDTO obtenerResumenPeriodo(Integer anio, Integer mes, String tenantId);

    RecalculoBorradoresAguaResponseDTO recalcularBorradoresPeriodo(RecalculoBorradoresAguaRequestDTO dto, String tenantId, UUID usuarioId);

    AprobacionLecturasPeriodoResponseDTO aprobarPeriodoLecturas(AprobacionLecturasPeriodoRequestDTO dto, String tenantId, UUID adminUserId);

    // --- Fugas ---
    BalanceFugaAguaDTO calcularBalanceFugas(Integer anio, Integer mes, String tenantId);

    // --- Reportes PDF y Evidencias Generales ---
    byte[] generarPdfReciboAgua(UUID lecturaId, String tenantId);

    byte[] generarPdfReciboAguaResidente(UUID lecturaId, String tenantId, UUID usuarioId, boolean esAdmin);

    FileDownloadDTO descargarReciboGeneralResidente(UUID lecturaId, String tenantId, UUID usuarioId, boolean esAdmin, String clientIp);

    FileDownloadDTO descargarFotoMacroResidente(UUID lecturaId, String tenantId, UUID usuarioId, boolean esAdmin, String clientIp);
}
