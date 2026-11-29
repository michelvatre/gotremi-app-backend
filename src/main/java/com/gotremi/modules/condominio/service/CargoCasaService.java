package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.CargoKpiResponseDTO;
import com.gotremi.modules.condominio.dto.CargoMasivoRequestDTO;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface CargoCasaService {

    CargoCasaResponseDTO emitirCargoIndividual(CargoCasaRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    CargoCasaResponseDTO actualizarCargo(UUID id, CargoCasaRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    int emitirCargosMasivos(CargoMasivoRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    CargoCasaResponseDTO obtenerCargoPorId(UUID id, String tenantId);

    Page<CargoCasaResponseDTO> listarCargosPaginado(String tenantId, UUID casaId, EstatusCargo estatus,
                                                   TipoCargo tipoCargo, Integer anio, Integer mes, Pageable pageable);

    default Page<CargoCasaResponseDTO> listarCargosPaginado(String tenantId, UUID casaId, EstatusCargo estatus,
                                                           TipoCargo tipoCargo, Integer anio, Integer mes,
                                                           String search, Pageable pageable) {
        return listarCargosPaginado(tenantId, casaId, estatus, tipoCargo, anio, mes, pageable);
    }

    CargoKpiResponseDTO obtenerKpisCargos(String tenantId, UUID casaId, TipoCargo tipoCargo, Integer anio, Integer mes);

    void cancelarCargo(UUID id, String tenantId, UUID usuarioEjecutor, String motivo);
}
