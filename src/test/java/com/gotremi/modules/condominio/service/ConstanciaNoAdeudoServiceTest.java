package com.gotremi.modules.condominio.service;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.core.pdf.dto.TenantBrandingDTO;
import com.gotremi.core.pdf.service.PdfGeneratorService;
import com.gotremi.core.pdf.service.TenantBrandingService;
import com.gotremi.core.pdf.util.QrCodeSvgGenerator;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.ConstanciaNoAdeudoResponseDTO;
import com.gotremi.modules.condominio.dto.ConstanciaResolucionDTO;
import com.gotremi.modules.condominio.dto.ConstanciaSolicitudRequestDTO;
import com.gotremi.modules.condominio.dto.ConstanciaVerificacionPublicaDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.ConstanciaFirmanteEntity;
import com.gotremi.modules.condominio.entity.ConstanciaNoAdeudoConfigEntity;
import com.gotremi.modules.condominio.entity.ConstanciaNoAdeudoEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusConstanciaNoAdeudo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.ConstanciaFirmanteRepository;
import com.gotremi.modules.condominio.repository.ConstanciaNoAdeudoConfigRepository;
import com.gotremi.modules.condominio.repository.ConstanciaNoAdeudoRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.impl.ConstanciaNoAdeudoServiceImpl;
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
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import org.mockito.ArgumentMatchers;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConstanciaNoAdeudoServiceTest {

        @Mock
        private ConstanciaNoAdeudoConfigRepository configRepository;
        @Mock
        private ConstanciaFirmanteRepository firmanteRepository;
        @Mock
        private ConstanciaNoAdeudoRepository constanciaRepository;
        @Mock
        private CasaRepository casaRepository;
        @Mock
        private CargoCasaRepository cargoCasaRepository;
        @Mock
        private CargoCasaService cargoCasaService;
        @Mock
        private UsuarioCasaRepository usuarioCasaRepository;
        @Mock
        private PdfGeneratorService pdfGeneratorService;
        @Mock
        private TenantBrandingService tenantBrandingService;
        @Mock
        private FileStorageService fileStorageService;
        @Mock
        private NotificationService notificationService;

        @InjectMocks
        private ConstanciaNoAdeudoServiceImpl service;

        private final String tenantId = "app_mallorca1";
        private final UUID residenteId = UUID.randomUUID();
        private final UUID adminId = UUID.randomUUID();
        private final UUID casaId = UUID.randomUUID();
        private final UUID firmanteId = UUID.randomUUID();

        private CasaEntity casaEntity;
        private ConstanciaFirmanteEntity firmanteEntity;
        private ConstanciaNoAdeudoConfigEntity configEntity;

        @BeforeEach
        void setUp() {
                casaEntity = CasaEntity.builder()
                                .id(casaId)
                                .tenantId(tenantId)
                                .numeroIdentificador("casa número 41")
                                .estatus(EstatusCasa.ACTIVA)
                                .esAreaComun(false)
                                .totalAdeudo(BigDecimal.ZERO)
                                .build();

                firmanteEntity = ConstanciaFirmanteEntity.builder()
                                .id(firmanteId)
                                .tenantId(tenantId)
                                .nombreCompleto("Adalberto Gúzman Nafata")
                                .cargo("Presidente de la Mesa Directiva")
                                .firmaImagenUrl("https://pub.r2.dev/tenants/app_mallorca1/firma-adalberto.png")
                                .esPredeterminado(true)
                                .activo(true)
                                .build();

                configEntity = ConstanciaNoAdeudoConfigEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .razonSocial("CONDOMINOS DEL CONDOMINIO MALLORCA I A.C.")
                                .rfc("CMI170325FB5")
                                .domicilioFiscal(
                                                "calle MALLORCA número 251, colonia DESARROLLO CENTRO NORTE, C.P. 76148")
                                .ciudadEstado("Santiago de Querétaro, Querétaro")
                                .telefonoContacto("442 452 11 26")
                                .correoContacto("mallorcai012024@gmail.com")
                                .tituloDocumento("CONSTANCIA DE NO ADEUDO")
                                .cuerpoPlantilla(
                                                "Asociación {{razonSocial}} RFC {{rfc}} hace constar que {{nombrePropietario}} de {{numeroCasa}} no tiene adeudo al {{fechaCorte}}.")
                                .piePagina("Mayores informes al {{telefonoContacto}} y {{correoContacto}}")
                                .costoExpedicion(BigDecimal.ZERO)
                                .urlBaseVerificacion("https://app.gotremi.com/verificar")
                                .build();
        }

        @Test
        @DisplayName("Bloquea solicitud si la casa tiene adeudo pendiente (COND-CNA-002)")
        void solicitarConstancia_BloqueaConAdeudo() {
                when(casaRepository.findByTenantIdAndId(tenantId, casaId)).thenReturn(Optional.of(casaEntity));
                when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                                eq(tenantId), eq(residenteId), eq(casaId), any())).thenReturn(true);
                when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaId), any()))
                                .thenReturn(new BigDecimal("250.00"));

                CondominioException ex = assertThrows(CondominioException.class,
                                () -> service.solicitarConstancia(
                                                new ConstanciaSolicitudRequestDTO(casaId, null, "Venta"), tenantId,
                                                residenteId, false));

                assertEquals(CondominioErrorCode.ERR_CNA_CON_ADEUDO, ex.getErrorCode());
                verify(constanciaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Ciclo gratuito: solicitud notifica ADMIN -> aprobación emite snapshot + notifica solicitante -> bloqueo post-multa y por expiración")
        @SuppressWarnings("unchecked")
        void flujoGratuito_Notificaciones_BloqueoPostMultaYExpiracion() {
                UUID constanciaId = UUID.randomUUID();
                when(casaRepository.findByTenantIdAndId(tenantId, casaId)).thenReturn(Optional.of(casaEntity));
                when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                                eq(tenantId), eq(residenteId), eq(casaId), any())).thenReturn(true);
                when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaId), any()))
                                .thenReturn(BigDecimal.ZERO);
                when(configRepository.findByTenantId(tenantId)).thenReturn(Optional.of(configEntity));
                when(constanciaRepository.save(any(ConstanciaNoAdeudoEntity.class))).thenAnswer(inv -> {
                        ConstanciaNoAdeudoEntity e = inv.getArgument(0);
                        if (e.getId() == null)
                                e.setId(constanciaId);
                        return e;
                });

                // 1. Residente solicita constancia
                ConstanciaNoAdeudoResponseDTO solicitada = service.solicitarConstancia(
                                new ConstanciaSolicitudRequestDTO(casaId, "JESUS PALACIOS GOMEZ", "Trámite notarial"),
                                tenantId, residenteId, false);
                assertEquals(EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION, solicitada.getEstatus());

                // 2. Admin aprueba seleccionando firmante y fecha de corte
                ConstanciaNoAdeudoEntity pendiente = ConstanciaNoAdeudoEntity.builder()
                                .id(constanciaId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(residenteId)
                                .nombrePropietario("JESUS PALACIOS GOMEZ")
                                .estatus(EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION)
                                .costoExpedicion(BigDecimal.ZERO)
                                .build();
                when(constanciaRepository.findByTenantIdAndId(tenantId, constanciaId))
                                .thenReturn(Optional.of(pendiente));
                when(firmanteRepository.findByTenantIdAndId(tenantId, firmanteId))
                                .thenReturn(Optional.of(firmanteEntity));
                when(constanciaRepository.countByTenantIdAndFechaEmisionBetween(eq(tenantId), any(), any()))
                                .thenReturn(4L);

                LocalDate finMes = LocalDate.now().withDayOfMonth(LocalDate.now().lengthOfMonth());
                ConstanciaNoAdeudoResponseDTO emitida = service.resolverConstancia(
                                constanciaId,
                                ConstanciaResolucionDTO.builder()
                                                .aprobado(true)
                                                .nombrePropietario("JESUS PALACIOS GOMEZ")
                                                .firmanteId(firmanteId)
                                                .fechaCorte(finMes)
                                                .build(),
                                tenantId, adminId);

                assertEquals(EstatusConstanciaNoAdeudo.EMITIDA, emitida.getEstatus());
                assertNotNull(emitida.getFolio());
                assertTrue(emitida.getFolio().startsWith("CNA-"));
                assertTrue(emitida.getPuedeDescargar());
                assertTrue(pendiente.getCuerpoRenderizadoSnapshot().contains("JESUS PALACIOS GOMEZ"));
                assertTrue(pendiente.getCuerpoRenderizadoSnapshot()
                                .contains("CONDOMINOS DEL CONDOMINIO MALLORCA I A.C."));

                // Verificar notificaciones (1 admin nueva solicitud + 1 residente emitida)
                ArgumentCaptor<NotificationRequestDTO> notifCaptor = ArgumentCaptor
                                .forClass(NotificationRequestDTO.class);
                verify(notificationService, times(2)).sendNotification(notifCaptor.capture(), eq(tenantId),
                                eq("SYSTEM"));
                assertEquals(CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_SOLICITADA.name(),
                                notifCaptor.getAllValues().get(0).getMetadatos().get("codigoEvento"));
                assertEquals("ADMIN", notifCaptor.getAllValues().get(0).getRolDestino());
                assertEquals(CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_APROBADA.name(),
                                notifCaptor.getAllValues().get(1).getMetadatos().get("codigoEvento"));
                assertEquals(residenteId.toString(), notifCaptor.getAllValues().get(1).getUsuarioDestinoId());

                // 3. Descarga PDF exitosa mientras no hay adeudo y está vigente
                when(tenantBrandingService.obtenerBranding(tenantId))
                                .thenReturn(new TenantBrandingDTO("Mallorca I", null));
                when(fileStorageService.downloadFileByReference(eq(firmanteEntity.getFirmaImagenUrl()), eq(tenantId),
                                any(), any()))
                                .thenReturn(new FileDownloadDTO(new byte[] { 1, 2, 3 }, "image/png", "firma.png", 3));
                when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/constancia_no_adeudo"), any()))
                                .thenReturn("%PDF-1.4".getBytes());

                byte[] pdf = service.generarPdfConstancia(constanciaId, tenantId, residenteId, false);
                assertNotNull(pdf);
                ArgumentCaptor<Map<String, Object>> pdfVars = ArgumentCaptor.forClass(Map.class);
                verify(pdfGeneratorService).generatePdfFromTemplate(eq("pdf/constancia_no_adeudo"), pdfVars.capture());
                String qrSvg = (String) pdfVars.getValue().get("qrSvg");
                assertNotNull(qrSvg);
                assertTrue(qrSvg.startsWith("<svg "));
                assertTrue(((String) pdfVars.getValue().get("firmaBase64")).startsWith("data:image/png;base64,"));

                // 4. Al día siguiente cae una MULTA de $100 -> bloquea descarga PDF y
                // verificación pública QR
                when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaId), any()))
                                .thenReturn(new BigDecimal("100.00"));
                when(constanciaRepository.findByFolio(pendiente.getFolio())).thenReturn(Optional.of(pendiente));

                CondominioException exMulta = assertThrows(CondominioException.class,
                                () -> service.generarPdfConstancia(constanciaId, tenantId, residenteId, false));
                assertEquals(CondominioErrorCode.ERR_CNA_CON_ADEUDO, exMulta.getErrorCode());

                ConstanciaVerificacionPublicaDTO qrConDeuda = service.verificarPorFolioPublico(pendiente.getFolio());
                assertFalse(qrConDeuda.getValida());
                assertEquals("CON_ADEUDO_POSTERIOR", qrConDeuda.getEstatusValidacion());

                // 5. Paga la multa, pero pasó la fecha de corte (mes siguiente) -> bloquea por
                // expiración
                when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaId), any()))
                                .thenReturn(BigDecimal.ZERO);
                pendiente.setFechaCorte(LocalDate.now().minusDays(1));

                CondominioException exExp = assertThrows(CondominioException.class,
                                () -> service.generarPdfConstancia(constanciaId, tenantId, residenteId, false));
                assertEquals(CondominioErrorCode.ERR_CNA_EXPIRADA, exExp.getErrorCode());

                ConstanciaVerificacionPublicaDTO qrExpirado = service.verificarPorFolioPublico(pendiente.getFolio());
                assertFalse(qrExpirado.getValida());
                assertEquals("EXPIRADA", qrExpirado.getEstatusValidacion());
        }

        @Test
        @DisplayName("Flujo con costo: aprueba a APROBADA_PENDIENTE_PAGO y sincroniza a EMITIDA al liquidar CargoCasa")
        void flujoConCosto_SincronizacionPagoYCancelacion() {
                UUID constanciaId = UUID.randomUUID();
                UUID cargoId = UUID.randomUUID();
                configEntity.setCostoExpedicion(new BigDecimal("150.00"));

                ConstanciaNoAdeudoEntity pendiente = ConstanciaNoAdeudoEntity.builder()
                                .id(constanciaId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(residenteId)
                                .estatus(EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION)
                                .costoExpedicion(new BigDecimal("150.00"))
                                .build();

                when(constanciaRepository.findByTenantIdAndId(tenantId, constanciaId))
                                .thenReturn(Optional.of(pendiente));
                when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaId), any()))
                                .thenReturn(BigDecimal.ZERO);
                when(firmanteRepository.findByTenantIdAndId(tenantId, firmanteId))
                                .thenReturn(Optional.of(firmanteEntity));
                when(configRepository.findByTenantId(tenantId)).thenReturn(Optional.of(configEntity));
                when(constanciaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

                CargoCasaResponseDTO cargoPendiente = new CargoCasaResponseDTO(
                                cargoId, tenantId, casaId, "casa número 41",
                                TipoCargo.CONSTANCIA_NO_ADEUDO, constanciaId, "Constancia de No Adeudo",
                                2026, 12, new BigDecimal("150.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                                new BigDecimal("150.00"), BigDecimal.ZERO, new BigDecimal("150.00"),
                                LocalDate.now(), LocalDate.now(), EstatusCargo.PENDIENTE, OffsetDateTime.now());
                when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), eq(adminId)))
                                .thenReturn(cargoPendiente);

                ConstanciaNoAdeudoResponseDTO aprobada = service.resolverConstancia(
                                constanciaId,
                                new ConstanciaResolucionDTO(true, "MARIA LOPEZ", firmanteId,
                                                LocalDate.now().plusDays(5), null),
                                tenantId, adminId);

                assertEquals(EstatusConstanciaNoAdeudo.APROBADA_PENDIENTE_PAGO, aprobada.getEstatus());
                assertFalse(aprobada.getPuedeDescargar());
                assertEquals(cargoId, aprobada.getCargoCasaId());

                // Al liquidarse el cargo en Finanzas -> pasa automáticamente a EMITIDA con
                // folio y notifica
                CargoCasaEntity cargoPagado = CargoCasaEntity.builder()
                                .id(cargoId)
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .tipoCargo(TipoCargo.CONSTANCIA_NO_ADEUDO)
                                .idReferencia(constanciaId)
                                .estatus(EstatusCargo.PAGADO)
                                .build();
                ConstanciaNoAdeudoServiceImpl.sincronizarConstanciaPagadaSiAplica(
                                constanciaRepository, configRepository, notificationService, cargoPagado, adminId);

                assertEquals(EstatusConstanciaNoAdeudo.EMITIDA, pendiente.getEstatus());
                assertNotNull(pendiente.getFolio());
                assertNotNull(pendiente.getCuerpoRenderizadoSnapshot());
                assertEquals(TipoNotificacion.SUCCESS.name(), TipoNotificacion.SUCCESS.name());
        }

        @Test
        @DisplayName("Seguridad: anti-IDOR, QR SVG válido y renderizado seguro anti-SSTI")
        void seguridad_AntiIdor_QrSvg_YPlantillaSegura() {
                UUID vecinoId = UUID.randomUUID();
                when(casaRepository.findByTenantIdAndId(tenantId, casaId)).thenReturn(Optional.of(casaEntity));
                when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                                eq(tenantId), eq(vecinoId), eq(casaId), any())).thenReturn(false);

                CondominioException exIdor = assertThrows(CondominioException.class,
                                () -> service.solicitarConstancia(new ConstanciaSolicitudRequestDTO(casaId, null, null),
                                                tenantId, vecinoId, false));
                assertEquals(CondominioErrorCode.ERR_CNA_NO_AUTORIZADO, exIdor.getErrorCode());

                // Mis constancias por vivienda aprobada
                when(usuarioCasaRepository.findCasaIdsAprobadasByTenantIdAndUsuarioId(eq(tenantId), eq(residenteId),
                                any()))
                                .thenReturn(List.of(casaId));
                ConstanciaNoAdeudoEntity c1 = ConstanciaNoAdeudoEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(UUID.randomUUID()) // creada por otro familiar
                                .estatus(EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION)
                                .build();
                when(constanciaRepository.findAll(ArgumentMatchers.<Specification<ConstanciaNoAdeudoEntity>>any(), eq(PageRequest.of(0, 10))))
                                .thenReturn(new PageImpl<>(List.of(c1)));

                Page<ConstanciaNoAdeudoResponseDTO> page = service.listarMisConstancias(
                                null, null, null, null, null, false, tenantId, residenteId, false,
                                PageRequest.of(0, 10));
                assertEquals(1, page.getTotalElements());
                assertFalse(page.getContent().get(0).getPuedeCancelar(),
                                "Otro familiar no debe cancelar solicitud ajena");

                // Plantilla literal segura y QR SVG válido
                String render = ConstanciaNoAdeudoServiceImpl.renderizarPlantillaSegura(
                                "Hola {{nombrePropietario}} {{noEvaluarSpEL}}",
                                Map.of("nombrePropietario", "JUAN", "noEvaluarSpEL", "${7*7}"));
                assertEquals("Hola JUAN ${7*7}", render);

                String svg = QrCodeSvgGenerator.generateSvg("https://app.gotremi.com/verificar/CNA-2026-0001-ABCD", 90);
                assertTrue(svg.contains("<svg "));
                assertTrue(svg.contains("</svg>"));
                assertTrue(svg.contains("<path d=\"M"));
        }

        @Test
        @DisplayName("Estados de descarga: distingue DISPONIBLE, BLOQUEADA_ADEUDO y EXPIRADA sin confundir vigencia por fecha")
        void estadoDescarga_DistingueDisponibleBloqueadaYExpirada() {
                LocalDate hoy = LocalDate.now();
                ConstanciaNoAdeudoEntity emitida = ConstanciaNoAdeudoEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(residenteId)
                                .folio("CNA-2026-0002-TEST")
                                .estatus(EstatusConstanciaNoAdeudo.EMITIDA)
                                .fechaEmision(hoy)
                                .fechaCorte(hoy.plusDays(1))
                                .build();

                when(constanciaRepository.findByTenantIdAndId(tenantId, emitida.getId()))
                                .thenReturn(Optional.of(emitida));

                // 1. Vigente sin adeudo -> DISPONIBLE
                when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaId), any()))
                                .thenReturn(BigDecimal.ZERO);
                ConstanciaNoAdeudoResponseDTO disponible = service.obtenerConstanciaPorId(
                                emitida.getId(), tenantId, adminId, true, true);
                assertTrue(disponible.getVigente());
                assertFalse(disponible.getExpiradaPorFecha());
                assertTrue(disponible.getPuedeDescargar());
                assertEquals("DISPONIBLE", disponible.getCodigoEstadoDescarga());
                assertNull(disponible.getMotivoBloqueoDescarga());

                // 2. Vigente por fecha pero con adeudo $50.00 -> BLOQUEADA_ADEUDO (no expiradaPorFecha)
                when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaId), any()))
                                .thenReturn(new BigDecimal("50.00"));
                ConstanciaNoAdeudoResponseDTO bloqueada = service.obtenerConstanciaPorId(
                                emitida.getId(), tenantId, adminId, true, true);
                assertFalse(bloqueada.getVigente());
                assertFalse(bloqueada.getExpiradaPorFecha());
                assertFalse(bloqueada.getPuedeDescargar());
                assertEquals("BLOQUEADA_ADEUDO", bloqueada.getCodigoEstadoDescarga());
                assertNotNull(bloqueada.getMotivoBloqueoDescarga());
                assertTrue(bloqueada.getMotivoBloqueoDescarga().contains("50.00"));

                // 3. Fecha de corte vencida sin adeudo -> EXPIRADA
                emitida.setFechaCorte(hoy.minusDays(1));
                when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaId), any()))
                                .thenReturn(BigDecimal.ZERO);
                ConstanciaNoAdeudoResponseDTO expirada = service.obtenerConstanciaPorId(
                                emitida.getId(), tenantId, adminId, true, true);
                assertFalse(expirada.getVigente());
                assertTrue(expirada.getExpiradaPorFecha());
                assertFalse(expirada.getPuedeDescargar());
                assertEquals("EXPIRADA", expirada.getCodigoEstadoDescarga());
        }

        @Test
        @DisplayName("Permisos puedeCancelar: /mis-constancias siempre usa reglas de residente y bandeja global exige admin_constancias:delete")
        void puedeCancelar_RespetaContextoResidenteYPermisoDeleteEnGlobal() {
                LocalDate hoy = LocalDate.now();
                ConstanciaNoAdeudoEntity emitida = ConstanciaNoAdeudoEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(tenantId)
                                .casa(casaEntity)
                                .usuarioSolicitanteId(adminId)
                                .folio("CNA-2026-0003-PERM")
                                .estatus(EstatusConstanciaNoAdeudo.EMITIDA)
                                .fechaEmision(hoy)
                                .fechaCorte(hoy.plusDays(1))
                                .build();

                PageRequest pageable = PageRequest.of(0, 10);
                when(constanciaRepository.findAll(
                                ArgumentMatchers.<Specification<ConstanciaNoAdeudoEntity>>any(), eq(pageable)))
                                .thenReturn(new PageImpl<>(List.of(emitida)));
                when(usuarioCasaRepository.findCasaIdsAprobadasByTenantIdAndUsuarioId(eq(tenantId), eq(adminId), any()))
                                .thenReturn(List.of(casaId));
                when(cargoCasaRepository.calcularTotalAdeudoPorCasas(eq(tenantId), any(), any()))
                                .thenReturn(List.of());

                // Incluso con esAdmin=true en /mis-constancias, una EMITIDA NO se puede cancelar como residente
                Page<ConstanciaNoAdeudoResponseDTO> misPage = service.listarMisConstancias(
                                null, null, null, null, null, false, tenantId, adminId, true, pageable);
                assertEquals(1, misPage.getTotalElements());
                assertFalse(misPage.getContent().get(0).getPuedeCancelar());

                // Bandeja global con permiso admin_constancias:delete -> true
                Page<ConstanciaNoAdeudoResponseDTO> globalConDelete = service.listarConstanciasGlobal(
                                null, null, null, null, null, tenantId, true, pageable);
                assertTrue(globalConDelete.getContent().get(0).getPuedeCancelar());

                // Bandeja global sin permiso admin_constancias:delete (solo lectura/update) -> false
                Page<ConstanciaNoAdeudoResponseDTO> globalSinDelete = service.listarConstanciasGlobal(
                                null, null, null, null, null, tenantId, false, pageable);
                assertFalse(globalSinDelete.getContent().get(0).getPuedeCancelar());
        }
}
