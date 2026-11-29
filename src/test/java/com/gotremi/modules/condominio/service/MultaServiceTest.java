package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.MultaEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusMulta;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.impl.MultaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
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
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MultaServiceTest {

    @Mock
    private MultaRepository multaRepository;

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private CargoCasaRepository cargoCasaRepository;

    @Mock
    private CargoCasaService cargoCasaService;

    @Mock
    private UsuarioCasaRepository usuarioCasaRepository;

    @InjectMocks
    private MultaServiceImpl multaService;

    private final String tenantId = "tenant-condo-1";
    private final UUID usuarioId = UUID.randomUUID();
    private CasaEntity casaEntity;

    @BeforeEach
    void setUp() {
        casaEntity = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("D-404")
                .tipoUnidad(TipoUnidad.CASA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();
    }

    @Test
    @DisplayName("Debe emitir multa con evidencia y generar cargo automático")
    void testEmitirMulta() {
        MultaRequestDTO request = MultaRequestDTO.builder()
                .casaId(casaEntity.getId())
                .categoriaMulta("RUIDO_EXCESIVO")
                .motivo("Música a alto volumen después de las 02:00 AM")
                .monto(BigDecimal.valueOf(800))
                .fechaIncidencia(OffsetDateTime.now())
                .evidenciaImagenUrl("https://r2.gotremi.com/multa-ruido-d404.jpg")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(multaRepository.save(any(MultaEntity.class))).thenAnswer(i -> {
            MultaEntity m = i.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            return m;
        });

        CargoCasaResponseDTO mockCargo = new CargoCasaResponseDTO(
                UUID.randomUUID(),
                tenantId,
                casaEntity.getId(),
                casaEntity.getNumeroIdentificador(),
                TipoCargo.MULTA,
                UUID.randomUUID(),
                "Sanción / Multa [RUIDO_EXCESIVO]: Música a alto volumen",
                2026,
                9,
                BigDecimal.valueOf(800),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.valueOf(800),
                BigDecimal.ZERO,
                BigDecimal.valueOf(800),
                LocalDate.now(),
                LocalDate.now().plusDays(15),
                EstatusCargo.PENDIENTE,
                OffsetDateTime.now()
        );

        when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId))).thenReturn(mockCargo);

        MultaResponseDTO response = multaService.emitirMulta(request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals("RUIDO_EXCESIVO", response.getCategoriaMulta());
        assertEquals(BigDecimal.valueOf(800), response.getMonto());
        assertEquals(mockCargo.id(), response.getCargoCasaId());
        verify(cargoCasaService, times(1)).emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId));
    }

    @Test
    @DisplayName("Debe actualizar multa y cargo pendiente exitosamente")
    void testActualizarMulta() {
        UUID multaId = UUID.randomUUID();
        UUID cargoId = UUID.randomUUID();

        MultaEntity multa = MultaEntity.builder()
                .id(multaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .categoriaMulta("RUIDO_EXCESIVO")
                .motivo("Música alta")
                .monto(BigDecimal.valueOf(500))
                .fechaIncidencia(OffsetDateTime.now())
                .evidenciaImagenUrl("https://r2.gotremi.com/ruido.jpg")
                .cargoCasaId(cargoId)
                .estatus(EstatusMulta.PENDIENTE_PAGO)
                .build();

        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .montoOriginal(BigDecimal.valueOf(500))
                .montoTotal(BigDecimal.valueOf(500))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(BigDecimal.valueOf(500))
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        when(multaRepository.findByTenantIdAndId(tenantId, multaId)).thenReturn(Optional.of(multa));
        when(cargoCasaRepository.findByTenantIdAndId(tenantId, cargoId)).thenReturn(Optional.of(cargo));
        when(multaRepository.save(any(MultaEntity.class))).thenAnswer(i -> i.getArgument(0));

        MultaActualizacionRequestDTO updateDTO = MultaActualizacionRequestDTO.builder()
                .categoriaMulta("RUIDO_REINCIDENCIA")
                .motivo("Segunda queja en la misma noche")
                .monto(BigDecimal.valueOf(1000))
                .fechaIncidencia(OffsetDateTime.now())
                .evidenciaImagenUrl("https://r2.gotremi.com/ruido2.jpg")
                .build();

        MultaResponseDTO response = multaService.actualizarMulta(multaId, updateDTO, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals("RUIDO_REINCIDENCIA", response.getCategoriaMulta());
        assertEquals(BigDecimal.valueOf(1000), response.getMonto());
        assertEquals(BigDecimal.valueOf(1000), cargo.getMontoTotal());
        verify(cargoCasaRepository, times(1)).save(cargo);
    }

    @Test
    @DisplayName("Debe lanzar excepción al actualizar si la multa ya cuenta con pagos")
    void testActualizarMultaYaPagadaFalla() {
        UUID multaId = UUID.randomUUID();
        UUID cargoId = UUID.randomUUID();

        MultaEntity multa = MultaEntity.builder()
                .id(multaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .categoriaMulta("RUIDO_EXCESIVO")
                .monto(BigDecimal.valueOf(500))
                .cargoCasaId(cargoId)
                .estatus(EstatusMulta.PENDIENTE_PAGO)
                .build();

        CargoCasaEntity cargoPagado = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .montoTotal(BigDecimal.valueOf(500))
                .montoPagado(BigDecimal.valueOf(500)) // Ya pagado
                .estatus(EstatusCargo.PAGADO)
                .build();

        when(multaRepository.findByTenantIdAndId(tenantId, multaId)).thenReturn(Optional.of(multa));
        when(cargoCasaRepository.findByTenantIdAndId(tenantId, cargoId)).thenReturn(Optional.of(cargoPagado));

        MultaActualizacionRequestDTO updateDTO = MultaActualizacionRequestDTO.builder()
                .categoriaMulta("RUIDO_MODIFICADO")
                .motivo("Cambio")
                .monto(BigDecimal.valueOf(300))
                .fechaIncidencia(OffsetDateTime.now())
                .evidenciaImagenUrl("https://r2.gotremi.com/img.jpg")
                .build();

        assertThrows(CondominioException.class, () -> multaService.actualizarMulta(multaId, updateDTO, tenantId, usuarioId));
    }

    @Test
    @DisplayName("Debe cancelar multa no pagada y anular su cargo asociado")
    void testCancelarMulta() {
        UUID multaId = UUID.randomUUID();
        UUID cargoId = UUID.randomUUID();

        MultaEntity multa = MultaEntity.builder()
                .id(multaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .categoriaMulta("MASCOTA_SIN_CORREA")
                .monto(BigDecimal.valueOf(400))
                .cargoCasaId(cargoId)
                .estatus(EstatusMulta.PENDIENTE_PAGO)
                .build();

        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .montoTotal(BigDecimal.valueOf(400))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(BigDecimal.valueOf(400))
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        when(multaRepository.findByTenantIdAndId(tenantId, multaId)).thenReturn(Optional.of(multa));
        when(cargoCasaRepository.findByTenantIdAndId(tenantId, cargoId)).thenReturn(Optional.of(cargo));
        when(multaRepository.save(any(MultaEntity.class))).thenAnswer(i -> i.getArgument(0));

        MultaCancelacionRequestDTO cancelDTO = new MultaCancelacionRequestDTO("Aclaración aprobada por el comité de vigilancia");

        MultaResponseDTO response = multaService.cancelarMulta(multaId, cancelDTO, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(EstatusMulta.CANCELADA.name(), response.getEstatus());
        assertEquals("Aclaración aprobada por el comité de vigilancia", response.getMotivoCancelacion());
        assertEquals(EstatusCargo.CANCELADO, cargo.getEstatus());
        assertEquals(BigDecimal.ZERO, cargo.getMontoPendiente());
        verify(cargoCasaRepository, times(1)).save(cargo);
    }

    @Test
    @DisplayName("Debe listar mis multas como residente deduciendo la casa del usuario")
    void testListarMisMultas() {
        UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .build();

        MultaEntity multa = MultaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .categoriaMulta("ESTACIONAMIENTO")
                .motivo("Auto sobre banqueta")
                .monto(BigDecimal.valueOf(350))
                .estatus(EstatusMulta.PENDIENTE_PAGO)
                .build();

        Pageable pageable = PageRequest.of(0, 10);
        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));
        when(multaRepository.findByTenantIdAndCasaId(tenantId, casaEntity.getId(), pageable))
                .thenReturn(new PageImpl<>(List.of(multa)));

        Page<MultaResponseDTO> result = multaService.listarMisMultas(tenantId, usuarioId, pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("ESTACIONAMIENTO", result.getContent().get(0).getCategoriaMulta());
    }
}
