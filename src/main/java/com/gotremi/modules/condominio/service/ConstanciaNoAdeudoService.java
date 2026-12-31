package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.ConstanciaConfigDTO;
import com.gotremi.modules.condominio.dto.ConstanciaFirmanteDTO;
import com.gotremi.modules.condominio.dto.ConstanciaNoAdeudoResponseDTO;
import com.gotremi.modules.condominio.dto.ConstanciaResolucionDTO;
import com.gotremi.modules.condominio.dto.ConstanciaSolicitudRequestDTO;
import com.gotremi.modules.condominio.dto.ConstanciaVerificacionPublicaDTO;
import com.gotremi.modules.condominio.enums.EstatusConstanciaNoAdeudo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ConstanciaNoAdeudoService {

    // --- Configuración y plantilla dinámica ---
    ConstanciaConfigDTO obtenerConfiguracion(String tenantId);

    ConstanciaConfigDTO guardarConfiguracion(ConstanciaConfigDTO dto, String tenantId, UUID usuarioId);

    // --- Catálogo de Firmantes (Mesa Directiva) ---
    List<ConstanciaFirmanteDTO> listarFirmantes(String tenantId, boolean soloActivos);

    ConstanciaFirmanteDTO crearFirmante(ConstanciaFirmanteDTO dto, String tenantId, UUID usuarioId);

    ConstanciaFirmanteDTO actualizarFirmante(UUID firmanteId, ConstanciaFirmanteDTO dto, String tenantId, UUID usuarioId, String clientIp);

    void eliminarFirmante(UUID firmanteId, String tenantId, UUID usuarioId, String clientIp);

    // --- Workflow de Solicitud, Aprobación, Cancelación y Descarga PDF ---
    ConstanciaNoAdeudoResponseDTO solicitarConstancia(
            ConstanciaSolicitudRequestDTO dto,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin);

    ConstanciaNoAdeudoResponseDTO resolverConstancia(
            UUID id,
            ConstanciaResolucionDTO dto,
            String tenantId,
            UUID adminId);

    ConstanciaNoAdeudoResponseDTO cancelarConstancia(
            UUID id,
            String motivo,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin);

    ConstanciaNoAdeudoResponseDTO obtenerConstanciaPorId(
            UUID id,
            String tenantId,
            UUID usuarioId,
            boolean esAdminLectura,
            boolean esAdminCancelacion);

    Page<ConstanciaNoAdeudoResponseDTO> listarConstanciasGlobal(
            String search,
            UUID casaId,
            EstatusConstanciaNoAdeudo estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            boolean esAdminCancelacion,
            Pageable pageable);

    Page<ConstanciaNoAdeudoResponseDTO> listarMisConstancias(
            UUID casaId,
            EstatusConstanciaNoAdeudo estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search,
            boolean soloPropias,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin,
            Pageable pageable);

    byte[] generarPdfConstancia(UUID id, String tenantId, UUID usuarioId, boolean esAdmin);

    // --- Verificación Pública QR ---
    ConstanciaVerificacionPublicaDTO verificarPorFolioPublico(String folio);
}
