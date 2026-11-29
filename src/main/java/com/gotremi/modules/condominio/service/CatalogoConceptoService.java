package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.CatalogoConceptoRequestDTO;
import com.gotremi.modules.condominio.dto.CatalogoConceptoResponseDTO;
import com.gotremi.modules.condominio.dto.ConceptoDisponibleResidenteDTO;
import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.TipoCargo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface CatalogoConceptoService {

    CatalogoConceptoResponseDTO crearConcepto(CatalogoConceptoRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    CatalogoConceptoResponseDTO actualizarConcepto(UUID id, CatalogoConceptoRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    CatalogoConceptoResponseDTO obtenerConceptoPorId(UUID id, String tenantId);

    CatalogoConceptoResponseDTO obtenerConceptoPorClave(String clave, String tenantId);

    Page<CatalogoConceptoResponseDTO> listarConceptos(String tenantId, Boolean activo, TipoCargo tipoCargo,
                                                       FrecuenciaConcepto frecuencia, Boolean permiteSolicitudResidente,
                                                       String search, Pageable pageable);

    Page<ConceptoDisponibleResidenteDTO> listarConceptosDisponiblesResidente(String tenantId, TipoCargo tipoCargo,
                                                                            String search, Pageable pageable);

    List<ConceptoDisponibleResidenteDTO> listarConceptosDisponiblesResidente(String tenantId);

    CatalogoConceptoResponseDTO cambiarEstatusActivo(UUID id, boolean activo, String tenantId, UUID usuarioEjecutor);

    void eliminarConcepto(UUID id, String tenantId, UUID usuarioEjecutor);
}
