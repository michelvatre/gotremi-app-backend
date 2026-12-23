package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.entity.MultaEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusMulta;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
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
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import org.mockito.ArgumentMatchers;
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

    @Mock
    private CatalogoConceptoRepository catalogoConceptoRepository;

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
        when(multaRepository.findAll(ArgumentMatchers.<Specification<MultaEntity>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(multa)));

        Page<MultaResponseDTO> result = multaService.listarMisMultas(null, tenantId, usuarioId, pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("ESTACIONAMIENTO", result.getContent().get(0).getCategoriaMulta());
    }

    @Test
    @DisplayName("Debe forzar montoBase y diasParaVencimiento cuando se emite con conceptoId de monto fijo")
    void testEmitirMulta_ConConceptoFijo_FuerzaMontoBaseYDiasVencimiento() {
        UUID conceptoId = UUID.randomUUID();
        CatalogoConceptoEntity conceptoFijo = CatalogoConceptoEntity.builder()
                .id(conceptoId)
                .tenantId(tenantId)
                .clave("MULTA_PORTON")
                .nombre("Multa Portón")
                .tipoCargo(TipoCargo.MULTA)
                .montoBase(new BigDecimal("200.00"))
                .esMontoEditable(false)
                .diasParaVencimiento(5)
                .activo(true)
                .build();

        MultaRequestDTO request = MultaRequestDTO.builder()
                .casaId(casaEntity.getId())
                .conceptoId(conceptoId)
                .motivo("Dejó el portón abierto")
                .monto(new BigDecimal("9999.00")) // Intento de alteración que debe ignorarse
                .fechaIncidencia(OffsetDateTime.now())
                .evidenciaImagenUrl("https://r2.gotremi.com/porton.mov")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(catalogoConceptoRepository.findByTenantIdAndId(tenantId, conceptoId)).thenReturn(Optional.of(conceptoFijo));
        when(multaRepository.save(any(MultaEntity.class))).thenAnswer(i -> {
            MultaEntity m = i.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            return m;
        });

        CargoCasaResponseDTO mockCargo = new CargoCasaResponseDTO(
                UUID.randomUUID(), tenantId, casaEntity.getId(), casaEntity.getNumeroIdentificador(),
                TipoCargo.MULTA, UUID.randomUUID(), "Multa Portón",
                2026, 12, new BigDecimal("200.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("200.00"), BigDecimal.ZERO, new BigDecimal("200.00"),
                LocalDate.now(), LocalDate.now().plusDays(5), EstatusCargo.PENDIENTE, OffsetDateTime.now()
        );
        when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId))).thenReturn(mockCargo);

        MultaResponseDTO response = multaService.emitirMulta(request, tenantId, usuarioId);

        assertEquals(new BigDecimal("200.00"), response.getMonto());
        assertEquals("MULTA_PORTON", response.getCategoriaMulta());
        assertEquals(conceptoId, response.getConceptoId());
        assertEquals("Multa Portón", response.getConceptoNombre());
        assertEquals(EstatusMulta.PENDIENTE_PAGO.name(), response.getEstatus());

        var captor = org.mockito.ArgumentCaptor.forClass(CargoCasaRequestDTO.class);
        verify(cargoCasaService).emitirCargoIndividual(captor.capture(), eq(tenantId), eq(usuarioId));
        assertEquals(conceptoId, captor.getValue().conceptoId());
        assertEquals(new BigDecimal("200.00"), captor.getValue().montoOriginal());
        assertEquals(LocalDate.now().plusDays(5), captor.getValue().fechaVencimiento());
    }

    @Test
    @DisplayName("Debe respetar monto y fechaVencimiento personalizada cuando el concepto tiene esMontoEditable=true")
    void testEmitirMulta_ConConceptoEditable_RespetaMontoYFechaVencimiento() {
        UUID conceptoId = UUID.randomUUID();
        LocalDate fechaVencPersonalizada = LocalDate.now().plusDays(4);
        CatalogoConceptoEntity conceptoEditable = CatalogoConceptoEntity.builder()
                .id(conceptoId)
                .tenantId(tenantId)
                .clave("DANO_AREA_COMUN")
                .nombre("Daño a Área Común")
                .tipoCargo(TipoCargo.MULTA)
                .montoBase(new BigDecimal("500.00"))
                .esMontoEditable(true)
                .diasParaVencimiento(10)
                .activo(true)
                .build();

        MultaRequestDTO request = MultaRequestDTO.builder()
                .casaId(casaEntity.getId())
                .conceptoId(conceptoId)
                .motivo("Daño en luminaria")
                .monto(new BigDecimal("1350.00"))
                .fechaIncidencia(OffsetDateTime.now())
                .fechaVencimiento(fechaVencPersonalizada)
                .evidenciaImagenUrl("https://r2.gotremi.com/luminaria.jpg")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(catalogoConceptoRepository.findByTenantIdAndId(tenantId, conceptoId)).thenReturn(Optional.of(conceptoEditable));
        when(multaRepository.save(any(MultaEntity.class))).thenAnswer(i -> {
            MultaEntity m = i.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            return m;
        });

        CargoCasaResponseDTO mockCargoPagado = new CargoCasaResponseDTO(
                UUID.randomUUID(), tenantId, casaEntity.getId(), casaEntity.getNumeroIdentificador(),
                TipoCargo.MULTA, UUID.randomUUID(), "Daño a Área Común",
                2026, 12, new BigDecimal("1350.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("1350.00"), new BigDecimal("1350.00"), BigDecimal.ZERO,
                LocalDate.now(), fechaVencPersonalizada, EstatusCargo.PAGADO, OffsetDateTime.now()
        );
        when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId))).thenReturn(mockCargoPagado);

        MultaResponseDTO response = multaService.emitirMulta(request, tenantId, usuarioId);

        assertEquals(new BigDecimal("1350.00"), response.getMonto());
        assertEquals(EstatusMulta.PAGADA.name(), response.getEstatus());

        var captor = org.mockito.ArgumentCaptor.forClass(CargoCasaRequestDTO.class);
        verify(cargoCasaService).emitirCargoIndividual(captor.capture(), eq(tenantId), eq(usuarioId));
        assertEquals(fechaVencPersonalizada, captor.getValue().fechaVencimiento());
    }

    @Test
    @DisplayName("Debe rechazar con COND-MULT-007 si el conceptoId seleccionado no es de tipo MULTA")
    void testEmitirMulta_ConConceptoNoMulta_LanzaExcepcion() {
        UUID conceptoId = UUID.randomUUID();
        CatalogoConceptoEntity conceptoMtto = CatalogoConceptoEntity.builder()
                .id(conceptoId)
                .tenantId(tenantId)
                .clave("MTTO_ORD")
                .nombre("Mantenimiento Ordinario")
                .tipoCargo(TipoCargo.MTTO)
                .montoBase(new BigDecimal("1200.00"))
                .esMontoEditable(false)
                .activo(true)
                .build();

        MultaRequestDTO request = MultaRequestDTO.builder()
                .casaId(casaEntity.getId())
                .conceptoId(conceptoId)
                .motivo("Intento incorrecto")
                .fechaIncidencia(OffsetDateTime.now())
                .evidenciaImagenUrl("https://r2.gotremi.com/img.jpg")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(catalogoConceptoRepository.findByTenantIdAndId(tenantId, conceptoId)).thenReturn(Optional.of(conceptoMtto));

        CondominioException ex = assertThrows(CondominioException.class,
                () -> multaService.emitirMulta(request, tenantId, usuarioId));
        assertEquals(CondominioErrorCode.ERR_MULT_CONCEPTO_NO_ES_MULTA, ex.getErrorCode());
    }

    @Test
    @DisplayName("listarMisMultas: Rechaza con 403 si el residente filtra por casaId que no le pertenece (anti-IDOR)")
    void testListarMisMultas_CasaAjena_LanzaForbiddenAntiIdor() {
        UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_DUENO)
                .build();

        UUID casaAjenaId = UUID.randomUUID();
        MultaFiltroDTO filtro = new MultaFiltroDTO(
                casaAjenaId, EstatusMulta.PENDIENTE_PAGO, null, null, null, null, null
        );
        Pageable pageable = PageRequest.of(0, 20);

        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));

        CondominioException ex = assertThrows(CondominioException.class,
                () -> multaService.listarMisMultas(filtro, tenantId, usuarioId, pageable));
        assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, ex.getErrorCode());
        verify(multaRepository, never()).findAll(ArgumentMatchers.<Specification<MultaEntity>>any(), any(Pageable.class));
    }

    @Test
    @DisplayName("listarMisMultas: Aplica filtros de estatus, categoría, búsqueda y fecha/hora cuando casaId pertenece al residente")
    void testListarMisMultas_ConFiltrosAvanzadosYCasaPropia() {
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
                .categoriaMulta("MULTA_PORTON")
                .motivo("Portón abierto")
                .monto(BigDecimal.valueOf(200))
                .estatus(EstatusMulta.PENDIENTE_PAGO)
                .build();

        MultaFiltroDTO filtro = new MultaFiltroDTO(
                casaEntity.getId(),
                EstatusMulta.PENDIENTE_PAGO,
                "PORTON",
                "abierto",
                "2026-12-01",
                "2026-12-01T23:30:00",
                "fechaIncidencia"
        );
        Pageable pageable = PageRequest.of(0, 20);

        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));
        when(multaRepository.findAll(ArgumentMatchers.<Specification<MultaEntity>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(multa)));

        Page<MultaResponseDTO> result = multaService.listarMisMultas(filtro, tenantId, usuarioId, pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("MULTA_PORTON", result.getContent().get(0).getCategoriaMulta());
        verify(multaRepository).findAll(ArgumentMatchers.<Specification<MultaEntity>>any(), eq(pageable));
    }

    @Test
    @DisplayName("listarMultas: Rechaza con COND-MULT-002 cuando fechaInicio es posterior a fechaFin o formato es inválido")
    void testListarMultas_RangoFechasInvalido_LanzaExcepcion() {
        MultaFiltroDTO filtroInvertido = new MultaFiltroDTO(
                null, null, null, null,
                "2026-12-10T10:00:00", "2026-12-01T08:00:00", "fechaIncidencia"
        );
        Pageable pageable = PageRequest.of(0, 20);

        CondominioException ex1 = assertThrows(CondominioException.class,
                () -> multaService.listarMultas(filtroInvertido, tenantId, pageable));
        assertEquals(CondominioErrorCode.ERR_MULT_DATOS_INVALIDOS, ex1.getErrorCode());

        MultaFiltroDTO filtroFormatoMalo = new MultaFiltroDTO(
                null, null, null, null,
                "01/12/2026", null, "fechaIncidencia"
        );
        CondominioException ex2 = assertThrows(CondominioException.class,
                () -> multaService.listarMultas(filtroFormatoMalo, tenantId, pageable));
        assertEquals(CondominioErrorCode.ERR_MULT_DATOS_INVALIDOS, ex2.getErrorCode());
    }

    @Test
    @DisplayName("obtenerMultaPorId: Bloquea residente ajeno (anti-BOLA) y permite al dueño o administrador")
    void testObtenerMultaPorId_AntiBola() {
        UUID multaId = UUID.randomUUID();
        CasaEntity otraCasa = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("C-99")
                .build();

        MultaEntity multaAjena = MultaEntity.builder()
                .id(multaId)
                .tenantId(tenantId)
                .casa(otraCasa)
                .categoriaMulta("RUIDO")
                .motivo("Fiesta")
                .monto(BigDecimal.valueOf(500))
                .estatus(EstatusMulta.PENDIENTE_PAGO)
                .build();

        UsuarioCasaEntity vinculacionPropia = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .build();

        when(multaRepository.findByTenantIdAndId(tenantId, multaId)).thenReturn(Optional.of(multaAjena));
        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(vinculacionPropia)));

        CondominioException ex = assertThrows(CondominioException.class,
                () -> multaService.obtenerMultaPorId(multaId, tenantId, usuarioId, false));
        assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, ex.getErrorCode());

        MultaResponseDTO dtoAdmin = multaService.obtenerMultaPorId(multaId, tenantId, usuarioId, true);
        assertEquals(multaId, dtoAdmin.getId());
    }
}
