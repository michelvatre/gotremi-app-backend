package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.AccesoDispositivoEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.SolicitudDispositivoEntity;
import com.gotremi.modules.condominio.enums.EstatusDispositivo;
import com.gotremi.modules.condominio.enums.EstatusSolicitudDispositivo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoDispositivoAcceso;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.repository.AccesoDispositivoRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.SolicitudDispositivoRepository;
import com.gotremi.modules.condominio.service.impl.AccesoDispositivoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccesoDispositivoServiceTest {

    @Mock
    private AccesoDispositivoRepository accesoRepository;

    @Mock
    private SolicitudDispositivoRepository solicitudRepository;

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private CargoCasaService cargoCasaService;

    @Mock
    private com.gotremi.modules.condominio.repository.CatalogoConceptoRepository catalogoConceptoRepository;

    @InjectMocks
    private AccesoDispositivoServiceImpl accesoService;

    private final String tenantId = "tenant-condo-1";
    private final UUID usuarioId = UUID.randomUUID();
    private CasaEntity casaEntity;

    @BeforeEach
    void setUp() {
        casaEntity = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("C-303")
                .tipoUnidad(TipoUnidad.CASA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();
    }

    @Test
    @DisplayName("Debe asignar tag RFID a casa exitosamente")
    void testAsignarDispositivo() {
        AccesoDispositivoDTO request = AccesoDispositivoDTO.builder()
                .casaId(casaEntity.getId())
                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_VEHICULAR)
                .numeroSerieCodigo("TAG-VEH-998877")
                .descripcionAsignacion("Vehículo Mazda 3 Gris")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(accesoRepository.findByTenantIdAndNumeroSerieCodigo(tenantId, "TAG-VEH-998877")).thenReturn(Optional.empty());
        when(accesoRepository.save(any(AccesoDispositivoEntity.class))).thenAnswer(i -> {
            AccesoDispositivoEntity e = i.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });

        AccesoDispositivoDTO result = accesoService.asignarDispositivo(request, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals("TAG-VEH-998877", result.getNumeroSerieCodigo());
        assertEquals(EstatusDispositivo.ACTIVO, result.getEstatus());
        verify(accesoRepository, times(1)).save(any(AccesoDispositivoEntity.class));
    }

    @Test
    @DisplayName("Debe resolver y aprobar solicitud de tag generando cargo automático")
    void testAprobarSolicitudDispositivoConCargo() {
        UUID solicitudId = UUID.randomUUID();
        SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                .id(solicitudId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioSolicitanteId(usuarioId)
                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                .cantidad(2)
                .costoUnitario(BigDecimal.valueOf(150))
                .montoTotal(BigDecimal.valueOf(300))
                .estatus(EstatusSolicitudDispositivo.SOLICITADO)
                .build();

        when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));
        when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

        CargoCasaResponseDTO mockCargo = new CargoCasaResponseDTO(
                UUID.randomUUID(),
                tenantId,
                casaEntity.getId(),
                casaEntity.getNumeroIdentificador(),
                TipoCargo.SOLICITUD_TAG,
                solicitudId,
                "Solicitud de 2 TAG_RFID_PEATONAL",
                2026,
                9,
                BigDecimal.valueOf(300),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.valueOf(300),
                BigDecimal.ZERO,
                BigDecimal.valueOf(300),
                LocalDate.now(),
                LocalDate.now().plusDays(10),
                com.gotremi.modules.condominio.enums.EstatusCargo.PENDIENTE,
                OffsetDateTime.now()
        );

        when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId))).thenReturn(mockCargo);

        AprobacionSolicitudDispositivoDTO aprobacion = new AprobacionSolicitudDispositivoDTO(true, null);

        SolicitudDispositivoResponseDTO response = accesoService.resolverSolicitudDispositivo(solicitudId, aprobacion, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO, response.getEstatus());
        assertEquals(mockCargo.id(), response.getCargoCasaId());
        verify(cargoCasaService, times(1)).emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId));
    }

    @Test
    @DisplayName("Debe registrar solicitud de tag resolviendo precio oficial desde el catálogo")
    void testSolicitarDispositivo_resuelvePrecioOficialCatalogo() {
        SolicitudDispositivoRequestDTO request = new SolicitudDispositivoRequestDTO(
                casaEntity.getId(),
                TipoDispositivoAcceso.TAG_RFID_VEHICULAR,
                2,
                BigDecimal.valueOf(999), // Intentan mandar precio arbitrario
                "Tag para coche nuevo"
        );

        com.gotremi.modules.condominio.entity.CatalogoConceptoEntity conceptoCatalogo =
                com.gotremi.modules.condominio.entity.CatalogoConceptoEntity.builder()
                        .clave("TAG_RFID_VEHICULAR")
                        .nombre("Tag Vehicular")
                        .montoBase(BigDecimal.valueOf(250)) // Precio oficial configurado en catálogo
                        .activo(true)
                        .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(catalogoConceptoRepository.findByTenantIdAndClave(tenantId, "TAG_RFID_VEHICULAR"))
                .thenReturn(Optional.of(conceptoCatalogo));
        when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> {
            SolicitudDispositivoEntity s = i.getArgument(0);
            s.setId(UUID.randomUUID());
            return s;
        });

        SolicitudDispositivoResponseDTO response = accesoService.solicitarDispositivo(request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(BigDecimal.valueOf(250), response.getCostoUnitario());
        assertEquals(BigDecimal.valueOf(500), response.getMontoTotal()); // 2 * 250
        assertEquals(EstatusSolicitudDispositivo.SOLICITADO, response.getEstatus());
    }
}
