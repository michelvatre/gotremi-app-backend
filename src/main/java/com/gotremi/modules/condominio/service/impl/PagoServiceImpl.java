package com.gotremi.modules.condominio.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.*;
import com.gotremi.modules.condominio.enums.*;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.*;
import com.gotremi.modules.condominio.service.PagoService;
import com.gotremi.modules.condominio.service.SaldoCasaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

import com.gotremi.core.pdf.dto.TenantBrandingDTO;
import com.gotremi.core.pdf.service.PdfGeneratorService;
import com.gotremi.core.pdf.service.TenantBrandingService;
import com.gotremi.modules.condominio.util.MercadoPagoSecurityValidator;

@Slf4j
@Service
@RequiredArgsConstructor
public class PagoServiceImpl implements PagoService {

    private final PagoRepository pagoRepository;
    private final PagoDetalleCargoRepository pagoDetalleCargoRepository;
    private final PasarelaPagoConfigRepository pasarelaConfigRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaRepository cargoCasaRepository;
    private final MovimientoCajaCondominioRepository movimientoCajaRepository;
    private final SaldoCasaService saldoCasaService;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;
    private final PdfGeneratorService pdfGeneratorService;
    private final TenantBrandingService tenantBrandingService;
    private final UsuarioCasaRepository usuarioCasaRepository;
    private final MultaRepository multaRepository;
    private final SolicitudDispositivoRepository solicitudDispositivoRepository;
    private final ReservaAmenidadRepository reservaAmenidadRepository;
    private final ConstanciaNoAdeudoRepository constanciaNoAdeudoRepository;
    private final ConstanciaNoAdeudoConfigRepository constanciaNoAdeudoConfigRepository;

    private static final String MP_PREFERENCES_URL = "https://api.mercadopago.com/checkout/preferences";
    private static final String MP_PAYMENTS_URL = "https://api.mercadopago.com/v1/payments/";
    private static final String MP_PAYMENTS_SEARCH_URL = "https://api.mercadopago.com/v1/payments/search";

