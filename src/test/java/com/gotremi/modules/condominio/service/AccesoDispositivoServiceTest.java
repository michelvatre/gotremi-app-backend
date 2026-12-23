package com.gotremi.modules.condominio.service;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.AccesoDispositivoEntity;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.SolicitudDispositivoEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusDispositivo;
import com.gotremi.modules.condominio.enums.EstatusSolicitudDispositivo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoDispositivoAcceso;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.AccesoDispositivoRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.SolicitudDispositivoRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.impl.AccesoDispositivoServiceImpl;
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
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import org.mockito.ArgumentMatchers;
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

        @Mock
        private UsuarioCasaRepository usuarioCasaRepository;

        @Mock
        private NotificationService notificationService;

        @Mock
        private InventarioDispositivoService inventarioDispositivoService;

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
                                .estatus(EstatusCasa.ACTIVA)
                                .esAreaComun(false)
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

                when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId()))
                                .thenReturn(Optional.of(casaEntity));
                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, "TAG-VEH-998877"))
                                .thenReturn(Optional.empty());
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
                                OffsetDateTime.now());

                when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId))).thenReturn(mockCargo);

                AprobacionSolicitudDispositivoDTO aprobacion = new AprobacionSolicitudDispositivoDTO(true, null);

                SolicitudDispositivoResponseDTO response = accesoService.resolverSolicitudDispositivo(solicitudId,
                                aprobacion, tenantId, usuarioId);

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
                                "Tag para coche nuevo");

                com.gotremi.modules.condominio.entity.CatalogoConceptoEntity conceptoCatalogo = com.gotremi.modules.condominio.entity.CatalogoConceptoEntity
                                .builder()
                                .clave("TAG_RFID_VEHICULAR")
                                .nombre("Tag Vehicular")
                                .montoBase(BigDecimal.valueOf(250)) // Precio oficial configurado en catálogo
                                .activo(true)
                                .build();

                when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId()))
                                .thenReturn(Optional.of(casaEntity));
                when(catalogoConceptoRepository.findByTenantIdAndClave(tenantId, "TAG_RFID_VEHICULAR"))
                                .thenReturn(Optional.of(conceptoCatalogo));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> {
                        SolicitudDispositivoEntity s = i.getArgument(0);
                        s.setId(UUID.randomUUID());
                        return s;
                });

                SolicitudDispositivoResponseDTO response = accesoService.solicitarDispositivo(request, tenantId,
                                usuarioId);

                assertNotNull(response);
                assertEquals(BigDecimal.valueOf(250), response.getCostoUnitario());
                assertEquals(BigDecimal.valueOf(500), response.getMontoTotal()); // 2 * 250
                assertEquals(EstatusSolicitudDispositivo.SOLICITADO, response.getEstatus());
        }

        @Test
        @DisplayName("Seguridad anti-IDOR/BOLA: bloquea a residente consultar dispositivo o solicitar tag en casa ajena")
        void residenteCasaAjena_BloqueaConAccessDenied() {
                UUID dispositivoId = UUID.randomUUID();
                AccesoDispositivoEntity dispositivoAjeno = AccesoDispositivoEntity.builder()
                                .id(dispositivoId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_VEHICULAR)
                                .numeroSerieCodigo("TAG-AJENO")
                                .build();

                when(accesoRepository.findByTenantIdAndId(tenantId, dispositivoId))
                                .thenReturn(Optional.of(dispositivoAjeno));
                when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                                eq(tenantId), eq(usuarioId), eq(casaEntity.getId()), any()))
                                .thenReturn(false);

                CondominioException exGet = assertThrows(CondominioException.class,
                                () -> accesoService.obtenerDispositivoPorId(dispositivoId, tenantId, usuarioId, false));
                assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, exGet.getErrorCode());

                when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId()))
                                .thenReturn(Optional.of(casaEntity));
                SolicitudDispositivoRequestDTO req = new SolicitudDispositivoRequestDTO(
                                casaEntity.getId(), TipoDispositivoAcceso.TARJETA_NFC, 1, BigDecimal.TEN, "Acceso");

                CondominioException exSol = assertThrows(CondominioException.class,
                                () -> accesoService.solicitarDispositivo(req, tenantId, usuarioId, false));
                assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, exSol.getErrorCode());
        }

        @Test
        @DisplayName("Regla de negocio: bloquea solicitar dispositivos para unidades de área común")
        void solicitarDispositivo_AreaComun_LanzaExcepcion() {
                CasaEntity caseta = CasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .numeroIdentificador("Caseta")
                                .estatus(EstatusCasa.ACTIVA)
                                .esAreaComun(true)
                                .build();
                when(casaRepository.findByTenantIdAndId(tenantId, caseta.getId())).thenReturn(Optional.of(caseta));

                SolicitudDispositivoRequestDTO req = new SolicitudDispositivoRequestDTO(
                                caseta.getId(), TipoDispositivoAcceso.CONTROL_REMOTO_PORTON, 1, BigDecimal.TEN,
                                "Prueba");

                CondominioException ex = assertThrows(CondominioException.class,
                                () -> accesoService.solicitarDispositivo(req, tenantId, usuarioId, true));
                assertEquals(CondominioErrorCode.ERR_CASA_INACTIVA, ex.getErrorCode());
        }

        @Test
        @DisplayName("Idempotencia: resolver solicitud ya aprobada o rechazada lanza ERR_DISP_SOLICITUD_YA_RESUELTA")
        void resolverSolicitud_YaResuelta_LanzaExcepcionIdempotencia() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitudResuelta = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .estatus(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId))
                                .thenReturn(Optional.of(solicitudResuelta));

                CondominioException ex = assertThrows(CondominioException.class,
                                () -> accesoService.resolverSolicitudDispositivo(
                                                solicitudId, new AprobacionSolicitudDispositivoDTO(true, null),
                                                tenantId, usuarioId));

                assertEquals(CondominioErrorCode.ERR_DISP_SOLICITUD_YA_RESUELTA, ex.getErrorCode());
                verify(cargoCasaService, never()).emitirCargoIndividual(any(), any(), any());
        }

        @Test
        @DisplayName("Pago automático: aprobar con cargo liquidado por saldo a favor deja solicitud en PAGADO y sincroniza pagos")
        void aprobarYSincronizarPago_MarcaPagado() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .cantidad(1)
                                .costoUnitario(BigDecimal.valueOf(150))
                                .montoTotal(BigDecimal.valueOf(150))
                                .estatus(EstatusSolicitudDispositivo.SOLICITADO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

                CargoCasaResponseDTO cargoAmortizado = new CargoCasaResponseDTO(
                                UUID.randomUUID(), tenantId, casaEntity.getId(), casaEntity.getNumeroIdentificador(),
                                TipoCargo.SOLICITUD_TAG, solicitudId, "Solicitud 1 TAG", 2026, 12,
                                BigDecimal.valueOf(150), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.valueOf(150),
                                BigDecimal.valueOf(150), BigDecimal.ZERO, LocalDate.now(), LocalDate.now().plusDays(10),
                                EstatusCargo.PAGADO, OffsetDateTime.now());
                when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId)))
                                .thenReturn(cargoAmortizado);

                SolicitudDispositivoResponseDTO res = accesoService.resolverSolicitudDispositivo(
                                solicitudId, new AprobacionSolicitudDispositivoDTO(true, null), tenantId, usuarioId);
                assertEquals(EstatusSolicitudDispositivo.PAGADO, res.getEstatus());

                ArgumentCaptor<NotificationRequestDTO> notifCaptor = ArgumentCaptor
                                .forClass(NotificationRequestDTO.class);
                verify(notificationService, times(1)).sendNotification(notifCaptor.capture(), eq(tenantId),
                                eq("SYSTEM"));
                NotificationRequestDTO notifPagadoDirecto = notifCaptor.getValue();
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_APROBADA.name(),
                                notifPagadoDirecto.getMetadatos().get("codigoEvento"));
                assertEquals("/accesos/mis-accesos", notifPagadoDirecto.getMetadatos().get("accionUrl"));
                assertEquals("Ver Mis Accesos", notifPagadoDirecto.getMetadatos().get("accionTexto"));

                // También verificar helper estático invocado desde CargoCasa/Pago/SaldoCasa
                solicitud.setEstatus(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO);
                CargoCasaEntity cargoEntity = CargoCasaEntity.builder()
                                .tenantId(tenantId)
                                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                                .idReferencia(solicitudId)
                                .estatus(EstatusCargo.PAGADO)
                                .build();

                AccesoDispositivoServiceImpl.sincronizarSolicitudPagadaSiAplica(solicitudRepository, cargoEntity,
                                usuarioId);
                assertEquals(EstatusSolicitudDispositivo.PAGADO, solicitud.getEstatus());
        }

        @Test
        @DisplayName("Entrega física: solo permite entregar si PAGADO y da de alta las series en accesos_dispositivos")
        void entregarSolicitudDispositivo_CreaTagsYMarcaEntregado() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_VEHICULAR)
                                .cantidad(2)
                                .estatus(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));

                CondominioException exNoPagado = assertThrows(CondominioException.class,
                                () -> accesoService.entregarSolicitudDispositivo(solicitudId, null, tenantId,
                                                usuarioId));
                assertEquals(CondominioErrorCode.ERR_DISP_SOLICITUD_NO_ENTREGABLE, exNoPagado.getErrorCode());

                solicitud.setEstatus(EstatusSolicitudDispositivo.PAGADO);
                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(eq(tenantId), anyString()))
                                .thenReturn(Optional.empty());
                when(accesoRepository.save(any(AccesoDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

                EntregaSolicitudDispositivoRequestDTO entregaReq = new EntregaSolicitudDispositivoRequestDTO(
                                List.of("TAG-101", "TAG-102"), "Vehículos familiares");

                SolicitudDispositivoResponseDTO res = accesoService.entregarSolicitudDispositivo(
                                solicitudId, entregaReq, tenantId, usuarioId);

                assertEquals(EstatusSolicitudDispositivo.ENTREGADO, res.getEstatus());
                assertNotNull(res.getFechaEntrega());
                verify(accesoRepository, times(2)).save(any(AccesoDispositivoEntity.class));
        }

        @Test
        @DisplayName("Actualizar dispositivo: edita datos y rechaza serie duplicada en otro registro")
        void actualizarDispositivo_EditaYValidaDuplicado() {
                UUID id = UUID.randomUUID();
                AccesoDispositivoEntity existente = AccesoDispositivoEntity.builder()
                                .id(id)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .numeroSerieCodigo("TAG-001")
                                .estatus(EstatusDispositivo.ACTIVO)
                                .fechaEmision(LocalDate.now())
                                .build();

                AccesoDispositivoEntity otro = AccesoDispositivoEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .numeroSerieCodigo("TAG-OCUPADO")
                                .build();

                when(accesoRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(existente));
                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, "TAG-OCUPADO"))
                                .thenReturn(Optional.of(otro));

                AccesoDispositivoDTO dtoDup = AccesoDispositivoDTO.builder()
                                .casaId(casaEntity.getId())
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .numeroSerieCodigo("TAG-OCUPADO")
                                .build();

                CondominioException ex = assertThrows(CondominioException.class,
                                () -> accesoService.actualizarDispositivo(id, dtoDup, tenantId, usuarioId));
                assertEquals(CondominioErrorCode.ERR_DISP_DUPLICADO, ex.getErrorCode());

                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, "TAG-001-EDIT"))
                                .thenReturn(Optional.empty());
                when(accesoRepository.save(any(AccesoDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

                AccesoDispositivoDTO dtoOk = AccesoDispositivoDTO.builder()
                                .casaId(casaEntity.getId())
                                .tipoDispositivo(TipoDispositivoAcceso.TARJETA_NFC)
                                .numeroSerieCodigo("  TAG-001-EDIT  ")
                                .descripcionAsignacion("Tarjeta nueva")
                                .estatus(EstatusDispositivo.ACTIVO)
                                .build();

                AccesoDispositivoDTO actualizado = accesoService.actualizarDispositivo(id, dtoOk, tenantId, usuarioId);
                assertEquals("TAG-001-EDIT", actualizado.getNumeroSerieCodigo());
                assertEquals(TipoDispositivoAcceso.TARJETA_NFC, actualizado.getTipoDispositivo());
        }

        @Test
        @DisplayName("Solicitar dispositivo con conceptoId: resuelve montoBase sin depender del nombre de clave")
        void solicitarDispositivo_ConConceptoIdValido_ResuelveTarifaSinDependerDeClave() {
                UUID conceptoId = UUID.randomUUID();
                com.gotremi.modules.condominio.entity.CatalogoConceptoEntity concepto = com.gotremi.modules.condominio.entity.CatalogoConceptoEntity
                                .builder()
                                .id(conceptoId)
                                .tenantId(tenantId)
                                .clave("CONTROL_PORTON")
                                .nombre("Control Portón Eléctrico")
                                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                                .montoBase(BigDecimal.valueOf(350))
                                .permiteSolicitudResidente(true)
                                .activo(true)
                                .build();

                when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId()))
                                .thenReturn(Optional.of(casaEntity));
                when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                                eq(tenantId), eq(usuarioId), eq(casaEntity.getId()), any())).thenReturn(true);
                when(catalogoConceptoRepository.findByTenantIdAndId(tenantId, conceptoId))
                                .thenReturn(Optional.of(concepto));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> {
                        SolicitudDispositivoEntity s = i.getArgument(0);
                        s.setId(UUID.randomUUID());
                        return s;
                });

                SolicitudDispositivoRequestDTO req = SolicitudDispositivoRequestDTO.builder()
                                .casaId(casaEntity.getId())
                                .tipoDispositivo(TipoDispositivoAcceso.CONTROL_REMOTO_PORTON)
                                .conceptoId(conceptoId)
                                .cantidad(2)
                                .costoUnitario(null)
                                .motivo("Controles adicionales")
                                .build();

                SolicitudDispositivoResponseDTO res = accesoService.solicitarDispositivo(req, tenantId, usuarioId,
                                false);

                assertEquals(BigDecimal.valueOf(350), res.getCostoUnitario());
                assertEquals(BigDecimal.valueOf(700), res.getMontoTotal());
        }

        @Test
        @DisplayName("Solicitar dispositivo con conceptoId bloquea conceptos de otro TipoCargo o no habilitados para residente")
        void solicitarDispositivo_ConConceptoIdInvalidoORestringido_Bloquea() {
                UUID conceptoMantenimientoId = UUID.randomUUID();
                com.gotremi.modules.condominio.entity.CatalogoConceptoEntity conceptoMantenimiento = com.gotremi.modules.condominio.entity.CatalogoConceptoEntity
                                .builder()
                                .id(conceptoMantenimientoId)
                                .tenantId(tenantId)
                                .tipoCargo(TipoCargo.MTTO)
                                .permiteSolicitudResidente(true)
                                .activo(true)
                                .build();

                when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId()))
                                .thenReturn(Optional.of(casaEntity));
                when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                                eq(tenantId), eq(usuarioId), eq(casaEntity.getId()), any())).thenReturn(true);
                when(catalogoConceptoRepository.findByTenantIdAndId(tenantId, conceptoMantenimientoId))
                                .thenReturn(Optional.of(conceptoMantenimiento));

                SolicitudDispositivoRequestDTO reqTipoMal = SolicitudDispositivoRequestDTO.builder()
                                .casaId(casaEntity.getId())
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .conceptoId(conceptoMantenimientoId)
                                .cantidad(1)
                                .build();

                CondominioException exTipo = assertThrows(CondominioException.class,
                                () -> accesoService.solicitarDispositivo(reqTipoMal, tenantId, usuarioId, false));
                assertEquals(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS, exTipo.getErrorCode());

                UUID conceptoSoloAdminId = UUID.randomUUID();
                com.gotremi.modules.condominio.entity.CatalogoConceptoEntity conceptoSoloAdmin = com.gotremi.modules.condominio.entity.CatalogoConceptoEntity
                                .builder()
                                .id(conceptoSoloAdminId)
                                .tenantId(tenantId)
                                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                                .permiteSolicitudResidente(false)
                                .activo(true)
                                .build();
                when(catalogoConceptoRepository.findByTenantIdAndId(tenantId, conceptoSoloAdminId))
                                .thenReturn(Optional.of(conceptoSoloAdmin));

                SolicitudDispositivoRequestDTO reqNoRes = SolicitudDispositivoRequestDTO.builder()
                                .casaId(casaEntity.getId())
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .conceptoId(conceptoSoloAdminId)
                                .cantidad(1)
                                .build();

                CondominioException exRes = assertThrows(CondominioException.class,
                                () -> accesoService.solicitarDispositivo(reqNoRes, tenantId, usuarioId, false));
                assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, exRes.getErrorCode());
        }

        @Test
        @DisplayName("Solicitar dispositivo sin conceptoId resuelve alias existentes (CONTROL_PORTON para CONTROL_REMOTO_PORTON)")
        void solicitarDispositivo_SinConceptoId_ResuelveAliasControlPorton() {
                com.gotremi.modules.condominio.entity.CatalogoConceptoEntity conceptoAlias = com.gotremi.modules.condominio.entity.CatalogoConceptoEntity
                                .builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .clave("CONTROL_PORTON")
                                .montoBase(BigDecimal.valueOf(420))
                                .activo(true)
                                .build();

                when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId()))
                                .thenReturn(Optional.of(casaEntity));
                when(catalogoConceptoRepository.findByTenantIdAndClave(tenantId, "CONTROL_REMOTO_PORTON"))
                                .thenReturn(Optional.empty());
                when(catalogoConceptoRepository.findByTenantIdAndClave(tenantId, "CONTROL_PORTON"))
                                .thenReturn(Optional.of(conceptoAlias));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> {
                        SolicitudDispositivoEntity s = i.getArgument(0);
                        s.setId(UUID.randomUUID());
                        return s;
                });

                SolicitudDispositivoRequestDTO req = new SolicitudDispositivoRequestDTO(
                                casaEntity.getId(), TipoDispositivoAcceso.CONTROL_REMOTO_PORTON, 1, BigDecimal.TEN,
                                "Alias");

                SolicitudDispositivoResponseDTO res = accesoService.solicitarDispositivo(req, tenantId, usuarioId,
                                true);

                assertEquals(BigDecimal.valueOf(420), res.getCostoUnitario());
                assertEquals(BigDecimal.valueOf(420), res.getMontoTotal());
        }

        @Test
        @DisplayName("Notificación + WebSocket: nueva solicitud notifica a ADMIN con accionUrl de bandeja")
        void solicitarDispositivo_DespachaNotificacionAAdmin() {
                SolicitudDispositivoRequestDTO request = new SolicitudDispositivoRequestDTO(
                                casaEntity.getId(),
                                TipoDispositivoAcceso.TAG_RFID_VEHICULAR,
                                1,
                                BigDecimal.valueOf(200),
                                "Vehículo nuevo");

                when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId()))
                                .thenReturn(Optional.of(casaEntity));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> {
                        SolicitudDispositivoEntity s = i.getArgument(0);
                        s.setId(UUID.randomUUID());
                        return s;
                });

                accesoService.solicitarDispositivo(request, tenantId, usuarioId, true);

                ArgumentCaptor<NotificationRequestDTO> captor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
                verify(notificationService, times(1)).sendNotification(captor.capture(), eq(tenantId), eq("SYSTEM"));
                NotificationRequestDTO notif = captor.getValue();

                assertNull(notif.getUsuarioDestinoId());
                assertEquals("ADMIN", notif.getRolDestino());
                assertEquals(Boolean.FALSE, notif.getEsBroadcast());
                assertEquals("WEBSOCKET", notif.getCanal());
                assertEquals(TipoNotificacion.SOLICITUD.name(), notif.getTipo());
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_NUEVA.name(),
                                notif.getMetadatos().get("codigoEvento"));
                assertEquals("/accesos/gestion?tab=solicitudes", notif.getMetadatos().get("accionUrl"));
                assertEquals("NAVIGATE", notif.getMetadatos().get("accionTipo"));
        }

        @Test
        @DisplayName("Notificación + WebSocket: aprobar o rechazar solicitud notifica al solicitante con accionUrl /accesos/mis-accesos")
        void resolverSolicitudDispositivo_NotificaASolicitanteAprobadaYRechazada() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .cantidad(1)
                                .costoUnitario(BigDecimal.valueOf(150))
                                .montoTotal(BigDecimal.valueOf(150))
                                .estatus(EstatusSolicitudDispositivo.SOLICITADO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

                CargoCasaResponseDTO mockCargo = new CargoCasaResponseDTO(
                                UUID.randomUUID(), tenantId, casaEntity.getId(), casaEntity.getNumeroIdentificador(),
                                TipoCargo.SOLICITUD_TAG, solicitudId, "Solicitud 1 TAG", 2026, 12,
                                BigDecimal.valueOf(150), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.valueOf(150),
                                BigDecimal.ZERO, BigDecimal.valueOf(150), LocalDate.now(), LocalDate.now().plusDays(10),
                                EstatusCargo.PENDIENTE, OffsetDateTime.now());
                when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), any())).thenReturn(mockCargo);

                UUID adminId = UUID.randomUUID();
                accesoService.resolverSolicitudDispositivo(solicitudId,
                                new AprobacionSolicitudDispositivoDTO(true, null), tenantId, adminId);

                solicitud.setEstatus(EstatusSolicitudDispositivo.SOLICITADO);
                accesoService.resolverSolicitudDispositivo(solicitudId,
                                new AprobacionSolicitudDispositivoDTO(false, "Sin documentación"), tenantId, adminId);

                ArgumentCaptor<NotificationRequestDTO> captor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
                verify(notificationService, times(2)).sendNotification(captor.capture(), eq(tenantId), eq("SYSTEM"));
                List<NotificationRequestDTO> envios = captor.getAllValues();

                NotificationRequestDTO aprobada = envios.get(0);
                assertEquals(usuarioId.toString(), aprobada.getUsuarioDestinoId());
                assertNull(aprobada.getRolDestino());
                assertEquals(TipoNotificacion.SUCCESS.name(), aprobada.getTipo());
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_APROBADA.name(),
                                aprobada.getMetadatos().get("codigoEvento"));
                assertEquals("/cuentas/mi-cuenta?cargoId=" + mockCargo.id(), aprobada.getMetadatos().get("accionUrl"));
                assertEquals("Ir a Pagar", aprobada.getMetadatos().get("accionTexto"));

                NotificationRequestDTO rechazada = envios.get(1);
                assertEquals(usuarioId.toString(), rechazada.getUsuarioDestinoId());
                assertNull(rechazada.getRolDestino());
                assertEquals(TipoNotificacion.ERROR.name(), rechazada.getTipo());
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_RECHAZADA.name(),
                                rechazada.getMetadatos().get("codigoEvento"));
                assertEquals("Sin documentación", rechazada.getMetadatos().get("motivoRechazo"));
                assertEquals("/accesos/mis-accesos", rechazada.getMetadatos().get("accionUrl"));
        }

        @Test
        @DisplayName("Notificación + WebSocket: cancelación enruta a ADMIN si cancela residente y al solicitante si cancela ADMIN")
        void cancelarSolicitudDispositivo_EnrutaDinamicamenteSegunActor() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .tipoDispositivo(TipoDispositivoAcceso.CONTROL_REMOTO_PORTON)
                                .cantidad(1)
                                .costoUnitario(BigDecimal.valueOf(300))
                                .montoTotal(BigDecimal.valueOf(300))
                                .estatus(EstatusSolicitudDispositivo.SOLICITADO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

                // 1. Cancela el mismo residente -> notifica a ADMIN
                accesoService.cancelarSolicitudDispositivo(solicitudId, "Ya no lo necesito", tenantId, usuarioId,
                                false);

                // 2. Cancela un administrador -> notifica al residente solicitante
                solicitud.setEstatus(EstatusSolicitudDispositivo.SOLICITADO);
                UUID adminId = UUID.randomUUID();
                accesoService.cancelarSolicitudDispositivo(solicitudId, "Error de captura", tenantId, adminId, true);

                ArgumentCaptor<NotificationRequestDTO> captor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
                verify(notificationService, times(2)).sendNotification(captor.capture(), eq(tenantId), eq("SYSTEM"));
                List<NotificationRequestDTO> envios = captor.getAllValues();

                NotificationRequestDTO cancelPorResidente = envios.get(0);
                assertNull(cancelPorResidente.getUsuarioDestinoId());
                assertEquals("ADMIN", cancelPorResidente.getRolDestino());
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_CANCELADA.name(),
                                cancelPorResidente.getMetadatos().get("codigoEvento"));
                assertEquals("/accesos/gestion?tab=solicitudes", cancelPorResidente.getMetadatos().get("accionUrl"));

                NotificationRequestDTO cancelPorAdmin = envios.get(1);
                assertEquals(usuarioId.toString(), cancelPorAdmin.getUsuarioDestinoId());
                assertNull(cancelPorAdmin.getRolDestino());
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_CANCELADA.name(),
                                cancelPorAdmin.getMetadatos().get("codigoEvento"));
                assertEquals("/accesos/mis-accesos", cancelPorAdmin.getMetadatos().get("accionUrl"));
        }

        @Test
        @DisplayName("Notificación + WebSocket: entrega física y pago sincronizado notifican según contrato")
        void entregarYPagoSincronizado_DespachanNotificacionesConEventosDedicados() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_VEHICULAR)
                                .cantidad(1)
                                .montoTotal(BigDecimal.valueOf(250))
                                .estatus(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

                CargoCasaEntity cargoPagado = CargoCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                                .idReferencia(solicitudId)
                                .estatus(EstatusCargo.PAGADO)
                                .build();

                AccesoDispositivoServiceImpl.sincronizarSolicitudPagadaSiAplica(
                                solicitudRepository, notificationService, cargoPagado, UUID.randomUUID());

                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, "TAG-999"))
                                .thenReturn(Optional.empty());
                when(accesoRepository.save(any(AccesoDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

                accesoService.entregarSolicitudDispositivo(
                                solicitudId,
                                new EntregaSolicitudDispositivoRequestDTO(List.of("TAG-999"), "Camioneta"),
                                tenantId,
                                UUID.randomUUID());

                ArgumentCaptor<NotificationRequestDTO> captor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
                verify(notificationService, times(3)).sendNotification(captor.capture(), eq(tenantId), eq("SYSTEM"));
                List<NotificationRequestDTO> envios = captor.getAllValues();

                NotificationRequestDTO pagadaAdmin = envios.get(0);
                assertEquals("ADMIN", pagadaAdmin.getRolDestino());
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_PAGADA.name(),
                                pagadaAdmin.getMetadatos().get("codigoEvento"));
                assertEquals("/accesos/gestion?tab=solicitudes", pagadaAdmin.getMetadatos().get("accionUrl"));

                NotificationRequestDTO pagadaResidente = envios.get(1);
                assertEquals(usuarioId.toString(), pagadaResidente.getUsuarioDestinoId());
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_PAGADA.name(),
                                pagadaResidente.getMetadatos().get("codigoEvento"));
                assertEquals("/accesos/mis-accesos", pagadaResidente.getMetadatos().get("accionUrl"));

                NotificationRequestDTO entregada = envios.get(2);
                assertEquals(usuarioId.toString(), entregada.getUsuarioDestinoId());
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_ENTREGADA.name(),
                                entregada.getMetadatos().get("codigoEvento"));
                assertEquals("/accesos/mis-accesos", entregada.getMetadatos().get("accionUrl"));
                assertEquals(1, entregada.getMetadatos().get("dispositivosActivados"));
        }

        @Test
        @DisplayName("Filtros por casa: valida pertenencia anti-IDOR y filtra por tipoDispositivo, estatus y search")
        void listarDispositivosPorCasa_ConFiltrosAvanzados_ValidaPertenenciaYUsaSpecification() {
                Pageable pageable = PageRequest.of(0, 50);
                AccesoDispositivoEntity dispositivo = AccesoDispositivoEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .tipoDispositivo(TipoDispositivoAcceso.CONTROL_REMOTO_PORTON)
                                .numeroSerieCodigo("CTRL-5544")
                                .estatus(EstatusDispositivo.ACTIVO)
                                .build();

                when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                                eq(tenantId), eq(usuarioId), eq(casaEntity.getId()), any()))
                                .thenReturn(true);
                when(accesoRepository.findAll(ArgumentMatchers.<Specification<AccesoDispositivoEntity>>any(), eq(pageable)))
                                .thenReturn(new PageImpl<>(List.of(dispositivo), pageable, 1));

                Page<AccesoDispositivoDTO> page = accesoService.listarDispositivosPorCasa(
                                casaEntity.getId(),
                                TipoDispositivoAcceso.CONTROL_REMOTO_PORTON,
                                EstatusDispositivo.ACTIVO,
                                "CTRL",
                                tenantId,
                                usuarioId,
                                false,
                                pageable);

                assertEquals(1, page.getTotalElements());
                assertEquals(TipoDispositivoAcceso.CONTROL_REMOTO_PORTON,
                                page.getContent().get(0).getTipoDispositivo());
                verify(usuarioCasaRepository, times(1))
                                .existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(eq(tenantId),
                                                eq(usuarioId), eq(casaEntity.getId()), any());
                verify(accesoRepository, times(1)).findAll(ArgumentMatchers.<Specification<AccesoDispositivoEntity>>any(), eq(pageable));
        }

        @Test
        @DisplayName("Mis solicitudes: filtra por casaId, tipoDispositivo, estatus, fechas y search usando Specification")
        void listarMisSolicitudes_ConFiltrosAvanzados_UsaSpecification() {
                Pageable pageable = PageRequest.of(0, 10);
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .cantidad(1)
                                .costoUnitario(BigDecimal.valueOf(120))
                                .montoTotal(BigDecimal.valueOf(120))
                                .estatus(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO)
                                .build();

                when(solicitudRepository.findAll(ArgumentMatchers.<Specification<SolicitudDispositivoEntity>>any(), eq(pageable)))
                                .thenReturn(new PageImpl<>(List.of(solicitud), pageable, 1));

                Page<SolicitudDispositivoResponseDTO> page = accesoService.listarMisSolicitudes(
                                casaEntity.getId(),
                                TipoDispositivoAcceso.TAG_RFID_PEATONAL,
                                EstatusSolicitudDispositivo.APROBADO_PARA_PAGO,
                                LocalDate.of(2026, 12, 1),
                                LocalDate.of(2026, 12, 9),
                                "C-303",
                                tenantId,
                                usuarioId,
                                pageable);

                assertEquals(1, page.getTotalElements());
                assertEquals(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO, page.getContent().get(0).getEstatus());
                verify(solicitudRepository, times(1)).findAll(ArgumentMatchers.<Specification<SolicitudDispositivoEntity>>any(), eq(pageable));
        }

        @Test
        @DisplayName("Mis solicitudes: rechaza rango de fechas invertido (fechaDesde > fechaHasta)")
        void listarMisSolicitudes_RangoFechasInvalido_LanzaExcepcion() {
                Pageable pageable = PageRequest.of(0, 10);

                CondominioException ex = assertThrows(CondominioException.class,
                                () -> accesoService.listarMisSolicitudes(
                                                null,
                                                null,
                                                null,
                                                LocalDate.of(2026, 12, 10),
                                                LocalDate.of(2026, 12, 1),
                                                null,
                                                tenantId,
                                                usuarioId,
                                                pageable));

                assertEquals(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS, ex.getErrorCode());
                verify(solicitudRepository, never()).findAll(ArgumentMatchers.<Specification<SolicitudDispositivoEntity>>any(), any(Pageable.class));
        }

        @Test
        @DisplayName("Entrega física: informa todos los números de serie ya asignados en el condominio sin guardar parcialmente")
        void entregarSolicitudDispositivo_SeriesYaRegistradas_InformaSeriesEnError() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .cantidad(4)
                                .estatus(EstatusSolicitudDispositivo.PAGADO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));
                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, "021-5500505553"))
                                .thenReturn(Optional.empty());
                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, "024-5500505553"))
                                .thenReturn(Optional
                                                .of(AccesoDispositivoEntity.builder().id(UUID.randomUUID()).build()));
                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, "023-5500505553"))
                                .thenReturn(Optional.empty());
                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, "025-5500505553"))
                                .thenReturn(Optional
                                                .of(AccesoDispositivoEntity.builder().id(UUID.randomUUID()).build()));

                EntregaSolicitudDispositivoRequestDTO req = new EntregaSolicitudDispositivoRequestDTO(
                                List.of("021-5500505553", "024-5500505553", "023-5500505553", "025-5500505553"),
                                "Tags personales");

                CondominioException ex = assertThrows(CondominioException.class,
                                () -> accesoService.entregarSolicitudDispositivo(solicitudId, req, tenantId,
                                                usuarioId));

                assertEquals(CondominioErrorCode.ERR_DISP_DUPLICADO, ex.getErrorCode());
                assertTrue(ex.getMessage().contains("024-5500505553"));
                assertTrue(ex.getMessage().contains("025-5500505553"));
                verify(accesoRepository, never()).save(any(AccesoDispositivoEntity.class));
                verify(solicitudRepository, never()).save(any(SolicitudDispositivoEntity.class));
        }

        @Test
        @DisplayName("Entrega física: informa números de serie repetidos dentro del mismo payload sin guardar")
        void entregarSolicitudDispositivo_SeriesRepetidasEnPayload_InformaSerieEnError() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .cantidad(3)
                                .estatus(EstatusSolicitudDispositivo.PAGADO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));
                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(eq(tenantId), anyString()))
                                .thenReturn(Optional.empty());

                EntregaSolicitudDispositivoRequestDTO req = new EntregaSolicitudDispositivoRequestDTO(
                                List.of("021-5500505553", "024-5500505553", "024-5500505553"),
                                "Tags personales");

                CondominioException ex = assertThrows(CondominioException.class,
                                () -> accesoService.entregarSolicitudDispositivo(solicitudId, req, tenantId,
                                                usuarioId));

                assertEquals(CondominioErrorCode.ERR_DISP_DUPLICADO, ex.getErrorCode());
                assertTrue(ex.getMessage().contains("024-5500505553"));
                verify(accesoRepository, never()).save(any(AccesoDispositivoEntity.class));
        }

        @Test
        @DisplayName("Cancelación post-aprobación: residente NO puede cancelar en APROBADO_PARA_PAGO ni PAGADO")
        void cancelarSolicitudDispositivo_ResidenteEnAprobadoOPagado_Bloqueado() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .cantidad(1)
                                .estatus(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO)
                                .cargoCasaId(UUID.randomUUID())
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));

                CondominioException exAprobado = assertThrows(CondominioException.class,
                                () -> accesoService.cancelarSolicitudDispositivo(solicitudId, "Ya no lo quiero",
                                                tenantId, usuarioId, false));
                assertEquals(CondominioErrorCode.ERR_DISP_SOLICITUD_NO_CANCELABLE, exAprobado.getErrorCode());

                solicitud.setEstatus(EstatusSolicitudDispositivo.PAGADO);
                CondominioException exPagado = assertThrows(CondominioException.class,
                                () -> accesoService.cancelarSolicitudDispositivo(solicitudId, "Ya no lo quiero",
                                                tenantId, usuarioId, false));
                assertEquals(CondominioErrorCode.ERR_DISP_SOLICITUD_NO_CANCELABLE, exPagado.getErrorCode());

                verify(cargoCasaService, never()).cancelarCargo(any(), any(), any(), any());
        }

        @Test
        @DisplayName("Cancelación post-aprobación: Admin puede cancelar en APROBADO_PARA_PAGO y PAGADO cancelando cargo y notificando")
        void cancelarSolicitudDispositivo_AdminEnAprobadoYPagado_CancelaCargoYNotifica() {
                UUID solicitudId = UUID.randomUUID();
                UUID cargoId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();

                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .tipoDispositivo(TipoDispositivoAcceso.CONTROL_REMOTO_PORTON)
                                .cantidad(1)
                                .estatus(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO)
                                .cargoCasaId(cargoId)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

                SolicitudDispositivoResponseDTO res1 = accesoService.cancelarSolicitudDispositivo(
                                solicitudId, "Residente desistió", tenantId, adminId, true);
                assertEquals(EstatusSolicitudDispositivo.CANCELADO, res1.getEstatus());

                solicitud.setEstatus(EstatusSolicitudDispositivo.PAGADO);
                SolicitudDispositivoResponseDTO res2 = accesoService.cancelarSolicitudDispositivo(
                                solicitudId, "Devolución a saldo a favor", tenantId, adminId, true);
                assertEquals(EstatusSolicitudDispositivo.CANCELADO, res2.getEstatus());

                verify(cargoCasaService, times(2)).cancelarCargo(eq(cargoId), eq(tenantId), eq(adminId), anyString());
                verify(notificationService, times(2)).sendNotification(any(NotificationRequestDTO.class), eq(tenantId),
                                eq("SYSTEM"));
        }

        @Test
        @DisplayName("Cancelación: nadie puede cancelar una solicitud ya ENTREGADA")
        void cancelarSolicitudDispositivo_YaEntregada_BloqueadoInclusoAdmin() {
                UUID solicitudId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .estatus(EstatusSolicitudDispositivo.ENTREGADO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));

                CondominioException ex = assertThrows(CondominioException.class,
                                () -> accesoService.cancelarSolicitudDispositivo(solicitudId, "Intento tardío",
                                                tenantId, UUID.randomUUID(), true));
                assertEquals(CondominioErrorCode.ERR_DISP_SOLICITUD_NO_CANCELABLE, ex.getErrorCode());
                verify(cargoCasaService, never()).cancelarCargo(any(), any(), any(), any());
        }

        @Test
        @DisplayName("Sincronización bidireccional: cancelar cargo SOLICITUD_TAG cancela solicitud pendiente pero ignora ENTREGADO")
        void sincronizarSolicitudCanceladaSiAplica_CancelaPendienteEIgnoraEntregado() {
                UUID solicitudId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();
                SolicitudDispositivoEntity solicitud = SolicitudDispositivoEntity.builder()
                                .id(solicitudId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_VEHICULAR)
                                .cantidad(1)
                                .estatus(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO)
                                .build();

                CargoCasaEntity cargo = CargoCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                                .idReferencia(solicitudId)
                                .estatus(EstatusCargo.CANCELADO)
                                .build();

                when(solicitudRepository.findByTenantIdAndId(tenantId, solicitudId)).thenReturn(Optional.of(solicitud));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

                AccesoDispositivoServiceImpl.sincronizarSolicitudCanceladaSiAplica(
                                solicitudRepository, notificationService, cargo, adminId,
                                "Cargo cancelado en Finanzas");

                assertEquals(EstatusSolicitudDispositivo.CANCELADO, solicitud.getEstatus());
                verify(solicitudRepository, times(1)).save(solicitud);

                ArgumentCaptor<NotificationRequestDTO> captor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
                verify(notificationService, times(1)).sendNotification(captor.capture(), eq(tenantId), eq("SYSTEM"));
                assertEquals(CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_CANCELADA.name(),
                                captor.getValue().getMetadatos().get("codigoEvento"));
                assertEquals("/accesos/mis-accesos", captor.getValue().getMetadatos().get("accionUrl"));

                // Si ya estaba ENTREGADO, no debe sobrescribirse
                solicitud.setEstatus(EstatusSolicitudDispositivo.ENTREGADO);
                AccesoDispositivoServiceImpl.sincronizarSolicitudCanceladaSiAplica(
                                solicitudRepository, notificationService, cargo, adminId, "No debe cambiar");
                assertEquals(EstatusSolicitudDispositivo.ENTREGADO, solicitud.getEstatus());
                verify(solicitudRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("Integración Inventario: solicitar reserva, rechazar/cancelar libera, entregar consume y alta directa respeta descontarInventario")
        void integracionInventarioEnFlujosDeAcceso() {
                UUID conceptoTagId = UUID.randomUUID();
                UUID conceptoPortonId = UUID.randomUUID();
                com.gotremi.modules.condominio.entity.CatalogoConceptoEntity conceptoPorton = com.gotremi.modules.condominio.entity.CatalogoConceptoEntity
                                .builder()
                                .id(conceptoPortonId)
                                .tenantId(tenantId)
                                .clave("CONTROL_PORTON")
                                .nombre("Control Portón")
                                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                                .montoBase(BigDecimal.valueOf(300))
                                .permiteSolicitudResidente(true)
                                .requiereInventario(true)
                                .activo(true)
                                .build();

                when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId()))
                                .thenReturn(Optional.of(casaEntity));
                when(accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(eq(tenantId), anyString()))
                                .thenReturn(Optional.empty());
                when(accesoRepository.save(any(AccesoDispositivoEntity.class))).thenAnswer(i -> {
                        AccesoDispositivoEntity e = i.getArgument(0);
                        e.setId(UUID.randomUUID());
                        return e;
                });

                // 1. Alta directa con descontarInventario = false (migración histórica) no
                // descuenta
                AccesoDispositivoDTO historico = AccesoDispositivoDTO.builder()
                                .casaId(casaEntity.getId())
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .conceptoId(conceptoTagId)
                                .numeroSerieCodigo("HIST-001")
                                .descontarInventario(false)
                                .build();
                accesoService.asignarDispositivo(historico, tenantId, usuarioId);
                verify(inventarioDispositivoService, never()).descontarPorAsignacionDirecta(any(), any(), any(), any());

                // 2. Alta directa normal (default true) sí descuenta usando conceptoId
                AccesoDispositivoDTO nuevo = AccesoDispositivoDTO.builder()
                                .casaId(casaEntity.getId())
                                .tipoDispositivo(TipoDispositivoAcceso.TAG_RFID_PEATONAL)
                                .conceptoId(conceptoTagId)
                                .numeroSerieCodigo("NEW-001")
                                .build();
                accesoService.asignarDispositivo(nuevo, tenantId, usuarioId);
                verify(inventarioDispositivoService, times(1))
                                .descontarPorAsignacionDirecta(eq(tenantId), eq(conceptoTagId), any(), eq(usuarioId));

                // 3. Solicitud reserva stock del concepto al crearse
                when(catalogoConceptoRepository.findByTenantIdAndId(tenantId, conceptoPortonId))
                                .thenReturn(Optional.of(conceptoPorton));
                when(solicitudRepository.save(any(SolicitudDispositivoEntity.class))).thenAnswer(i -> {
                        SolicitudDispositivoEntity s = i.getArgument(0);
                        if (s.getId() == null)
                                s.setId(UUID.randomUUID());
                        return s;
                });
                SolicitudDispositivoRequestDTO reqSol = SolicitudDispositivoRequestDTO.builder()
                                .casaId(casaEntity.getId())
                                .tipoDispositivo(TipoDispositivoAcceso.CONTROL_REMOTO_PORTON)
                                .conceptoId(conceptoPortonId)
                                .cantidad(2)
                                .motivo("Portón")
                                .build();
                SolicitudDispositivoResponseDTO creada = accesoService.solicitarDispositivo(reqSol, tenantId, usuarioId,
                                true);
                assertEquals(conceptoPortonId, creada.getConceptoId());
                verify(inventarioDispositivoService, times(1))
                                .reservarStockPorSolicitud(tenantId, conceptoPortonId, 2, creada.getId(), usuarioId);

                // 4. Rechazo libera la reserva
                SolicitudDispositivoEntity solEntity = SolicitudDispositivoEntity.builder()
                                .id(creada.getId())
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(usuarioId)
                                .tipoDispositivo(TipoDispositivoAcceso.CONTROL_REMOTO_PORTON)
                                .conceptoId(conceptoPortonId)
                                .cantidad(2)
                                .estatus(EstatusSolicitudDispositivo.SOLICITADO)
                                .build();
                when(solicitudRepository.findByTenantIdAndId(tenantId, creada.getId()))
                                .thenReturn(Optional.of(solEntity));
                accesoService.resolverSolicitudDispositivo(creada.getId(),
                                new AprobacionSolicitudDispositivoDTO(false, "Sin datos"), tenantId, usuarioId);
                verify(inventarioDispositivoService, times(1))
                                .liberarReservaPorCancelacion(tenantId, conceptoPortonId, 2, creada.getId(), usuarioId,
                                                "Sin datos");

                // 5. Entrega consume la reserva
                solEntity.setEstatus(EstatusSolicitudDispositivo.PAGADO);
                accesoService.entregarSolicitudDispositivo(creada.getId(), null, tenantId, usuarioId);
                verify(inventarioDispositivoService, times(1))
                                .consumirReservaPorEntrega(tenantId, conceptoPortonId, 2, creada.getId(), usuarioId);
        }
}
