package com.gotremi.modules.condominio.service;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.AmenidadEntity;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.ReservaAmenidadEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusReserva;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.AmenidadRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.ReservaAmenidadRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.impl.AmenidadServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import org.mockito.ArgumentMatchers;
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

    @Mock
    private UsuarioCasaRepository usuarioCasaRepository;

    @Mock
    private NotificationService notificationService;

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
                .estatus(EstatusCasa.ACTIVA)
                .esAreaComun(false)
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

    @Test
    @DisplayName("Seguridad anti-IDOR/BOLA: bloquea a residente reservar o consultar casa ajena")
    void residenteCasaAjena_BloqueadoConErrAmenNoAutorizado() {
        ReservaAmenidadRequestDTO req = ReservaAmenidadRequestDTO.builder()
                .amenidadId(amenidadId)
                .casaId(casaId)
                .fechaEvento(LocalDate.now().plusDays(4))
                .horaInicio(LocalTime.of(10, 0))
                .horaFin(LocalTime.of(12, 0))
                .build();

        when(amenidadRepository.findByTenantIdAndId(tenantId, amenidadId)).thenReturn(Optional.of(amenidadEntity));
        when(casaRepository.findByTenantIdAndId(tenantId, casaId)).thenReturn(Optional.of(casaEntity));
        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(tenantId), eq(usuarioId), eq(casaId), any())).thenReturn(false);

        CondominioException exSol = assertThrows(CondominioException.class,
                () -> amenidadService.solicitarReserva(req, tenantId, usuarioId, false));
        assertEquals(CondominioErrorCode.ERR_AMEN_NO_AUTORIZADO, exSol.getErrorCode());

        CondominioException exList = assertThrows(CondominioException.class,
                () -> amenidadService.listarReservasPorCasa(casaId, null, null, null, null,
                        tenantId, usuarioId, false, PageRequest.of(0, 10)));
        assertEquals(CondominioErrorCode.ERR_AMEN_NO_AUTORIZADO, exList.getErrorCode());
    }

    @Test
    @DisplayName("Validaciones de dominio: rechaza fecha pasada, nombre duplicado y eliminación con reservas activas")
    void validacionesDominio_FechaPasada_NombreDuplicado_BajaConReservas() {
        ReservaAmenidadRequestDTO reqPasada = ReservaAmenidadRequestDTO.builder()
                .amenidadId(amenidadId)
                .casaId(casaId)
                .fechaEvento(LocalDate.now().minusDays(1))
                .horaInicio(LocalTime.of(10, 0))
                .horaFin(LocalTime.of(12, 0))
                .build();
        CondominioException exFecha = assertThrows(CondominioException.class,
                () -> amenidadService.solicitarReserva(reqPasada, tenantId, usuarioId, true));
        assertEquals(CondominioErrorCode.ERR_AMEN_HORARIO_INVALIDO, exFecha.getErrorCode());

        when(amenidadRepository.existsByTenantIdAndNombreIgnoreCase(tenantId, "Casa Club")).thenReturn(true);
        CondominioException exDup = assertThrows(CondominioException.class,
                () -> amenidadService.crearAmenidad(AmenidadDTO.builder().nombre("Casa Club").build(), tenantId, usuarioId));
        assertEquals(CondominioErrorCode.ERR_AMEN_DUPLICADA, exDup.getErrorCode());

        when(amenidadRepository.findByTenantIdAndId(tenantId, amenidadId)).thenReturn(Optional.of(amenidadEntity));
        when(reservaRepository.existsByTenantIdAndAmenidadIdAndFechaEventoGreaterThanEqualAndEstatusNotIn(
                eq(tenantId), eq(amenidadId), any(), any())).thenReturn(true);
        CondominioException exActivas = assertThrows(CondominioException.class,
                () -> amenidadService.eliminarAmenidad(amenidadId, tenantId, usuarioId));
        assertEquals(CondominioErrorCode.ERR_AMEN_TIENE_RESERVAS_ACTIVAS, exActivas.getErrorCode());
    }

    @Test
    @DisplayName("Notificaciones + WebSocket: solicitud a ADMIN y aprobación/rechazo/cancelación a destinatario correcto")
    void notificacionesWebSocket_CicloCompletoAmenidades() {
        // 1. Nueva solicitud -> notifica a ADMIN
        ReservaAmenidadRequestDTO req = ReservaAmenidadRequestDTO.builder()
                .amenidadId(amenidadId)
                .casaId(casaId)
                .fechaEvento(LocalDate.now().plusDays(5))
                .horaInicio(LocalTime.of(15, 0))
                .horaFin(LocalTime.of(18, 0))
                .build();

        when(amenidadRepository.findByTenantIdAndId(tenantId, amenidadId)).thenReturn(Optional.of(amenidadEntity));
        when(casaRepository.findByTenantIdAndId(tenantId, casaId)).thenReturn(Optional.of(casaEntity));
        when(reservaRepository.existsOverlapping(any(), any(), any(), any(), any(), any())).thenReturn(false);
        when(reservaRepository.save(any(ReservaAmenidadEntity.class))).thenAnswer(i -> {
            ReservaAmenidadEntity e = i.getArgument(0);
            if (e.getId() == null) e.setId(reservaId);
            return e;
        });

        amenidadService.solicitarReserva(req, tenantId, usuarioId, true);

        // 2. Aprobar con cargo pendiente -> notifica al solicitante con accionUrl /cuentas/mi-cuenta?cargoId=...
        UUID cargoId = UUID.randomUUID();
        CargoCasaResponseDTO mockCargo = new CargoCasaResponseDTO(
                cargoId, tenantId, casaId, "101",
                TipoCargo.RESERVA_AMENIDAD, reservaId, "Reserva Casa Club",
                2026, 12, new BigDecimal("1500.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("1500.00"), BigDecimal.ZERO, new BigDecimal("1500.00"),
                LocalDate.now(), LocalDate.now().plusDays(5), EstatusCargo.PENDIENTE, OffsetDateTime.now()
        );
        when(reservaRepository.findByTenantIdAndId(tenantId, reservaId)).thenReturn(Optional.of(reservaEntity));
        when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), any())).thenReturn(mockCargo);

        UUID adminId = UUID.randomUUID();
        amenidadService.resolverReserva(reservaId, new AprobacionReservaDTO(true, null), tenantId, adminId);

        // 3. Rechazar otra solicitud -> guarda motivo y notifica al solicitante
        reservaEntity.setEstatus(EstatusReserva.PENDIENTE_APROBACION);
        reservaEntity.setCargoCasaId(null);
        ReservaAmenidadResponseDTO rechazadaRes = amenidadService.resolverReserva(
                reservaId, new AprobacionReservaDTO(false, "Mantenimiento programado"), tenantId, adminId);
        assertEquals("Mantenimiento programado", rechazadaRes.getMotivoRechazoCancelacion());

        ArgumentCaptor<NotificationRequestDTO> captor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
        verify(notificationService, times(3)).sendNotification(captor.capture(), eq(tenantId), eq("SYSTEM"));
        List<NotificationRequestDTO> envios = captor.getAllValues();

        NotificationRequestDTO notifAdmin = envios.get(0);
        assertNull(notifAdmin.getUsuarioDestinoId());
        assertEquals("ADMIN", notifAdmin.getRolDestino());
        assertEquals(TipoNotificacion.SOLICITUD.name(), notifAdmin.getTipo());
        assertEquals(CodigoEventoNotificacion.RESERVA_AMENIDAD_NUEVA.name(), notifAdmin.getMetadatos().get("codigoEvento"));
        assertEquals("/amenidades/gestion?tab=reservas", notifAdmin.getMetadatos().get("accionUrl"));

        NotificationRequestDTO notifAprobada = envios.get(1);
        assertEquals(usuarioId.toString(), notifAprobada.getUsuarioDestinoId());
        assertEquals(TipoNotificacion.SUCCESS.name(), notifAprobada.getTipo());
        assertEquals(CodigoEventoNotificacion.RESERVA_AMENIDAD_APROBADA.name(), notifAprobada.getMetadatos().get("codigoEvento"));
        assertEquals("/cuentas/mi-cuenta?cargoId=" + cargoId, notifAprobada.getMetadatos().get("accionUrl"));

        NotificationRequestDTO notifRechazada = envios.get(2);
        assertEquals(usuarioId.toString(), notifRechazada.getUsuarioDestinoId());
        assertEquals(TipoNotificacion.ERROR.name(), notifRechazada.getTipo());
        assertEquals(CodigoEventoNotificacion.RESERVA_AMENIDAD_RECHAZADA.name(), notifRechazada.getMetadatos().get("codigoEvento"));
        assertEquals("Mantenimiento programado", notifRechazada.getMetadatos().get("motivoRechazo"));
    }

    @Test
    @DisplayName("Cancelación post-aprobación y sincronización bidireccional con Finanzas")
    void cancelacionYSincronizacionBidireccionalFinanzas() {
        UUID cargoId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        reservaEntity.setEstatus(EstatusReserva.APROBADA);
        reservaEntity.setCargoCasaId(cargoId);

        when(reservaRepository.findByTenantIdAndId(tenantId, reservaId)).thenReturn(Optional.of(reservaEntity));
        when(reservaRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        // Residente NO puede cancelar una reserva ya aprobada
        CondominioException exRes = assertThrows(CondominioException.class,
                () -> amenidadService.cancelarReserva(reservaId, "Ya no puedo", tenantId, usuarioId, false));
        assertEquals(CondominioErrorCode.ERR_AMEN_RESERVA_NO_CANCELABLE, exRes.getErrorCode());

        // Admin SÍ puede cancelar reserva aprobada y cancela el cargo asociado
        ReservaAmenidadResponseDTO cancelada = amenidadService.cancelarReserva(
                reservaId, "Solicitado por propietario", tenantId, adminId, true);
        assertEquals(EstatusReserva.CANCELADA, cancelada.getEstatus());
        verify(cargoCasaService, times(1)).cancelarCargo(eq(cargoId), eq(tenantId), eq(adminId), anyString());

        // Sincronización de pago desde Finanzas -> APROBADA pasa a PAGADA y notifica a Admin y Residente
        reservaEntity.setEstatus(EstatusReserva.APROBADA);
        CargoCasaEntity cargoPagado = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.RESERVA_AMENIDAD)
                .idReferencia(reservaId)
                .estatus(EstatusCargo.PAGADO)
                .build();
        AmenidadServiceImpl.sincronizarReservaPagadaSiAplica(
                reservaRepository, notificationService, cargoPagado, adminId);
        assertEquals(EstatusReserva.PAGADA, reservaEntity.getEstatus());

        // Sincronización de cancelación desde Finanzas -> PAGADA pasa a CANCELADA
        CargoCasaEntity cargoCancelado = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.RESERVA_AMENIDAD)
                .idReferencia(reservaId)
                .estatus(EstatusCargo.CANCELADO)
                .build();
        AmenidadServiceImpl.sincronizarReservaCanceladaSiAplica(
                reservaRepository, notificationService, cargoCancelado, adminId, "Cargo anulado en caja");
        assertEquals(EstatusReserva.CANCELADA, reservaEntity.getEstatus());
        assertEquals("Cargo anulado en caja", reservaEntity.getMotivoRechazoCancelacion());
    }

    @Test
    @DisplayName("Filtros avanzados GET: usa Specification y valida rango de fechas")
    void consultasFiltradas_UsanSpecificationYValidanFechas() {
        Pageable pageable = PageRequest.of(0, 10);
        when(reservaRepository.findAll(ArgumentMatchers.<Specification<ReservaAmenidadEntity>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(reservaEntity), pageable, 1));

        Page<ReservaAmenidadResponseDTO> global = amenidadService.listarReservasGlobal(
                "Club", amenidadId, casaId, EstatusReserva.PENDIENTE_APROBACION,
                LocalDate.now(), LocalDate.now().plusDays(10), tenantId, pageable);
        assertEquals(1, global.getTotalElements());

        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(tenantId), eq(usuarioId), eq(casaId), any())).thenReturn(true);

        Page<ReservaAmenidadResponseDTO> misReservas = amenidadService.listarMisReservas(
                casaId, amenidadId, null, LocalDate.now(), LocalDate.now().plusDays(10),
                null, tenantId, usuarioId, pageable);
        assertEquals(1, misReservas.getTotalElements());
        assertTrue(Boolean.TRUE.equals(misReservas.getContent().get(0).getPuedeCancelar()));

        CondominioException exRango = assertThrows(CondominioException.class,
                () -> amenidadService.listarReservasGlobal(
                        null, null, null, null,
                        LocalDate.now().plusDays(5), LocalDate.now(), tenantId, pageable));
        assertEquals(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS, exRango.getErrorCode());
    }

    @Test
    @DisplayName("Mis Reservas por vivienda: integrante ve reservas de su casa con puedeCancelar Opción A y anti-IDOR")
    void misReservas_AlcanceViviendaYPuedeCancelarOpcionA() {
        UUID luciaId = UUID.randomUUID();
        UUID juanId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 10);

        ReservaAmenidadEntity reservaJuanPendiente = ReservaAmenidadEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .amenidad(amenidadEntity)
                .casa(casaEntity)
                .usuarioSolicitanteId(juanId)
                .fechaEvento(LocalDate.now().plusDays(6))
                .horaInicio(LocalTime.of(11, 0))
                .horaFin(LocalTime.of(15, 0))
                .estatus(EstatusReserva.PENDIENTE_APROBACION)
                .montoTotal(new BigDecimal("1500.00"))
                .build();

        ReservaAmenidadEntity reservaLuciaPendiente = ReservaAmenidadEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .amenidad(amenidadEntity)
                .casa(casaEntity)
                .usuarioSolicitanteId(luciaId)
                .fechaEvento(LocalDate.now().plusDays(7))
                .horaInicio(LocalTime.of(16, 0))
                .horaFin(LocalTime.of(20, 0))
                .estatus(EstatusReserva.PENDIENTE_APROBACION)
                .montoTotal(new BigDecimal("1500.00"))
                .build();

        ReservaAmenidadEntity reservaLuciaAprobada = ReservaAmenidadEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .amenidad(amenidadEntity)
                .casa(casaEntity)
                .usuarioSolicitanteId(luciaId)
                .fechaEvento(LocalDate.now().plusDays(8))
                .horaInicio(LocalTime.of(10, 0))
                .horaFin(LocalTime.of(13, 0))
                .estatus(EstatusReserva.APROBADA)
                .montoTotal(new BigDecimal("1500.00"))
                .build();

        // 1. Sin casaId -> consulta casas aprobadas de Lucía y devuelve reservas de toda la casa
        when(usuarioCasaRepository.findCasaIdsAprobadasByTenantIdAndUsuarioId(
                eq(tenantId), eq(luciaId), any())).thenReturn(List.of(casaId));
        when(reservaRepository.findAll(ArgumentMatchers.<Specification<ReservaAmenidadEntity>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(
                        List.of(reservaJuanPendiente, reservaLuciaPendiente, reservaLuciaAprobada),
                        pageable, 3));

        Page<ReservaAmenidadResponseDTO> resultado = amenidadService.listarMisReservas(
                null, null, null, null, null, null, false,
                tenantId, luciaId, false, pageable);

        assertEquals(3, resultado.getTotalElements());
        assertFalse(resultado.getContent().get(0).getPuedeCancelar(), "No debe poder cancelar reserva de Juan");
        assertTrue(resultado.getContent().get(1).getPuedeCancelar(), "Sí debe poder cancelar su propia solicitud pendiente");
        assertFalse(resultado.getContent().get(2).getPuedeCancelar(), "Residente no debe poder cancelar su reserva ya aprobada");

        // 2. Si consulta como Admin -> puedeCancelar = true en las 3
        Page<ReservaAmenidadResponseDTO> resultadoAdmin = amenidadService.listarMisReservas(
                null, null, null, null, null, null, false,
                tenantId, luciaId, true, pageable);
        assertTrue(resultadoAdmin.getContent().stream().allMatch(r -> Boolean.TRUE.equals(r.getPuedeCancelar())));

        // 3. Sin casas aprobadas -> devuelve página vacía sin consultar BD de reservas
        UUID sinCasasId = UUID.randomUUID();
        when(usuarioCasaRepository.findCasaIdsAprobadasByTenantIdAndUsuarioId(
                eq(tenantId), eq(sinCasasId), any())).thenReturn(List.of());
        Page<ReservaAmenidadResponseDTO> vacia = amenidadService.listarMisReservas(
                null, null, null, null, null, null, false,
                tenantId, sinCasasId, false, pageable);
        assertTrue(vacia.isEmpty());

        // 4. Con casaId ajena -> bloquea anti-IDOR (COND-AMEN-007)
        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(tenantId), eq(luciaId), eq(casaId), any())).thenReturn(false);
        CondominioException exIdor = assertThrows(CondominioException.class,
                () -> amenidadService.listarMisReservas(
                        casaId, null, null, null, null, null, true,
                        tenantId, luciaId, false, pageable));
        assertEquals(CondominioErrorCode.ERR_AMEN_NO_AUTORIZADO, exIdor.getErrorCode());
    }
}
