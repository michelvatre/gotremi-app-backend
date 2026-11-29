package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.PasarelaConfigCreateDTO;
import com.gotremi.modules.condominio.dto.PasarelaConfigDTO;
import com.gotremi.modules.condominio.dto.PasarelaConfigUpdateDTO;
import com.gotremi.modules.condominio.dto.ProveedorPasarelaInfoDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface PasarelaPagoService {

    // Consultas
    PasarelaConfigDTO obtenerConfiguracion(String tenantId, String proveedor);

    PasarelaConfigDTO obtenerConfiguracionPorId(UUID id, String tenantId);

    PasarelaConfigDTO obtenerPasarelaPredeterminada(String tenantId);

    Page<PasarelaConfigDTO> listarConfiguraciones(String tenantId, String proveedor, Boolean activo, Pageable pageable);

    List<ProveedorPasarelaInfoDTO> listarProveedoresDisponibles(String tenantId);

    // Ciclo de vida y gestión
    PasarelaConfigDTO crearConfiguracion(PasarelaConfigCreateDTO request, String tenantId, UUID usuarioId);

    PasarelaConfigDTO actualizarConfiguracion(UUID id, PasarelaConfigUpdateDTO request, String tenantId, UUID usuarioId);

    PasarelaConfigDTO cambiarAmbiente(UUID id, boolean modoPruebas, String tenantId, UUID usuarioId);

    void marcarComoPredeterminada(UUID id, String tenantId, UUID usuarioId);

    void cambiarEstado(UUID id, boolean activo, String tenantId, UUID usuarioId);

    void eliminarConfiguracion(UUID id, boolean permanente, String tenantId, UUID usuarioId);

    // Retrocompatibilidad
    PasarelaConfigDTO guardarOActualizarConfiguracion(PasarelaConfigDTO dto, String tenantId, UUID usuarioId);

    // Conectividad
    boolean testConexion(String tenantId, String proveedor);

    boolean testConexion(String tenantId, String proveedor, String ambiente);
}
