package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.AmenidadEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.ReservaAmenidadEntity;
import com.gotremi.modules.condominio.enums.EstatusReserva;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.AmenidadRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.ReservaAmenidadRepository;
import com.gotremi.modules.condominio.service.impl.AmenidadServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AmenidadServiceTest {

    @Mock
    private AmenidadRepository amenidadRepository;

    @Mock
    private ReservaAmenidadRepository reservaRepository;

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private CargoCasaService cargoCasaService;

    @InjectMocks
    private AmenidadServiceImpl amenidadService;

    private final String tenantId = "tenant-condo-1";
    private final UUID usuarioId = UUID.randomUUID();
    private final UUID amenidadId = UUID.randomUUID();
    private final UUID casaId = UUID.randomUUID();
    private final UUID reservaId = UUID.randomUUID();

    private AmenidadEntity amenidadEntity;
    private CasaEntity casaEntity;
    private ReservaAmenidadEntity reservaEntity;

    @BeforeEach
    void setUp() {
        amenidadEntity = AmenidadEntity.builder()
                .id(amenidadId)
                .tenantId(tenantId)
                .nombre("Casa Club")
                .descripcion("Salón de eventos")
                .costoReserva(new BigDecimal("500.00"))
                .depositoGarantia(new BigDecimal("1000.00"))
                .capacidadMaximaPersonas(50)
                .activo(true)
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();

        casaEntity = CasaEntity.builder()
                .id(casaId)
                .tenantId(tenantId)
                .numeroIdentificador("101")
                .build();

        reservaEntity = ReservaAmenidadEntity.builder()
                .id(reservaId)
                .tenantId(tenantId)
                .amenidad(amenidadEntity)
                .casa(casaEntity)
                .usuarioSolicitanteId(usuarioId)
                .fechaEvento(LocalDate.now().plusDays(2))
                .horaInicio(LocalTime.of(10, 0))
                .horaFin(LocalTime.of(14, 0))
                .costoReserva(new BigDecimal("500.00"))
                .depositoGarantia(new BigDecimal("1000.00"))
                .montoTotal(new BigDecimal("1500.00"))
                .estatus(EstatusReserva.PENDIENTE_APROBACION)
                .createdAt(OffsetDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Debe crear una amenidad exitosamente")
    void shouldCrearAmenidadSuccessfully() {
        AmenidadDTO dto = AmenidadDTO.builder()
                .nombre("Alberca")
                .costoReserva(BigDecimal.ZERO)
                .depositoGarantia(BigDecimal.ZERO)
                .activo(true)
                .build();

        when(amenidadRepository.save(any(AmenidadEntity.class))).thenAnswer(inv -> {
            AmenidadEntity e = inv.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });

        AmenidadDTO result = amenidadService.crearAmenidad(dto, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals("Alberca", result.getNombre());
        verify(amenidadRepository).save(any(AmenidadEntity.class));
    }

    @Test
    @DisplayName("Debe actualizar una amenidad existente")
    void shouldActualizarAmenidadSuccessfully() {
        AmenidadDTO dto = AmenidadDTO.builder()
                .nombre("Casa Club Modificada")
                .costoReserva(new BigDecimal("600.00"))
                .depositoGarantia(new BigDecimal("1200.00"))
                .build();

        when(amenidadRepository.findByTenantIdAndId(tenantId, amenidadId)).thenReturn(Optional.of(amenidadEntity));
        when(amenidadRepository.save(any(AmenidadEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AmenidadDTO result = amenidadService.actualizarAmenidad(amenidadId, dto, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals("Casa Club Modificada", result.getNombre());
        assertEquals(new BigDecimal("600.00"), result.getCostoReserva());
    }

    @Test
    @DisplayName("Debe solicitar reserva exitosamente")
    void shouldSolicitarReservaSuccessfully() {
        ReservaAmenidadRequestDTO requestDTO = ReservaAmenidadRequestDTO.builder()
                .amenidadId(amenidadId)
                .casaId(casaId)
                .fechaEvento(LocalDate.now().plusDays(3))
                .horaInicio(LocalTime.of(12, 0))
                .horaFin(LocalTime.of(16, 0))
                .motivoEvento("Cumpleaños")
                .build();

        when(amenidadRepository.findByTenantIdAndId(tenantId, amenidadId)).thenReturn(Optional.of(amenidadEntity));
        when(casaRepository.findByTenantIdAndId(tenantId, casaId)).thenReturn(Optional.of(casaEntity));
        when(reservaRepository.existsOverlapping(eq(tenantId), eq(amenidadId), eq(requestDTO.getFechaEvento()), eq(requestDTO.getHoraInicio()), eq(requestDTO.getHoraFin()), any()))
                .thenReturn(false);

        when(reservaRepository.save(any(ReservaAmenidadEntity.class))).thenAnswer(inv -> {
            ReservaAmenidadEntity e = inv.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });

        ReservaAmenidadResponseDTO result = amenidadService.solicitarReserva(requestDTO, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals(EstatusReserva.PENDIENTE_APROBACION, result.getEstatus());
        assertEquals(new BigDecimal("1500.00"), result.getMontoTotal());
    }

    @Test
    @DisplayName("Debe rechazar reserva por traslape de horario")
    void shouldThrowWhenReservationOverlaps() {
        ReservaAmenidadRequestDTO requestDTO = ReservaAmenidadRequestDTO.builder()
                .amenidadId(amenidadId)
                .casaId(casaId)
                .fechaEvento(LocalDate.now().plusDays(3))
                .horaInicio(LocalTime.of(12, 0))
                .horaFin(LocalTime.of(16, 0))
                .build();

        when(amenidadRepository.findByTenantIdAndId(tenantId, amenidadId)).thenReturn(Optional.of(amenidadEntity));
        when(casaRepository.findByTenantIdAndId(tenantId, casaId)).thenReturn(Optional.of(casaEntity));
        when(reservaRepository.existsOverlapping(eq(tenantId), eq(amenidadId), eq(requestDTO.getFechaEvento()), eq(requestDTO.getHoraInicio()), eq(requestDTO.getHoraFin()), any()))
                .thenReturn(true);

        CondominioException ex = assertThrows(CondominioException.class, () ->
                amenidadService.solicitarReserva(requestDTO, tenantId, usuarioId));

        assertEquals(CondominioErrorCode.ERR_AMEN_TRASLAPE.getCodError(), ex.getCodError());
    }

    @Test
    @DisplayName("Debe resolver reserva aprobándola y generando cargo")
    void shouldAprobarReservaAndCreateCargo() {
        AprobacionReservaDTO dto = AprobacionReservaDTO.builder()
                .aprobado(true)
                .build();

        CargoCasaResponseDTO mockCargo = new CargoCasaResponseDTO(
                UUID.randomUUID(), tenantId, casaId, "101",
                TipoCargo.RESERVA_AMENIDAD, reservaId, "Reserva Casa Club",
                2026, 10, new BigDecimal("1500.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("1500.00"), BigDecimal.ZERO, new BigDecimal("1500.00"),
                LocalDate.now(), LocalDate.now(), null, OffsetDateTime.now()
        );

        when(reservaRepository.findByTenantIdAndId(tenantId, reservaId)).thenReturn(Optional.of(reservaEntity));
        when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId)))
                .thenReturn(mockCargo);
        when(reservaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReservaAmenidadResponseDTO result = amenidadService.resolverReserva(reservaId, dto, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals(EstatusReserva.APROBADA, result.getEstatus());
        verify(cargoCasaService).emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId));
    }

    @Test
    @DisplayName("Debe cancelar reserva solicitada por el usuario")
    void shouldCancelarReserva() {
        when(reservaRepository.findByTenantIdAndId(tenantId, reservaId)).thenReturn(Optional.of(reservaEntity));
        when(reservaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReservaAmenidadResponseDTO result = amenidadService.cancelarReserva(reservaId, "Cancelado por el usuario", tenantId, usuarioId, false);

        assertNotNull(result);
        assertEquals(EstatusReserva.CANCELADA, result.getEstatus());
    }
}
