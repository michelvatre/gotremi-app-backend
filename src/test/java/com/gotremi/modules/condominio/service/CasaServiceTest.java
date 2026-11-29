package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.CasaRequestDTO;
import com.gotremi.modules.condominio.dto.CasaResponseDTO;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.service.impl.CasaServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CasaServiceTest {

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private CargoCasaRepository cargoCasaRepository;

    @InjectMocks
    private CasaServiceImpl casaService;

    private static final String TENANT_ID = "tenant-condominio-1";
    private static final UUID USUARIO_ID = UUID.randomUUID();

    @Test
    @DisplayName("Debe crear una casa exitosamente cuando no existe duplicado en el tenant")
    void crearCasa_Exitoso() {
        CasaRequestDTO request = new CasaRequestDTO(
                "Casa 101",
                "Calle Los Pinos",
                TipoUnidad.CASA,
                new BigDecimal("120.50"),
                "MED-101",
                EstatusCasa.ACTIVA
        );

        when(casaRepository.existsByTenantIdAndNumeroIdentificadorIgnoreCase(TENANT_ID, "Casa 101"))
                .thenReturn(false);

        CasaEntity savedEntity = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 101")
                .calleManzana("Calle Los Pinos")
                .tipoUnidad(TipoUnidad.CASA)
                .metrosCuadrados(new BigDecimal("120.50"))
                .numeroMedidorAgua("MED-101")
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .estatus(EstatusCasa.ACTIVA)
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();

        when(casaRepository.save(any(CasaEntity.class))).thenReturn(savedEntity);

        CasaResponseDTO response = casaService.crearCasa(request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(response.numeroIdentificador()).isEqualTo("Casa 101");
        assertThat(response.saldoAFavor()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(casaRepository).save(any(CasaEntity.class));
    }

    @Test
    @DisplayName("Debe lanzar CondominioException con código COND-CASA-005 cuando el identificador está duplicado")
    void crearCasa_Duplicada_LanzaExcepcion() {
        CasaRequestDTO request = new CasaRequestDTO(
                "Casa 101",
                "Calle Los Pinos",
                TipoUnidad.CASA,
                new BigDecimal("120.50"),
                null,
                EstatusCasa.ACTIVA
        );

        when(casaRepository.existsByTenantIdAndNumeroIdentificadorIgnoreCase(TENANT_ID, "Casa 101"))
                .thenReturn(true);

        assertThatThrownBy(() -> casaService.crearCasa(request, TENANT_ID, USUARIO_ID))
                .isInstanceOf(CondominioException.class)
                .satisfies(ex -> {
                    CondominioException ce = (CondominioException) ex;
                    assertThat(ce.getCodError()).isEqualTo(CondominioErrorCode.ERR_CASA_DUPLICADA.getCodError());
                });
    }

    @Test
    @DisplayName("Debe listar casas con paginación y filtros")
    void listarCasasPaginado_Exitoso() {
        Pageable pageable = PageRequest.of(0, 10);
        CasaEntity casa = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 201")
                .tipoUnidad(TipoUnidad.CASA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .estatus(EstatusCasa.ACTIVA)
                .build();

        Page<CasaEntity> page = new PageImpl<>(List.of(casa), pageable, 1);
        when(casaRepository.findWithFilters(eq(TENANT_ID), eq(EstatusCasa.ACTIVA), eq("201"), any(Pageable.class)))
                .thenReturn(page);

        Page<CasaResponseDTO> result = casaService.listarCasasPaginado(TENANT_ID, EstatusCasa.ACTIVA, "201", pageable);

        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).numeroIdentificador()).isEqualTo("Casa 201");
    }

    @Test
    @DisplayName("Debe lanzar COND-CASA-004 si la casa solicitada por ID no existe")
    void obtenerCasaPorId_NoExiste_LanzaExcepcion() {
        UUID id = UUID.randomUUID();
        when(casaRepository.findByTenantIdAndId(TENANT_ID, id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> casaService.obtenerCasaPorId(id, TENANT_ID))
                .isInstanceOf(CondominioException.class)
                .satisfies(ex -> {
                    CondominioException ce = (CondominioException) ex;
                    assertThat(ce.getCodError()).isEqualTo(CondominioErrorCode.ERR_CASA_NOT_FOUND.getCodError());
                });
    }
}