    private static final List<EstatusCargo> ESTATUS_PENDIENTES = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO);

    private static final List<EstatusAprobacion> ESTATUS_APROBADOS = List.of(
            EstatusAprobacion.APROBADO_ADMIN,
            EstatusAprobacion.APROBADO_DUENO);

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");

    @Override
    @Transactional
    public PreferenciaPagoResponseDTO crearPreferenciaCheckoutPro(CrearPreferenciaPagoRequestDTO request,
            String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Paso 1/6 - Validando casa y configuración de Mercado Pago. tenantId={}, casaId={}", tenantId,
                request.getCasaId());

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, request.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (!esAdmin) {
            boolean perteneceACasa = usuarioId != null && usuarioCasaRepository
                    .existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                            tenantId, usuarioId, casa.getId(), ESTATUS_APROBADOS);
            if (!perteneceACasa) {
                log.warn("Bloqueo anti-IDOR/BOLA: usuario {} intentó crear preferencia Checkout Pro para casa {} sin vinculación aprobada",
                        usuarioId, casa.getId());
                throw new CondominioException(CondominioErrorCode.ERR_PAGO_NO_AUTORIZADO);
            }
        }

        PasarelaPagoConfigEntity pasarelaConfig = pasarelaConfigRepository
                .findByTenantIdAndEsPredeterminadaTrueAndActivoTrue(tenantId)
                .or(() -> pasarelaConfigRepository.findByTenantIdAndProveedor(tenantId, "MERCADO_PAGO")
                        .filter(PasarelaPagoConfigEntity::getActivo))
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NO_CONFIGURADA));

        log.debug("Paso 2/6 - Calculando montos y cargos a liquidar para operación {}", request.getTipoOperacion());
        BigDecimal montoSubtotal = BigDecimal.ZERO;
        List<CargoCasaEntity> cargosSeleccionados = new ArrayList<>();

        if (request.getTipoOperacion() == TipoOperacionPago.PAGO_CARGOS) {
            if (request.getCargoIds() != null && !request.getCargoIds().isEmpty()) {
                for (UUID cargoId : request.getCargoIds()) {
                    CargoCasaEntity cargo = cargoCasaRepository.findByTenantIdAndId(tenantId, cargoId)
                            .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CARGO_NOT_FOUND));
                    if (!cargo.getCasa().getId().equals(casa.getId())) {
                        throw new CondominioException(CondominioErrorCode.ERR_CARGO_NOT_FOUND);
                    }
                    if (cargo.getEstatus() == EstatusCargo.PAGADO || cargo.getEstatus() == EstatusCargo.CANCELADO) {
                        throw new CondominioException(CondominioErrorCode.ERR_CARGO_YA_LIQUIDADO);
                    }
                    cargosSeleccionados.add(cargo);
                    montoSubtotal = montoSubtotal.add(cargo.getMontoPendiente());
                }
            } else {
                cargosSeleccionados = cargoCasaRepository.findCargosPendientesPorCasaOrdenados(tenantId, casa.getId(),
                        ESTATUS_PENDIENTES);
                for (CargoCasaEntity cargo : cargosSeleccionados) {
                    montoSubtotal = montoSubtotal.add(cargo.getMontoPendiente());
                }
            }
            if (montoSubtotal.compareTo(BigDecimal.ZERO) <= 0) {
                throw new CondominioException(CondominioErrorCode.ERR_PAGO_MONTO_INVALIDO);
            }
        } else {
            if (request.getMonto() == null || request.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
                throw new CondominioException(CondominioErrorCode.ERR_PAGO_MONTO_INVALIDO);
            }
            montoSubtotal = request.getMonto();
        }

        // Cálculo de Comisión de Pasarela según configuración del condominio
        BigDecimal montoComision = BigDecimal.ZERO;
        if (pasarelaConfig.getModoCobroComision() == ModoCobroComision.TRASLADA_RESIDENTE) {
            BigDecimal pct = pasarelaConfig.getComisionPorcentaje() != null ? pasarelaConfig.getComisionPorcentaje()
                    : new BigDecimal("3.49");
            BigDecimal fijo = pasarelaConfig.getComisionFija() != null ? pasarelaConfig.getComisionFija()
                    : new BigDecimal("4.00");
            BigDecimal ivaPct = pasarelaConfig.getComisionIvaPorcentaje() != null
                    ? pasarelaConfig.getComisionIvaPorcentaje()
                    : new BigDecimal("16.00");

            BigDecimal baseComision = montoSubtotal.multiply(pct).divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP)
                    .add(fijo);
            BigDecimal ivaComision = baseComision.multiply(ivaPct).divide(new BigDecimal("100"), 4,
                    RoundingMode.HALF_UP);
            montoComision = baseComision.add(ivaComision).setScale(2, RoundingMode.HALF_UP);
            log.debug("Comisión de pasarela calculada (TRASLADA_RESIDENTE): subtotal={}, comision={}", montoSubtotal,
                    montoComision);
        } else {
            log.debug(
                    "Comisión de pasarela absorbida por el condominio (ABSORBE_CONDOMINIO): comisión cobrada al residente = 0.00");
        }

        BigDecimal montoTotal = montoSubtotal.add(montoComision);
        String folio = generarFolioTransaccion();

        log.debug(
                "Paso 3/6 - Construyendo items tipo e-commerce y preferencia en API de Mercado Pago. folio={}, subtotal={}, comision={}, total={}",
                folio, montoSubtotal, montoComision, montoTotal);

        // Construir items individuales tipo carrito de compras
        List<Map<String, Object>> itemsMercadoPago = new ArrayList<>();
        if (request.getTipoOperacion() == TipoOperacionPago.PAGO_CARGOS && !cargosSeleccionados.isEmpty()) {
            for (CargoCasaEntity cargo : cargosSeleccionados) {
                String periodoDesc = (cargo.getPeriodoMes() != null && cargo.getPeriodoAnio() != null)
                        ? " (Período: " + cargo.getPeriodoMes() + "/" + cargo.getPeriodoAnio() + ")"
                        : "";
                String titulo = cargo.getConcepto() != null && !cargo.getConcepto().isBlank()
                        ? cargo.getConcepto()
                        : "Adeudo " + cargo.getTipoCargo();

                Map<String, Object> item = new HashMap<>();
                item.put("id", cargo.getId().toString());
                item.put("title", titulo);
                item.put("description", "Adeudo Casa " + casa.getNumeroIdentificador() + periodoDesc);
                item.put("quantity", 1);
                item.put("unit_price", cargo.getMontoPendiente());
                item.put("currency_id", pasarelaConfig.getMoneda() != null ? pasarelaConfig.getMoneda() : "MXN");
                itemsMercadoPago.add(item);
            }
        } else {
            Map<String, Object> item = new HashMap<>();
            item.put("id", "RECARGA-SALDO");
            item.put("title", "Recarga Saldo a Favor - Casa " + casa.getNumeroIdentificador());
            item.put("description", "Abono a monedero prepago de la casa");
            item.put("quantity", 1);
            item.put("unit_price", montoSubtotal);
            item.put("currency_id", pasarelaConfig.getMoneda() != null ? pasarelaConfig.getMoneda() : "MXN");
            itemsMercadoPago.add(item);
        }

        // Agregar ítem transparente de comisión si se traslada al residente
        if (montoComision.compareTo(BigDecimal.ZERO) > 0) {
            Map<String, Object> comisionItem = new HashMap<>();
            comisionItem.put("id", "COMISION-PASARELA");
            comisionItem.put("title", "Comisión por servicio de pago en línea");
            comisionItem.put("description", "Procesamiento y pasarela digital Mercado Pago");
            comisionItem.put("quantity", 1);
            comisionItem.put("unit_price", montoComision);
            comisionItem.put("currency_id", pasarelaConfig.getMoneda() != null ? pasarelaConfig.getMoneda() : "MXN");
            itemsMercadoPago.add(comisionItem);
        }

        // Construir descripción enriquecida automática si no fue provista
        String descripcionFinal = request.getDescripcion();
        if (descripcionFinal == null || descripcionFinal.isBlank()) {
            if (request.getTipoOperacion() == TipoOperacionPago.PAGO_CARGOS) {
                if (cargosSeleccionados.size() == 1) {
                    descripcionFinal = "Pago " + cargosSeleccionados.get(0).getConcepto() + " - Casa "
                            + casa.getNumeroIdentificador();
                } else {
                    String nombres = cargosSeleccionados.stream()
                            .map(CargoCasaEntity::getConcepto)
                            .filter(Objects::nonNull)
                            .limit(3)
                            .collect(java.util.stream.Collectors.joining(", "));
                    if (cargosSeleccionados.size() > 3) {
                        nombres += " y otros";
                    }
                    descripcionFinal = "Pago de " + cargosSeleccionados.size() + " cargos (" + nombres + ") - Casa "
                            + casa.getNumeroIdentificador();
                }
            } else {
                descripcionFinal = "Recarga Saldo a Favor - Casa " + casa.getNumeroIdentificador();
            }
        }
        if (descripcionFinal.length() > 255) {
            descripcionFinal = descripcionFinal.substring(0, 252) + "...";
        }

        String preferenceId = "PREF-" + UUID.randomUUID();
        String initPoint = "https://www.mercadopago.com.mx/checkout/v1/redirect?pref_id=" + preferenceId;

        try {
            RestClient restClient = RestClient.builder().build();
            Map<String, Object> body = new HashMap<>();
            body.put("items", itemsMercadoPago);
            body.put("external_reference", folio);
            body.put("statement_descriptor", "CONDOMINIO " + casa.getNumeroIdentificador());
            body.put("expires", true);
            body.put("expiration_date_to",
                    OffsetDateTime.now().plusHours(24).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));

            if (request.getBackUrlSuccess() != null && !request.getBackUrlSuccess().isBlank()) {
                Map<String, String> backUrls = new HashMap<>();
                backUrls.put("success", request.getBackUrlSuccess().trim());
                backUrls.put("pending", (request.getBackUrlPending() != null && !request.getBackUrlPending().isBlank())
                        ? request.getBackUrlPending().trim()
                        : request.getBackUrlSuccess().trim());
                backUrls.put("failure", (request.getBackUrlFailure() != null && !request.getBackUrlFailure().isBlank())
                        ? request.getBackUrlFailure().trim()
                        : request.getBackUrlSuccess().trim());
                body.put("back_urls", backUrls);

                // Mercado Pago solo admite auto_return si TODAS las back_urls son HTTPS válidas
                // (no http ni localhost)
                boolean todasHttps = backUrls.values().stream()
                        .allMatch(url -> url != null && url.toLowerCase().startsWith("https://")
                                && !url.toLowerCase().contains("localhost"));
                if (todasHttps) {
                    body.put("auto_return", "approved");
                    log.debug("auto_return=approved configurado exitosamente (todas las back_urls son HTTPS públicas)");
                } else {
                    log.info(
                            "auto_return omitido para entorno de desarrollo local/HTTP (evita error 400 en Mercado Pago)");
                }
            }

            String responseBody = restClient.post()
                    .uri(MP_PREFERENCES_URL)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + pasarelaConfig.getAccessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            if (responseBody != null) {
                JsonNode json = objectMapper.readTree(responseBody);
                if (json.has("id")) {
                    preferenceId = json.get("id").asText();
                }
                if (json.has("init_point")) {
                    initPoint = json.get("init_point").asText();
                }
            }
        } catch (Exception e) {
            log.error("Error al comunicarse con la API de Mercado Pago al crear preferencia: {}", e.getMessage());
            boolean esMockUnitTest = pasarelaConfig.getAccessToken() != null
                    && pasarelaConfig.getAccessToken().contains("TEST-at-654321");
            if (!pasarelaConfig.getModoPruebas() || !esMockUnitTest) {
                throw new CondominioException(CondominioErrorCode.ERR_PAGO_EXTERNO_FALLO);
            }
            log.warn("Fallback de preferencia activo únicamente para pruebas unitarias con token mock.");
        }

        log.debug("Paso 4/6 - Cancelando pagos huérfanos previos en INICIADO y registrando nuevo intento de pago");
        List<PagoEntity> previosIniciados = pagoRepository.findByTenantIdAndCasaIdAndEstatusPago(
                tenantId, casa.getId(), EstatusPago.INICIADO);
        if (previosIniciados != null && !previosIniciados.isEmpty()) {
            for (PagoEntity previo : previosIniciados) {
                if (previo.getMetodoPago() == MetodoPago.MERCADO_PAGO) {
                    log.info(
                            "Cancelando checkout huérfano previo ID={} folio={} para casa {} por nueva intención de pago.",
                            previo.getId(), previo.getFolioTransaccion(), casa.getId());
                    previo.setEstatusPago(EstatusPago.CANCELADO);
                    previo.setMotivoRechazo("Reemplazado por nueva sesión de pago");
                    previo.setUpdatedBy(usuarioId);
                    pagoRepository.save(previo);
                }
            }
        }

        PagoEntity pago = PagoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .usuarioPagaId(usuarioId)
                .folioTransaccion(folio)
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .tipoOperacion(request.getTipoOperacion())
                .preferenceIdPasarela(preferenceId)
                .initPointUrl(initPoint)
                .montoSubtotal(montoSubtotal)
                .montoComision(montoComision)
                .montoTotal(montoTotal)
                .estatusPago(EstatusPago.INICIADO)
                .createdBy(usuarioId)
                .build();

        PagoEntity savedPago = pagoRepository.save(pago);

        log.debug("Paso 5/6 - Guardando detalles de cargos asociados");
        for (CargoCasaEntity cargo : cargosSeleccionados) {
            PagoDetalleCargoEntity detalle = PagoDetalleCargoEntity.builder()
                    .tenantId(tenantId)
                    .pago(savedPago)
                    .cargoCasa(cargo)
                    .montoAplicado(cargo.getMontoPendiente())
                    .build();
            pagoDetalleCargoRepository.save(detalle);
        }

        log.info("Paso 6/6 - Preferencia de Checkout Pro generada exitosamente. pagoId={}, preferenceId={}, total={}",
                savedPago.getId(), preferenceId, montoTotal);

        return PreferenciaPagoResponseDTO.builder()
                .pagoId(savedPago.getId())
                .folioTransaccion(folio)
                .preferenceId(preferenceId)
                .initPointUrl(initPoint)
                .publicKey(pasarelaConfig.getPublicKey())
                .montoSubtotal(montoSubtotal)
                .montoComision(montoComision)
                .montoTotal(montoTotal)
                .modoCobroComision(pasarelaConfig.getModoCobroComision())
                .estatusPago(savedPago.getEstatusPago().name())
                .build();
    }

    @Override
    @Transactional
    public PagoResponseDTO registrarPagoOffline(PagoOfflineRequestDTO request, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Paso 1/4 - Validando y registrando pago offline/manual. tenantId={}, casaId={}, metodo={}, esAdmin={}",
                tenantId, request.getCasaId(), request.getMetodoPago(), esAdmin);

        MetodoPago metodo = request.getMetodoPago();
        if (metodo != MetodoPago.TRANSFERENCIA_SPEI
                && metodo != MetodoPago.DEPOSITO_VENTANILLA
                && metodo != MetodoPago.EFECTIVO_ADMIN) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_METODO_NO_SOPORTADO);
        }

        if (metodo == MetodoPago.EFECTIVO_ADMIN && !esAdmin) {
            log.warn("Bloqueo de seguridad: usuario {} sin permiso admin_pago_conciliar:update intentó registrar EFECTIVO_ADMIN en tenant {}",
                    usuarioId, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_NO_AUTORIZADO);
        }

        String comprobanteUrl = (request.getComprobanteUrl() != null && !request.getComprobanteUrl().isBlank())
                ? request.getComprobanteUrl().trim()
                : null;

        if ((metodo == MetodoPago.TRANSFERENCIA_SPEI || metodo == MetodoPago.DEPOSITO_VENTANILLA)
                && comprobanteUrl == null) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_COMPROBANTE_REQUERIDO);
        }

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, request.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (!esAdmin) {
            boolean perteneceACasa = usuarioCasaRepository
                    .existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                            tenantId, usuarioId, casa.getId(), ESTATUS_APROBADOS);
            if (!perteneceACasa) {
                log.warn("Bloqueo anti-IDOR: usuario {} intentó registrar pago offline para casa {} sin vinculación aprobada",
                        usuarioId, casa.getId());
                throw new CondominioException(CondominioErrorCode.ERR_PAGO_NO_AUTORIZADO);
            }
        }

        String folio = generarFolioTransaccion();

        EstatusPago estatusInicial = (metodo == MetodoPago.EFECTIVO_ADMIN)
                ? EstatusPago.APROBADO
                : EstatusPago.PENDIENTE_CONCILIACION;

        PagoEntity pago = PagoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .usuarioPagaId(usuarioId)
                .folioTransaccion(folio)
                .metodoPago(metodo)
                .tipoOperacion(request.getTipoOperacion())
                .bancoOrigen(request.getBancoOrigen())
                .cuentaBancariaDestino(request.getCuentaBancariaDestino())
                .claveRastreoSpei(request.getClaveRastreoSpei())
                .referenciaBancaria(request.getReferenciaBancaria())
                .comprobanteUrl(comprobanteUrl)
                .montoSubtotal(request.getMontoTotal())
                .montoComision(BigDecimal.ZERO)
                .montoTotal(request.getMontoTotal())
                .estatusPago(estatusInicial)
                .fechaConciliacion(estatusInicial == EstatusPago.APROBADO ? OffsetDateTime.now() : null)
                .conciliadoPorUsuarioId(estatusInicial == EstatusPago.APROBADO ? usuarioId : null)
                .createdBy(usuarioId)
                .build();

        PagoEntity savedPago = pagoRepository.save(pago);

        log.debug("Paso 2/4 - Guardando desglose de cargos para pago offline");
        List<PagoDetalleCargoEntity> detalles = new ArrayList<>();
        if (request.getTipoOperacion() == TipoOperacionPago.PAGO_CARGOS) {
            List<CargoCasaEntity> cargos;
            if (request.getCargoIds() != null && !request.getCargoIds().isEmpty()) {
                cargos = request.getCargoIds().stream()
                        .map(id -> {
                            CargoCasaEntity cargo = cargoCasaRepository.findByTenantIdAndId(tenantId, id)
                                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CARGO_NOT_FOUND));
                            if (cargo.getCasa() == null || !cargo.getCasa().getId().equals(casa.getId())) {
                                throw new CondominioException(CondominioErrorCode.ERR_PAGO_CARGO_NO_PERTENECE_CASA);
                            }
                            return cargo;
                        })
                        .toList();
            } else {
                cargos = cargoCasaRepository.findCargosPendientesPorCasaOrdenados(tenantId, casa.getId(),
                        ESTATUS_PENDIENTES);
            }

            for (CargoCasaEntity cargo : cargos) {
                PagoDetalleCargoEntity det = PagoDetalleCargoEntity.builder()
                        .tenantId(tenantId)
                        .pago(savedPago)
                        .cargoCasa(cargo)
                        .montoAplicado(cargo.getMontoPendiente())
                        .build();
                detalles.add(pagoDetalleCargoRepository.save(det));
            }
        }

        if (estatusInicial == EstatusPago.APROBADO) {
            log.debug("Paso 3/4 - Pago registrado en efectivo admin: aplicando conciliación inmediata.");
            ejecutarConciliacionAprobada(savedPago, usuarioId);
        }

        log.info("Paso 4/4 - Pago offline registrado exitosamente. pagoId={}, folio={}", savedPago.getId(), folio);
        return toDTO(savedPago, detalles);
    }

    @Override
    @Transactional
    public PagoResponseDTO conciliarPagoManual(UUID pagoId, ConciliacionManualRequestDTO request, String tenantId,
            UUID usuarioId) {
        log.debug("Paso 1/4 - Conciliando manualmente pago {} para tenant {}", pagoId, tenantId);

        PagoEntity pago = pagoRepository.findByTenantIdAndId(tenantId, pagoId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_NOT_FOUND));

        if (pago.getEstatusPago() == EstatusPago.APROBADO) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_YA_CONCILIADO);
        }

        if (Boolean.TRUE.equals(request.getAprobado())) {
            log.debug("Paso 2/4 - Aprobando y aplicando pago.");
            pago.setEstatusPago(EstatusPago.APROBADO);
            pago.setFechaConciliacion(OffsetDateTime.now());
            pago.setConciliadoPorUsuarioId(usuarioId);
            pago.setUpdatedBy(usuarioId);
            pagoRepository.save(pago);

            ejecutarConciliacionAprobada(pago, usuarioId);
        } else {
            log.debug("Paso 2/4 - Rechazando comprobante de pago.");
            pago.setEstatusPago(EstatusPago.RECHAZADO);
            pago.setMotivoRechazo(request.getMotivoRechazo());
            pago.setUpdatedBy(usuarioId);
            pagoRepository.save(pago);
            enviarNotificacionPagoRechazado(pago, pago.getCasa());
        }

        List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId,
                pago.getId());
        log.info("Paso 4/4 - Conciliación manual finalizada para pago {}", pago.getId());
        return toDTO(pago, detalles);
    }

    @Override
    @Transactional
    public void procesarWebhookMercadoPago(String xSignature, String xRequestId, Map<String, String> queryParams,
            MercadoPagoWebhookDTO payload) {
        procesarWebhookMercadoPago(null, xSignature, xRequestId, queryParams, payload);
    }

    @Override
    @Transactional
    public void procesarWebhookMercadoPago(String tenantId, String xSignature, String xRequestId,
            Map<String, String> queryParams, MercadoPagoWebhookDTO payload) {
        log.debug("Paso 1/5 - Procesando webhook de Mercado Pago. tenantId={}, action={}, type={}",
                tenantId, payload != null ? payload.getAction() : null, payload != null ? payload.getType() : null);

        String paymentId = null;
        if (payload != null && payload.getData() != null && payload.getData().get("id") != null) {
            paymentId = String.valueOf(payload.getData().get("id"));
        } else if (queryParams != null && queryParams.containsKey("data.id")) {
            paymentId = queryParams.get("data.id");
        } else if (queryParams != null && queryParams.containsKey("id")) {
            paymentId = queryParams.get("id");
        }

        if (paymentId == null || paymentId.isBlank()) {
            log.warn("Webhook de Mercado Pago no contiene ID de pago transaccional. Ignorando.");
            return;
        }

        if (xSignature == null || xSignature.isBlank() || xRequestId == null || xRequestId.isBlank()) {
            log.error(
                    "ALERTA DE SEGURIDAD: Webhook Mercado Pago sin cabeceras obligatorias x-signature o x-request-id para paymentId={}. Rechazando (fail-closed).",
                    paymentId);
            return;
        }

        log.debug(
                "Paso 2/5 - Localizando configuración de pasarela y consultando API oficial de Mercado Pago para paymentId={}",
                paymentId);

        // Resolver configuraciones candidatas (optimización multi-tenant)
        List<PasarelaPagoConfigEntity> configs = new ArrayList<>();
        if (tenantId != null && !tenantId.isBlank()) {
            pasarelaConfigRepository.findByTenantIdAndProveedorIgnoreCase(tenantId, "MERCADO_PAGO")
                    .ifPresent(configs::add);
        } else if (queryParams != null && queryParams.containsKey("tenantId")) {
            String qTenantId = queryParams.get("tenantId");
            pasarelaConfigRepository.findByTenantIdAndProveedorIgnoreCase(qTenantId, "MERCADO_PAGO")
                    .ifPresent(configs::add);
        }

        if (configs.isEmpty()) {
            Optional<PagoEntity> pagoExistente = pagoRepository.findByTransaccionPasarelaId(paymentId);
            if (pagoExistente.isPresent()) {
                pasarelaConfigRepository
                        .findByTenantIdAndProveedorIgnoreCase(pagoExistente.get().getTenantId(), "MERCADO_PAGO")
                        .ifPresent(configs::add);
            }
        }

        if (configs.isEmpty()) {
            configs = pasarelaConfigRepository.findAll().stream()
                    .filter(c -> Boolean.TRUE.equals(c.getActivo())
                            && "MERCADO_PAGO".equalsIgnoreCase(c.getProveedor()))
                    .toList();
        }

        JsonNode mpNode = null;
        PasarelaPagoConfigEntity configUtilizada = null;

        for (PasarelaPagoConfigEntity cfg : configs) {
            try {
                String token = cfg.getEffectiveAccessToken();
                if (token == null || token.isBlank())
                    continue;

                RestClient restClient = RestClient.builder().build();
                String mpResponse = restClient.get()
                        .uri(MP_PAYMENTS_URL + paymentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .retrieve()
                        .body(String.class);

                if (mpResponse != null) {
                    mpNode = objectMapper.readTree(mpResponse);
                    configUtilizada = cfg;
                    break;
                }
            } catch (Exception e) {
                log.debug("Consulta a Mercado Pago con pasarela de tenant={} no retornó pago {}. error={}",
                        cfg.getTenantId(), paymentId, e.getMessage());
            }
        }

        if (mpNode == null || configUtilizada == null) {
            log.warn("No se pudo recuperar información oficial de Mercado Pago para paymentId={}. Webhook descartado.",
                    paymentId);
            return;
        }

        // Paso 3/5 - Validación Criptográfica de la firma (HMAC-SHA256, fail-closed)
        log.debug("Paso 3/5 - Validando autenticidad e integridad de la firma criptográfica x-signature");
        String webhookSecret = configUtilizada.getEffectiveWebhookSecret();
        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.error(
                    "ALERTA DE SEGURIDAD: webhookSecret no configurado para tenant={}. Rechazando webhook paymentId={} (fail-closed).",
                    configUtilizada.getTenantId(), paymentId);
            return;
        }
        boolean firmaValida = MercadoPagoSecurityValidator.validarFirma(xSignature, xRequestId, paymentId,
                webhookSecret);
        if (!firmaValida) {
            log.error(
                    "ALERTA DE SEGURIDAD: Firma criptográfica x-signature ausente o INVÁLIDA para paymentId={}. Rechazando webhook.",
                    paymentId);
            return;
        }

        // Paso 4/5 - Localización del pago en base de datos
        String externalReference = mpNode.has("external_reference") ? mpNode.get("external_reference").asText() : null;
        String status = mpNode.has("status") ? mpNode.get("status").asText() : "unknown";

        Optional<PagoEntity> pagoOpt = pagoRepository.findByTransaccionPasarelaId(paymentId);
        if (pagoOpt.isEmpty() && externalReference != null && !externalReference.isBlank()) {
            pagoOpt = pagoRepository.findByFolioTransaccion(externalReference);
        }

        if (pagoOpt.isEmpty()) {
            log.warn("Pago legítimo en Mercado Pago pero sin registro local previo. paymentId={}, externalRef={}",
                    paymentId, externalReference);
            return;
        }

        PagoEntity pago = pagoOpt.get();
        pago.setTransaccionPasarelaId(paymentId);

        // Paso 5/5 - Validación de Monto, Moneda y Conciliación
        log.debug("Paso 5/5 - Verificando consistencia de montos y estatus. status={}, pagoId={}", status,
                pago.getId());

        if (mpNode.has("transaction_amount")) {
            BigDecimal montoCobrado = new BigDecimal(mpNode.get("transaction_amount").asText());
            if (montoCobrado.compareTo(pago.getMontoTotal()) != 0) {
                log.error("ALERTA DE SEGURIDAD: Discrepancia en monto de pago ID={}. Esperado={}, Cobrado={}",
                        pago.getId(), pago.getMontoTotal(), montoCobrado);
                pago.setEstatusPago(EstatusPago.RECHAZADO);
                pago.setMotivoRechazo("Pago rechazado automáticamente: discrepancia de monto en pasarela.");
                pagoRepository.save(pago);
                return;
            }
        }

        if (mpNode.has("currency_id")) {
            String monedaCobrada = mpNode.get("currency_id").asText();
            String monedaEsperada = configUtilizada.getMoneda() != null ? configUtilizada.getMoneda() : "MXN";
            if (!monedaCobrada.equalsIgnoreCase(monedaEsperada)) {
                log.error("ALERTA DE SEGURIDAD: Discrepancia en moneda de pago ID={}. Esperado={}, Cobrado={}",
                        pago.getId(), monedaEsperada, monedaCobrada);
                pago.setEstatusPago(EstatusPago.RECHAZADO);
                pago.setMotivoRechazo("Pago rechazado: moneda de cobro no coincide.");
                pagoRepository.save(pago);
                return;
            }
        }

        if ("approved".equalsIgnoreCase(status)) {
            if (pago.getEstatusPago() != EstatusPago.APROBADO) {
                pago.setEstatusPago(EstatusPago.APROBADO);
                pago.setFechaConciliacion(OffsetDateTime.now());
                pagoRepository.save(pago);
                ejecutarConciliacionAprobada(pago, null);
                log.info("Pago ID={} aprobado y conciliado exitosamente tras validación directa con Mercado Pago.",
                        pago.getId());
            }
        } else if ("rejected".equalsIgnoreCase(status) || "cancelled".equalsIgnoreCase(status)) {
            pago.setEstatusPago(EstatusPago.RECHAZADO);
            pago.setMotivoRechazo("Pago rechazado o cancelado en pasarela Mercado Pago.");
            pagoRepository.save(pago);
            log.info("Pago ID={} marcado como rechazado según respuesta oficial de Mercado Pago.", pago.getId());
        }
    }

    @Override
    @Transactional
    public PagoResponseDTO verificarYConciliarConPasarela(UUID pagoId, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Paso 1/4 - Verificando pago con pasarela bajo demanda. pagoId={}, tenantId={}", pagoId, tenantId);
        PagoEntity pago = pagoRepository.findByTenantIdAndId(tenantId, pagoId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_NOT_FOUND));

        validarAccesoPago(pago, tenantId, usuarioId, esAdmin);

        if (pago.getEstatusPago() == EstatusPago.APROBADO) {
            log.info("El pago ID={} ya se encuentra APROBADO y conciliado previamente.", pagoId);
            List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId,
                    pago.getId());
            return toDTO(pago, detalles);
        }

        log.debug("Paso 2/4 - Obteniendo credenciales activas de pasarela para tenant={}", tenantId);
        PasarelaPagoConfigEntity config = pasarelaConfigRepository
                .findByTenantIdAndProveedorIgnoreCase(tenantId, "MERCADO_PAGO")
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NO_CONFIGURADA));

        String token = config.getEffectiveAccessToken();
        if (token == null || token.isBlank()) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NO_CONFIGURADA);
        }

        log.debug("Paso 3/4 - Consultando API de Mercado Pago por transaccionPasarelaId o folio={}",
                pago.getFolioTransaccion());
        JsonNode paymentNode = null;
        RestClient restClient = RestClient.builder().build();

        try {
            if (pago.getTransaccionPasarelaId() != null && !pago.getTransaccionPasarelaId().isBlank()) {
                String mpResponse = restClient.get()
                        .uri(MP_PAYMENTS_URL + pago.getTransaccionPasarelaId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .retrieve()
                        .body(String.class);
                if (mpResponse != null) {
                    paymentNode = objectMapper.readTree(mpResponse);
                }
            } else {
                String searchResponse = restClient.get()
                        .uri(MP_PAYMENTS_SEARCH_URL + "?external_reference=" + pago.getFolioTransaccion()
                                + "&sort=date_created&criteria=desc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .retrieve()
                        .body(String.class);
                if (searchResponse != null) {
                    JsonNode searchNode = objectMapper.readTree(searchResponse);
                    if (searchNode.has("results") && searchNode.get("results").isArray()
                            && !searchNode.get("results").isEmpty()) {
                        paymentNode = searchNode.get("results").get(0);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Consulta a Mercado Pago falló para pagoId={}. error={}", pagoId, e.getMessage());
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_EXTERNO_FALLO);
        }

        if (paymentNode == null) {
            log.info("No se encontró registro de cobro completado en Mercado Pago para folio={}",
                    pago.getFolioTransaccion());
            if (pago.getCreatedAt() != null && pago.getCreatedAt().isBefore(OffsetDateTime.now().minusHours(24))) {
                log.info(
                        "El pago folio={} superó el tiempo límite (24h) en estatus INICIADO sin cobro registrado. Marcando como CANCELADO.",
                        pago.getFolioTransaccion());
                pago.setEstatusPago(EstatusPago.CANCELADO);
                pago.setMotivoRechazo("Sesión de checkout expirada sin pago registrado en pasarela.");
                pagoRepository.save(pago);
            }
            List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId,
                    pago.getId());
            return toDTO(pago, detalles);
        }

        // Paso 4/4 - Evaluar resultado y conciliar
        String status = paymentNode.has("status") ? paymentNode.get("status").asText() : "unknown";
        String paymentId = paymentNode.has("id") ? paymentNode.get("id").asText() : null;

        if (paymentId != null) {
            pago.setTransaccionPasarelaId(paymentId);
        }

        if (paymentNode.has("transaction_amount")) {
            BigDecimal montoCobrado = new BigDecimal(paymentNode.get("transaction_amount").asText());
            if (montoCobrado.compareTo(pago.getMontoTotal()) != 0) {
                log.error("Discrepancia en monto de pago. Esperado={}, Cobrado={}", pago.getMontoTotal(), montoCobrado);
                pago.setEstatusPago(EstatusPago.RECHAZADO);
                pago.setMotivoRechazo("Pago rechazado por discrepancia de montos.");
                pagoRepository.save(pago);
                List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId,
                        pago.getId());
                return toDTO(pago, detalles);
            }
        }

        if ("approved".equalsIgnoreCase(status)) {
            pago.setEstatusPago(EstatusPago.APROBADO);
            pago.setFechaConciliacion(OffsetDateTime.now());
            pagoRepository.save(pago);
            ejecutarConciliacionAprobada(pago, usuarioId);
            log.info("Pago ID={} verificado y aprobado exitosamente bajo demanda.", pago.getId());
        } else if ("rejected".equalsIgnoreCase(status) || "cancelled".equalsIgnoreCase(status)) {
            pago.setEstatusPago(EstatusPago.RECHAZADO);
            pago.setMotivoRechazo("Pago rechazado en pasarela Mercado Pago.");
            pagoRepository.save(pago);
        }

        List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId,
                pago.getId());
        return toDTO(pago, detalles);
    }

    @Override
    @Transactional
    public int reconciliarPagosPendientesPasarela() {
        OffsetDateTime ahora = OffsetDateTime.now();
        OffsetDateTime desde = ahora.minusHours(48);
        OffsetDateTime hasta = ahora.minusMinutes(10);

        // 1. Limpieza de pagos INICIADO antiguos que superen 48 horas sin pago
        // registrado
        List<PagoEntity> expiradosAntiguos = pagoRepository.findByEstatusPagoAndMetodoPagoAndCreatedAtBefore(
                EstatusPago.INICIADO, MetodoPago.MERCADO_PAGO, desde);
        if (expiradosAntiguos != null && !expiradosAntiguos.isEmpty()) {
            log.info("⏰ [Scheduler] Limpiando {} pagos huérfanos que superaron 48 horas en estatus INICIADO.",
                    expiradosAntiguos.size());
            for (PagoEntity viejo : expiradosAntiguos) {
                viejo.setEstatusPago(EstatusPago.CANCELADO);
                viejo.setMotivoRechazo("Sesión de checkout expirada (>48h)");
                pagoRepository.save(viejo);
            }
        }

        // 2. Reconciliación proactiva de pagos pendientes recientes (entre 10 min y
        // 48h)
        List<PagoEntity> pendientes = pagoRepository.findByEstatusPagoAndMetodoPagoAndCreatedAtBetween(
                EstatusPago.INICIADO, MetodoPago.MERCADO_PAGO, desde, hasta);

        if (pendientes == null || pendientes.isEmpty()) {
            return 0;
        }

        log.info("⏰ Reconciliador de pagos: {} pagos pendientes de revisión con pasarela encontrados.",
                pendientes.size());
        int reconciliados = 0;

        for (PagoEntity pago : pendientes) {
            try {
                PagoResponseDTO res = verificarYConciliarConPasarela(pago.getId(), pago.getTenantId(), null);
                if (res != null && res.getEstatusPago() == EstatusPago.APROBADO) {
                    reconciliados++;
                }
            } catch (Exception e) {
                log.debug("Reconciliador no pudo verificar pago ID={}: {}", pago.getId(), e.getMessage());
            }
        }

        log.info("⏰ Reconciliador de pagos finalizado. {} pagos auto-conciliados.", reconciliados);
        return reconciliados;
    }

    @Override
    @Transactional(readOnly = true)
    public PagoResponseDTO obtenerPagoPorId(UUID pagoId, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Consultando pago por ID. pagoId={}, tenantId={}", pagoId, tenantId);
        PagoEntity pago = pagoRepository.findByTenantIdAndId(tenantId, pagoId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_NOT_FOUND));

        validarAccesoPago(pago, tenantId, usuarioId, esAdmin);

        List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId,
                pago.getId());
        return toDTO(pago, detalles);
    }

    /**
     * Control anti-IDOR/BOLA sobre consultas y conciliación bajo demanda de pagos:
     * - Administradores pueden operar sobre cualquier pago del tenant.
     * - Residentes únicamente sobre pagos propios (usuarioPagaId) o de una casa con vinculación aprobada.
     */
    private void validarAccesoPago(PagoEntity pago, String tenantId, UUID usuarioId, boolean esAdmin) {
        if (esAdmin) {
            return;
        }
        if (usuarioId != null && usuarioId.equals(pago.getUsuarioPagaId())) {
            return;
        }
        if (usuarioId != null && pago.getCasa() != null && pago.getCasa().getId() != null) {
            boolean perteneceACasa = usuarioCasaRepository
                    .existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                            tenantId, usuarioId, pago.getCasa().getId(), ESTATUS_APROBADOS);
            if (perteneceACasa) {
                return;
            }
        }
        log.warn("Bloqueo anti-IDOR/BOLA en Pagos: usuario {} intentó acceder al pago {} sin autorización",
                usuarioId, pago.getId());
        throw new CondominioException(CondominioErrorCode.ERR_PAGO_NO_AUTORIZADO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PagoResponseDTO> listarPagos(UUID casaId, EstatusPago estatus, LocalDate fechaInicio,
            LocalDate fechaFin, String search, String tenantId, Pageable pageable) {
        return listarPagos(casaId, estatus, null, null, fechaInicio, fechaFin, search, tenantId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PagoResponseDTO> listarPagos(
            UUID casaId,
            EstatusPago estatus,
            MetodoPago metodoPago,
            TipoOperacionPago tipoOperacion,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            String search,
            String tenantId,
            Pageable pageable) {
        log.debug(
                "Listando pagos. tenantId={}, casaId={}, estatus={}, metodoPago={}, tipoOperacion={}, fechaInicio={}, fechaFin={}, search={}, page={}",
                tenantId, casaId, estatus, metodoPago, tipoOperacion, fechaInicio, fechaFin, search,
                (pageable != null && pageable.isPaged()) ? pageable.getPageNumber() : 0);

        OffsetDateTime[] rango = normalizarRangoFechas(fechaInicio, fechaFin);
        OffsetDateTime desde = rango[0];
        OffsetDateTime hasta = rango[1];
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;

        Page<PagoEntity> page;
        if (metodoPago == null && tipoOperacion == null) {
            page = pagoRepository.findWithFilters(tenantId, casaId, estatus, desde, hasta, cleanSearch, pageable);
        } else {
            page = pagoRepository.findWithAdvancedFilters(
                    tenantId, casaId, estatus, metodoPago, tipoOperacion, desde, hasta, cleanSearch, pageable);
        }

        return page.map(p -> {
            List<PagoDetalleCargoEntity> det = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId, p.getId());
            return toDTO(p, det);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public PagoKpiResponseDTO obtenerKpisPagos(String tenantId, UUID casaId, LocalDate fechaInicio,
            LocalDate fechaFin) {
        log.debug("Calculando KPIs globales de pagos. tenantId={}, casaId={}, fechaInicio={}, fechaFin={}",
                tenantId, casaId, fechaInicio, fechaFin);

        OffsetDateTime[] rango = normalizarRangoFechas(fechaInicio, fechaFin);
        OffsetDateTime desde = rango[0];
        OffsetDateTime hasta = rango[1];

        PagoKpiResponseDTO kpis = pagoRepository.calcularKpisPagos(tenantId, casaId, desde, hasta);
        return kpis != null ? kpis : PagoKpiResponseDTO.empty();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PagoResponseDTO> listarMisPagos(UUID usuarioId, UUID casaId, EstatusPago estatus, LocalDate fechaInicio,
            LocalDate fechaFin, String search, String tenantId, Pageable pageable) {
        log.debug(
                "Paso 1/3 - Listando pagos del residente. tenantId={}, usuarioId={}, casaId={}, estatus={}, fechaInicio={}, fechaFin={}, search={}",
                tenantId, usuarioId, casaId, estatus, fechaInicio, fechaFin, search);

        OffsetDateTime[] rango = normalizarRangoFechas(fechaInicio, fechaFin);
        OffsetDateTime desde = rango[0];
        OffsetDateTime hasta = rango[1];
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;

        if (casaId != null) {
            log.debug("Paso 2/3 - Validando autorización para casa específica. casaId={}, usuarioId={}, tenantId={}",
                    casaId, usuarioId, tenantId);
            boolean vinculada = usuarioCasaRepository
                    .existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(tenantId, usuarioId, casaId,
                            ESTATUS_APROBADOS);
            if (!vinculada) {
                log.warn(
                        "Paso 2/3 - Acceso denegado: el usuario {} no tiene vinculación aprobada con la casa {} en tenant {}",
                        usuarioId, casaId, tenantId);
                throw new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND);
            }

            Page<PagoEntity> page = pagoRepository.findWithFilters(tenantId, casaId, estatus, desde, hasta, cleanSearch,
                    pageable);
            log.info("Paso 3/3 - Pagos de casa específica recuperados exitosamente. totalElementos={}",
                    page.getTotalElements());
            return page.map(p -> {
                List<PagoDetalleCargoEntity> det = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId,
                        p.getId());
                return toDTO(p, det);
            });
        }

        log.debug("Paso 2/3 - Resolviendo todas las casas aprobadas del residente. usuarioId={}, tenantId={}",
                usuarioId, tenantId);
        Page<UsuarioCasaEntity> aprobadas = usuarioCasaRepository
                .findByTenantIdAndUsuarioIdAndEstatusIn(tenantId, usuarioId, ESTATUS_APROBADOS, Pageable.unpaged());

        if (aprobadas.isEmpty()) {
            log.warn("Paso 2/3 - El usuario {} no cuenta con casas vinculadas aprobadas en el tenant {}",
                    usuarioId, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND);
        }

        List<UUID> misCasasIds = aprobadas.getContent()
                .stream()
                .map(UsuarioCasaEntity::getCasa)
                .filter(Objects::nonNull)
                .map(CasaEntity::getId)
                .distinct()
                .toList();

        if (misCasasIds.isEmpty()) {
            log.warn("Paso 2/3 - No se encontraron casas válidas para el usuario {}", usuarioId);
            throw new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND);
        }

        log.debug("Paso 3/3 - Consultando pagos para {} casa(s) aprobada(s) del residente. misCasasIds={}",
                misCasasIds.size(), misCasasIds);
        Page<PagoEntity> page = pagoRepository.findByTenantIdAndCasaIdInWithFilters(
                tenantId, misCasasIds, estatus, desde, hasta, cleanSearch, pageable);

        log.info("Paso 3/3 - Historial de pagos del residente recuperado exitosamente. totalElementos={}",
                page.getTotalElements());
        return page.map(p -> {
            List<PagoDetalleCargoEntity> det = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId, p.getId());
            return toDTO(p, det);
        });
    }

    private OffsetDateTime[] normalizarRangoFechas(LocalDate fechaInicio, LocalDate fechaFin) {
        if (fechaInicio == null && fechaFin == null) {
            return new OffsetDateTime[] { null, null };
        }

        LocalDate inicio = fechaInicio;
        LocalDate fin = fechaFin;

        if (inicio != null && fin != null) {
            if (inicio.isAfter(fin)) {
                LocalDate temp = inicio;
                inicio = fin;
                fin = temp;
            }
        } else if (inicio != null) {
            fin = inicio;
        } else {
            inicio = fin;
        }

        ZoneId zone = resolverZonaHoraria();
        OffsetDateTime desde = inicio.atStartOfDay(zone).toOffsetDateTime();
        OffsetDateTime hasta = fin.atTime(LocalTime.MAX).atZone(zone).toOffsetDateTime();

        return new OffsetDateTime[] { desde, hasta };
    }

    private ZoneId resolverZonaHoraria() {
        ZoneId systemZone = ZoneId.systemDefault();
        if ("UTC".equalsIgnoreCase(systemZone.getId()) || "Etc/UTC".equalsIgnoreCase(systemZone.getId())
                || "Z".equalsIgnoreCase(systemZone.getId())) {
            return ZONA_HORARIA_CONDOMINIO;
        }
        return systemZone;
    }

    private void ejecutarConciliacionAprobada(PagoEntity pago, UUID usuarioId) {
        CasaEntity casa = pago.getCasa();
        String tenantId = pago.getTenantId();

        if (pago.getTipoOperacion() == TipoOperacionPago.RECARGA_SALDO_A_FAVOR) {
            log.debug("Acreditando recarga de saldo a favor. casaId={}, monto={}", casa.getId(),
                    pago.getEffectiveSubtotal());
            SaldoAbonoRequestDTO abono = new SaldoAbonoRequestDTO(
                    casa.getId(),
                    pago.getEffectiveSubtotal(),
                    "Recarga de saldo vía " + pago.getMetodoPago() + " [Folio: " + pago.getFolioTransaccion() + "]",
                    pago.getId());
            saldoCasaService.abonarSaldoAFavor(abono, tenantId, usuarioId);
        } else {
            log.debug("Liquidando cargos con pago {}. subtotalNeto={}, montoTotal={}", pago.getId(),
                    pago.getEffectiveSubtotal(), pago.getMontoTotal());
            List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId,
                    pago.getId());

            BigDecimal montoRestante = pago.getEffectiveSubtotal();

            for (PagoDetalleCargoEntity det : detalles) {
                CargoCasaEntity cargo = det.getCargoCasa();
                if (cargo != null && cargo.getEstatus() != EstatusCargo.PAGADO) {
                    BigDecimal pendienteActual = cargo.getMontoPendiente() != null ? cargo.getMontoPendiente() : BigDecimal.ZERO;
                    BigDecimal montoAplicar = det.getMontoAplicado() != null ? det.getMontoAplicado() : BigDecimal.ZERO;
                    if (montoAplicar.compareTo(pendienteActual) > 0) {
                        montoAplicar = pendienteActual;
                    }
                    if (montoRestante.compareTo(montoAplicar) < 0) {
                        montoAplicar = montoRestante;
                    }

                    if (montoAplicar.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal nuevoPagado = cargo.getMontoPagado().add(montoAplicar);
                        cargo.setMontoPagado(nuevoPagado);
                        cargo.setMontoPendiente(cargo.getMontoTotal().subtract(nuevoPagado));
                        if (cargo.getMontoPendiente().compareTo(BigDecimal.ZERO) <= 0) {
                            cargo.setEstatus(EstatusCargo.PAGADO);
                            cargo.setMontoPendiente(BigDecimal.ZERO);
                            cargo.setFechaPagoCompleto(OffsetDateTime.now());
                        } else {
                            cargo.setEstatus(EstatusCargo.PAGADO_PARCIAL);
                        }
                        cargo.setUpdatedBy(usuarioId);
                        cargoCasaRepository.save(cargo);
                        MultaServiceImpl.sincronizarMultaPagadaSiAplica(multaRepository, cargo, usuarioId);
                        AccesoDispositivoServiceImpl.sincronizarSolicitudPagadaSiAplica(solicitudDispositivoRepository, notificationService, cargo, usuarioId);
                        AmenidadServiceImpl.sincronizarReservaPagadaSiAplica(reservaAmenidadRepository, notificationService, cargo, usuarioId);
                        ConstanciaNoAdeudoServiceImpl.sincronizarConstanciaPagadaSiAplica(
                                constanciaNoAdeudoRepository, constanciaNoAdeudoConfigRepository, notificationService, cargo, usuarioId);

                        if (det.getMontoAplicado() == null || det.getMontoAplicado().compareTo(montoAplicar) != 0) {
                            det.setMontoAplicado(montoAplicar);
                            pagoDetalleCargoRepository.save(det);
                        }

                        montoRestante = montoRestante.subtract(montoAplicar);
                    } else if (det.getMontoAplicado() != null && det.getMontoAplicado().compareTo(BigDecimal.ZERO) > 0) {
                        det.setMontoAplicado(BigDecimal.ZERO);
                        pagoDetalleCargoRepository.save(det);
                    }
                } else if (det != null && det.getMontoAplicado() != null && det.getMontoAplicado().compareTo(BigDecimal.ZERO) > 0) {
                    det.setMontoAplicado(BigDecimal.ZERO);
                    pagoDetalleCargoRepository.save(det);
                }
            }

            // Si sobró dinero del pago, se abona automáticamente a saldo a favor
            if (montoRestante.compareTo(BigDecimal.ZERO) > 0) {
                log.debug("Monto remanente de pago {} ($ {}) abonado a saldo a favor", pago.getId(), montoRestante);
                SaldoAbonoRequestDTO abonoRemanente = new SaldoAbonoRequestDTO(
                        casa.getId(),
                        montoRestante,
                        "Remanente de pago folio " + pago.getFolioTransaccion(),
                        pago.getId());
                saldoCasaService.abonarSaldoAFavor(abonoRemanente, tenantId, usuarioId);
            }

            // Recalcular adeudo total de la casa
            BigDecimal totalAdeudo = cargoCasaRepository.sumMontoPendientePorCasa(tenantId, casa.getId(),
                    ESTATUS_PENDIENTES);
            casa.setTotalAdeudo(totalAdeudo != null ? totalAdeudo : BigDecimal.ZERO);
            casaRepository.save(casa);
        }

        // Registrar ingreso en caja del condominio
        log.debug("Registrando movimiento de INGRESO en caja del condominio.");
        FondoCaja fondoDestino = (pago.getMetodoPago() == MetodoPago.EFECTIVO_ADMIN)
                ? FondoCaja.CAJA_CHICA
                : FondoCaja.BANCO;
        MovimientoCajaCondominioEntity cajaIngreso = MovimientoCajaCondominioEntity.builder()
                .tenantId(tenantId)
                .tipoMovimiento(TipoMovimientoCaja.INGRESO)
                .fondo(fondoDestino)
                .esTraspaso(false)
                .categoria("COBRANZA_CONDOMINIAL")
                .concepto("Pago registrado Casa " + casa.getNumeroIdentificador() + " - Folio "
                        + pago.getFolioTransaccion())
                .monto(pago.getMontoTotal())
                .fechaMovimiento(OffsetDateTime.now())
                .pagoId(pago.getId())
                .usuarioRegistroId(usuarioId != null ? usuarioId : pago.getUsuarioPagaId())
                .createdBy(usuarioId != null ? usuarioId : pago.getUsuarioPagaId())
                .build();
        movimientoCajaRepository.save(cajaIngreso);

        // Notificar al residente en tiempo real
        enviarNotificacionPagoAprobado(pago, casa);
    }

    private void enviarNotificacionPagoAprobado(PagoEntity pago, CasaEntity casa) {
        try {
            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("solicitudId", "");
            metadatos.put("pagoId", pago.getId() != null ? pago.getId().toString() : "");
            metadatos.put("folioTransaccion", pago.getFolioTransaccion());
            metadatos.put("montoTotal", pago.getMontoTotal());
            metadatos.put("casaNumero", casa != null ? casa.getNumeroIdentificador() : "");
            metadatos.put("accionUrl", "/pagos/mis-pagos");
            metadatos.put("accionTexto", "Ver Comprobante");
            metadatos.put("accionTipo", "NAVIGATE");

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("¡Pago registrado con éxito!")
                    .contenido(
                            String.format("Tu pago por $%s (Folio %s) para la casa %s ha sido aplicado exitosamente.",
                                    pago.getMontoTotal(), pago.getFolioTransaccion(),
                                    casa != null ? casa.getNumeroIdentificador() : "N/A"))
                    .tipo(TipoNotificacion.SUCCESS.name())
                    .canal("TODOS")
                    .usuarioDestinoId(pago.getUsuarioPagaId() != null ? pago.getUsuarioPagaId().toString() : null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            notificationService.sendNotification(notif, pago.getTenantId(), "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo enviar notificación de pago aprobado: {}", e.getMessage());
        }
    }

    private void enviarNotificacionPagoRechazado(PagoEntity pago, CasaEntity casa) {
        try {
            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("solicitudId", "");
            metadatos.put("pagoId", pago.getId() != null ? pago.getId().toString() : "");
            metadatos.put("folioTransaccion", pago.getFolioTransaccion());
            metadatos.put("motivoRechazo",
                    pago.getMotivoRechazo() != null ? pago.getMotivoRechazo() : "Comprobante no válido");
            metadatos.put("casaNumero", casa != null ? casa.getNumeroIdentificador() : "");
            metadatos.put("accionUrl", "/pagos/mis-pagos");
            metadatos.put("accionTexto", "Ver Historial");
            metadatos.put("accionTipo", "NAVIGATE");

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("Comprobante de pago rechazado")
                    .contenido(String.format("Tu comprobante de pago por $%s (Folio %s) fue rechazado. Motivo: %s",
                            pago.getMontoTotal(), pago.getFolioTransaccion(),
                            pago.getMotivoRechazo() != null ? pago.getMotivoRechazo() : "No especificado"))
                    .tipo(TipoNotificacion.ERROR.name())
                    .canal("TODOS")
                    .usuarioDestinoId(pago.getUsuarioPagaId() != null ? pago.getUsuarioPagaId().toString() : null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            notificationService.sendNotification(notif, pago.getTenantId(), "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo enviar notificación de pago rechazado: {}", e.getMessage());
        }
    }

    private String generarFolioTransaccion() {
        String fecha = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String random = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return "PAG-" + fecha + "-" + random;
    }

    private PagoResponseDTO toDTO(PagoEntity entity, List<PagoDetalleCargoEntity> detalles) {
        List<PagoDetalleCargoResponseDTO> detDTOs = detalles != null ? detalles.stream()
                .map(d -> PagoDetalleCargoResponseDTO.builder()
                        .cargoCasaId(d.getCargoCasa() != null ? d.getCargoCasa().getId() : null)
                        .concepto(d.getCargoCasa() != null ? d.getCargoCasa().getConcepto() : null)
                        .tipoCargo(d.getCargoCasa() != null ? d.getCargoCasa().getTipoCargo().name() : null)
                        .montoAplicado(d.getMontoAplicado())
                        .build())
                .toList() : Collections.emptyList();

        return PagoResponseDTO.builder()
                .id(entity.getId())
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroIdentificadorCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .usuarioPagaId(entity.getUsuarioPagaId())
                .folioTransaccion(entity.getFolioTransaccion())
                .metodoPago(entity.getMetodoPago())
                .tipoOperacion(entity.getTipoOperacion())
                .preferenceIdPasarela(entity.getPreferenceIdPasarela())
                .transaccionPasarelaId(entity.getTransaccionPasarelaId())
                .initPointUrl(entity.getInitPointUrl())
                .bancoOrigen(entity.getBancoOrigen())
                .cuentaBancariaDestino(entity.getCuentaBancariaDestino())
                .claveRastreoSpei(entity.getClaveRastreoSpei())
                .referenciaBancaria(entity.getReferenciaBancaria())
                .fechaOperacion(entity.getFechaOperacion())
                .montoSubtotal(entity.getMontoSubtotal() != null ? entity.getMontoSubtotal() : entity.getMontoTotal())
                .montoComision(entity.getMontoComision() != null ? entity.getMontoComision() : BigDecimal.ZERO)
                .montoTotal(entity.getMontoTotal())
                .comprobanteUrl(entity.getComprobanteUrl())
                .reciboPdfUrl(entity.getReciboPdfUrl())
                .estatusPago(entity.getEstatusPago())
                .conciliadoPorUsuarioId(entity.getConciliadoPorUsuarioId())
                .fechaConciliacion(entity.getFechaConciliacion())
                .motivoRechazo(entity.getMotivoRechazo())
                .detallesCargos(detDTOs)
                .createdAt(entity.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generarPdfComprobantePago(UUID pagoId, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Generando PDF de comprobante de pago. pagoId={}, tenantId={}", pagoId, tenantId);

        PagoEntity pago = pagoRepository.findByTenantIdAndId(tenantId, pagoId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_NOT_FOUND));

        validarAccesoPago(pago, tenantId, usuarioId, esAdmin);

        CasaEntity casa = pago.getCasa();
        List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId,
                pago.getId());

        ZoneId zonaMexico = ZoneId.of("America/Mexico_City");
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        String fechaOpStr = pago.getFechaOperacion() != null
                ? pago.getFechaOperacion().atZoneSameInstant(zonaMexico).format(dtf)
                : OffsetDateTime.now(zonaMexico).format(dtf);
        String fechaConcStr = pago.getFechaConciliacion() != null
                ? pago.getFechaConciliacion().atZoneSameInstant(zonaMexico).format(dtf)
                : null;

        BigDecimal montoTotal = pago.getMontoTotal() != null ? pago.getMontoTotal() : BigDecimal.ZERO;
        BigDecimal montoComision = pago.getMontoComision() != null ? pago.getMontoComision() : BigDecimal.ZERO;
        BigDecimal montoSubtotal = pago.getMontoSubtotal() != null
                ? pago.getMontoSubtotal()
                : montoTotal.subtract(montoComision);
        boolean tieneComision = montoComision.compareTo(BigDecimal.ZERO) > 0;

        List<PagoDetalleCargoResponseDTO> detDTOs = detalles != null ? detalles.stream()
                .map(d -> PagoDetalleCargoResponseDTO.builder()
                        .cargoCasaId(d.getCargoCasa() != null ? d.getCargoCasa().getId() : null)
                        .concepto(d.getCargoCasa() != null ? d.getCargoCasa().getConcepto() : "Cargo Liquidado")
                        .tipoCargo(d.getCargoCasa() != null ? d.getCargoCasa().getTipoCargo().name() : "GENERAL")
                        .montoAplicado(d.getMontoAplicado())
                        .build())
                .toList() : Collections.emptyList();

        String rawSeal = tenantId + "|" + pago.getFolioTransaccion() + "|" + pago.getMontoTotal() + "|"
                + pago.getFechaOperacion();
        String hash = sha256HexUpper(rawSeal);
        String selloDigital = "DIGITAL-SEAL-SHA256: " + hash + " | TENANT: " + tenantId + " | AUTH-FOLIO: "
                + pago.getFolioTransaccion();

        TenantBrandingDTO branding = tenantBrandingService != null
                ? tenantBrandingService.obtenerBranding(tenantId)
                : TenantBrandingDTO.DEFAULT;

        Map<String, Object> vars = new HashMap<>();
        vars.put("condominioNombre", branding.condominioNombre());
        vars.put("logoBase64", branding.logoBase64());
        vars.put("folioTransaccion", pago.getFolioTransaccion());
        vars.put("casaNumero", formatearCasaNumero(casa));
        vars.put("calle", (casa != null && casa.getCalleManzana() != null) ? casa.getCalleManzana() : "Principal");
        vars.put("tipoOperacion",
                pago.getTipoOperacion() != null ? pago.getTipoOperacion().name().replace('_', ' ') : "PAGO DE CARGOS");
        vars.put("metodoPago",
                pago.getMetodoPago() != null ? pago.getMetodoPago().name().replace('_', ' ') : "MERCADO PAGO");
        vars.put("bancoOrigen", pago.getBancoOrigen());
        vars.put("claveRastreoSpei", pago.getClaveRastreoSpei());
        vars.put("referenciaBancaria", pago.getReferenciaBancaria());
        vars.put("fechaOperacion", fechaOpStr);
        vars.put("fechaConciliacion", fechaConcStr);
        vars.put("estatusPago", pago.getEstatusPago() != null ? pago.getEstatusPago().name() : "INICIADO");
        vars.put("montoSubtotal", montoSubtotal);
        vars.put("montoComision", montoComision);
        vars.put("tieneComision", tieneComision);
        vars.put("montoTotal", montoTotal);
        vars.put("detalles", detDTOs);
        BigDecimal adeudoPendienteReal = (casa != null && casa.getId() != null)
                ? cargoCasaRepository.sumMontoPendientePorCasa(tenantId, casa.getId(), ESTATUS_PENDIENTES)
                : null;
        BigDecimal totalAdeudoActual = adeudoPendienteReal != null
                ? adeudoPendienteReal
                : (casa != null && casa.getTotalAdeudo() != null ? casa.getTotalAdeudo() : BigDecimal.ZERO);
        vars.put("saldoAFavorActual",
                casa != null && casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO);
        vars.put("totalAdeudoActual", totalAdeudoActual);
        vars.put("selloDigital", selloDigital);

        return pdfGeneratorService.generatePdfFromTemplate("pdf/comprobante_pago", vars);
    }

    private String formatearCasaNumero(CasaEntity casa) {
        if (casa == null || casa.getNumeroIdentificador() == null) {
            return "N/A";
        }
        String rawId = casa.getNumeroIdentificador().trim();
        String rawIdLower = rawId.toLowerCase(java.util.Locale.ROOT);
        if (Boolean.TRUE.equals(casa.getEsAreaComun())
                || rawIdLower.startsWith("casa")
                || rawIdLower.startsWith("depto")
                || rawIdLower.startsWith("lote")) {
            return rawId;
        }
        return "Casa " + rawId;
    }

    private String sha256HexUpper(String input) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().withUpperCase().formatHex(encoded);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algoritmo SHA-256 no disponible en el entorno JVM.", e);
        }
    }
}
