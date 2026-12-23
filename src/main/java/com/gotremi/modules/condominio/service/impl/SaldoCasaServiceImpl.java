package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.core.pdf.dto.TenantBrandingDTO;
import com.gotremi.core.pdf.service.PdfGeneratorService;
import com.gotremi.core.pdf.service.TenantBrandingService;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.EstadoCuentaCasaDTO;
import com.gotremi.modules.condominio.dto.SaldoAbonoRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoAjusteManualRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoDevolucionRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoMovimientoResponseDTO;
import com.gotremi.modules.condominio.dto.SaldoReversaRequestDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity;
import com.gotremi.modules.condominio.entity.PagoEntity;
import com.gotremi.modules.condominio.entity.SaldoCasaMovimientoEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoAjusteSaldo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoMovimientoSaldo;
import com.gotremi.modules.condominio.enums.TipoOperacionPago;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.ConstanciaNoAdeudoConfigRepository;
import com.gotremi.modules.condominio.repository.ConstanciaNoAdeudoRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
import com.gotremi.modules.condominio.repository.PagoDetalleCargoRepository;
import com.gotremi.modules.condominio.repository.PagoRepository;
import com.gotremi.modules.condominio.repository.ReservaAmenidadRepository;
import com.gotremi.modules.condominio.repository.SaldoCasaMovimientoRepository;
import com.gotremi.modules.condominio.repository.SolicitudDispositivoRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.SaldoCasaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SaldoCasaServiceImpl implements SaldoCasaService {

    private static final UUID SYSTEM_FALLBACK_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final CasaRepository casaRepository;
    private final SaldoCasaMovimientoRepository saldoMovimientoRepository;
    private final CargoCasaRepository cargoCasaRepository;
    private final UsuarioCasaRepository usuarioCasaRepository;
    private final PdfGeneratorService pdfGeneratorService;
    private final TenantBrandingService tenantBrandingService;
    private final PagoRepository pagoRepository;
    private final PagoDetalleCargoRepository pagoDetalleCargoRepository;
    private final MultaRepository multaRepository;
    private final SolicitudDispositivoRepository solicitudDispositivoRepository;
    private final NotificationService notificationService;
    private final ReservaAmenidadRepository reservaAmenidadRepository;
    private final ConstanciaNoAdeudoRepository constanciaNoAdeudoRepository;
    private final ConstanciaNoAdeudoConfigRepository constanciaNoAdeudoConfigRepository;

    private static final String FIELD_FECHA_MOVIMIENTO = "fechaMovimiento";
    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");
    private static final DateTimeFormatter PDF_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter PDF_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private static final String[] NOMBRES_MESES = {
            "", "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
            "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    };

    private static final List<EstatusCargo> ESTATUS_PENDIENTES = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO);

    private static final List<EstatusAprobacion> ESTATUS_APROBADOS = List.of(
            EstatusAprobacion.APROBADO_ADMIN,
            EstatusAprobacion.APROBADO_DUENO);

    @Override
    @Transactional
    public SaldoMovimientoResponseDTO abonarSaldoAFavor(SaldoAbonoRequestDTO requestDTO, String tenantId,
            UUID usuarioEjecutor) {
        log.debug("Paso 1/5 - Validando abono a saldo a favor. tenantId={}, casaId={}, monto={}",
                tenantId, requestDTO.casaId(), requestDTO.monto());

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, requestDTO.casaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (requestDTO.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_SALDO_MONTO_INVALIDO);
        }

        BigDecimal saldoAnterior = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;
        BigDecimal saldoConAbono = saldoAnterior.add(requestDTO.monto());
        casa.setSaldoAFavor(saldoConAbono);

        log.debug("Paso 2/5 - Registrando movimiento de ABONO en ledger de saldo.");
        OffsetDateTime now = OffsetDateTime.now();
        SaldoCasaMovimientoEntity abonoMov = SaldoCasaMovimientoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .tipoMovimiento(TipoMovimientoSaldo.ABONO)
                .monto(requestDTO.monto())
                .saldoAnterior(saldoAnterior)
                .saldoNuevo(saldoConAbono)
                .motivo(requestDTO.motivo().trim())
                .pagoId(requestDTO.pagoId())
                .fechaMovimiento(now)
                .createdBy(usuarioEjecutor)
                .build();

        SaldoCasaMovimientoEntity savedAbono = saldoMovimientoRepository.save(abonoMov);

        log.debug("Paso 3/5 - Ejecutando amortización automática FIFO de cargos pendientes.");
        amortizarCargosPendientesConSaldo(casa, usuarioEjecutor);

        log.debug("Paso 4/5 - Recalculando adeudo total de la casa.");
        actualizarTotalAdeudoCasa(casa);

        log.info("Paso 5/5 - Abono aplicado exitosamente. casaId={}, saldoFinal={}", casa.getId(),
                casa.getSaldoAFavor());
        return SaldoMovimientoResponseDTO.fromEntity(savedAbono);
    }

    @Override
    @Transactional
    public SaldoMovimientoResponseDTO reversarAbono(UUID abonoId, SaldoReversaRequestDTO requestDTO, String tenantId,
            UUID usuarioEjecutor) {
        log.debug("Paso 1/5 - Validando existencia y procedencia del abono a reversar. tenantId={}, abonoId={}",
                tenantId, abonoId);

        if (requestDTO.motivo() == null || requestDTO.motivo().trim().length() < 10) {
            throw new CondominioException(CondominioErrorCode.ERR_SALDO_MOTIVO_REQUERIDO);
        }

        SaldoCasaMovimientoEntity abonoMov = saldoMovimientoRepository.findByTenantIdAndId(tenantId, abonoId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_SALDO_MOVIMIENTO_NOT_FOUND));

        if (abonoMov.getTipoMovimiento() != TipoMovimientoSaldo.ABONO) {
            throw new CondominioException(CondominioErrorCode.ERR_SALDO_NO_REVERSABLE,
                    "Solo se pueden reversar movimientos de tipo ABONO.");
        }

        if (Boolean.TRUE.equals(abonoMov.getEsReversado())) {
            throw new CondominioException(CondominioErrorCode.ERR_SALDO_NO_REVERSABLE,
                    "El abono ya se encuentra reversado previamente.");
        }

        CasaEntity casa = abonoMov.getCasa();
        BigDecimal montoAbono = abonoMov.getMonto();
        BigDecimal saldoActual = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;

        log.debug(
                "Paso 2/5 - Reversando saldo a favor y reaperturando cargos amortizados si aplica. montoAbono={}, saldoActual={}",
                montoAbono, saldoActual);

        if (saldoActual.compareTo(montoAbono) >= 0) {
            // Caso A: El saldo disponible cubre completamente la anulación
            casa.setSaldoAFavor(saldoActual.subtract(montoAbono));
        } else {
            // Caso B: El abono ya se consumió parcial o totalmente en liquidación de cargos
            BigDecimal faltanteARecuperar = montoAbono.subtract(saldoActual);
            casa.setSaldoAFavor(BigDecimal.ZERO);

            List<CargoCasaEntity> cargosPagados = cargoCasaRepository.findCargosPagadosParaReversa(tenantId,
                    casa.getId());
            for (CargoCasaEntity cargo : cargosPagados) {
                if (faltanteARecuperar.compareTo(BigDecimal.ZERO) <= 0) {
                    break;
                }
                BigDecimal pagadoEnCargo = cargo.getMontoPagado() != null ? cargo.getMontoPagado() : BigDecimal.ZERO;
                if (pagadoEnCargo.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                if (pagadoEnCargo.compareTo(faltanteARecuperar) >= 0) {
                    BigDecimal nuevoPagado = pagadoEnCargo.subtract(faltanteARecuperar);
                    cargo.setMontoPagado(nuevoPagado);
                    cargo.setMontoPendiente(cargo.getMontoTotal().subtract(nuevoPagado));
                    cargo.setEstatus(nuevoPagado.compareTo(BigDecimal.ZERO) == 0 ? EstatusCargo.PENDIENTE
                            : EstatusCargo.PAGADO_PARCIAL);
                    cargo.setUpdatedBy(usuarioEjecutor);
                    cargoCasaRepository.save(cargo);
                    faltanteARecuperar = BigDecimal.ZERO;
                } else {
                    cargo.setMontoPagado(BigDecimal.ZERO);
                    cargo.setMontoPendiente(cargo.getMontoTotal());
                    cargo.setEstatus(EstatusCargo.PENDIENTE);
                    cargo.setUpdatedBy(usuarioEjecutor);
                    cargoCasaRepository.save(cargo);
                    faltanteARecuperar = faltanteARecuperar.subtract(pagadoEnCargo);
                }
            }
        }

        actualizarTotalAdeudoCasa(casa);

        log.debug("Paso 3/5 - Registrando contra-asiento de AJUSTE por reversa en ledger contable.");
        OffsetDateTime now = OffsetDateTime.now();
        SaldoCasaMovimientoEntity ajusteMov = SaldoCasaMovimientoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .tipoMovimiento(TipoMovimientoSaldo.AJUSTE)
                .monto(montoAbono)
                .saldoAnterior(saldoActual)
                .saldoNuevo(casa.getSaldoAFavor())
                .motivo("Reversa de abono (" + abonoId + "): " + requestDTO.motivo().trim())
                .movimientoOrigenId(abonoId)
                .comprobanteUrl(requestDTO.comprobanteUrl())
                .fechaMovimiento(now)
                .createdBy(usuarioEjecutor)
                .build();

        SaldoCasaMovimientoEntity savedAjuste = saldoMovimientoRepository.save(ajusteMov);

        log.debug("Paso 4/5 - Marcando el abono original como reversado para evitar duplicidad.");
        abonoMov.setEsReversado(true);
        saldoMovimientoRepository.save(abonoMov);

        log.info(
                "Paso 5/5 - Reversa contable de abono finalizada exitosamente. abonoId={}, casaId={}, nuevoSaldo={}, adeudoTotal={}",
                abonoId, casa.getId(), casa.getSaldoAFavor(), casa.getTotalAdeudo());
        return SaldoMovimientoResponseDTO.fromEntity(savedAjuste);
    }

    @Override
    @Transactional
    public SaldoMovimientoResponseDTO devolverSaldoAFavor(SaldoDevolucionRequestDTO requestDTO, String tenantId,
            UUID usuarioEjecutor) {
        log.debug("Paso 1/4 - Validando solicitud de devolución de saldo a favor. tenantId={}, casaId={}, monto={}",
                tenantId, requestDTO.casaId(), requestDTO.monto());

        if (requestDTO.motivo() == null || requestDTO.motivo().trim().length() < 10) {
            throw new CondominioException(CondominioErrorCode.ERR_SALDO_MOTIVO_REQUERIDO);
        }

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, requestDTO.casaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (requestDTO.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_SALDO_MONTO_INVALIDO);
        }

        BigDecimal saldoDisponible = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;
        if (requestDTO.monto().compareTo(saldoDisponible) > 0) {
            throw new CondominioException(CondominioErrorCode.ERR_SALDO_DEVOLUCION_EXCEDE);
        }

        log.debug("Paso 2/4 - Deduciendo saldo a favor de la casa. saldoAnterior={}, devuelto={}", saldoDisponible,
                requestDTO.monto());
        BigDecimal saldoNuevo = saldoDisponible.subtract(requestDTO.monto());
        casa.setSaldoAFavor(saldoNuevo);
        casaRepository.save(casa);

        log.debug("Paso 3/4 - Asentando movimiento de DEVOLUCION en ledger contable.");
        String motivoDetalle = "Devolución de fondos: " + requestDTO.motivo().trim()
                + (requestDTO.referencia() != null && !requestDTO.referencia().isBlank()
                        ? " [Ref: " + requestDTO.referencia().trim() + "]"
                        : "");

        SaldoCasaMovimientoEntity devolucionMov = SaldoCasaMovimientoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .tipoMovimiento(TipoMovimientoSaldo.DEVOLUCION)
                .monto(requestDTO.monto())
                .saldoAnterior(saldoDisponible)
                .saldoNuevo(saldoNuevo)
                .motivo(motivoDetalle)
                .comprobanteUrl(requestDTO.comprobanteUrl())
                .fechaMovimiento(OffsetDateTime.now())
                .createdBy(usuarioEjecutor)
                .build();

        SaldoCasaMovimientoEntity savedDevolucion = saldoMovimientoRepository.save(devolucionMov);

        log.info(
                "Paso 4/4 - Devolución de saldo procesada exitosamente. casaId={}, montoDevuelto={}, saldoRemanente={}",
                casa.getId(), requestDTO.monto(), saldoNuevo);
        return SaldoMovimientoResponseDTO.fromEntity(savedDevolucion);
    }

    @Override
    @Transactional
    public SaldoMovimientoResponseDTO ajustarSaldoManual(SaldoAjusteManualRequestDTO requestDTO, String tenantId,
            UUID usuarioEjecutor) {
        log.debug("Paso 1/4 - Validando ajuste contable manual de saldo. tenantId={}, casaId={}, tipo={}, monto={}",
                tenantId, requestDTO.casaId(), requestDTO.tipoAjuste(), requestDTO.monto());

        if (requestDTO.motivo() == null || requestDTO.motivo().trim().length() < 10) {
            throw new CondominioException(CondominioErrorCode.ERR_SALDO_MOTIVO_REQUERIDO);
        }

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, requestDTO.casaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (requestDTO.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_SALDO_MONTO_INVALIDO);
        }

        BigDecimal saldoAnterior = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;
        BigDecimal saldoNuevo;
        String motivoCompleto;

        if (requestDTO.tipoAjuste() == TipoAjusteSaldo.CREDITO_A_FAVOR) {
            log.debug("Paso 2/4 - Aplicando crédito/bonificación manual al saldo a favor.");
            saldoNuevo = saldoAnterior.add(requestDTO.monto());
            casa.setSaldoAFavor(saldoNuevo);
            motivoCompleto = "Ajuste a favor (Crédito): " + requestDTO.motivo().trim();

            SaldoCasaMovimientoEntity ajusteMov = SaldoCasaMovimientoEntity.builder()
                    .tenantId(tenantId)
                    .casa(casa)
                    .tipoMovimiento(TipoMovimientoSaldo.AJUSTE)
                    .monto(requestDTO.monto())
                    .saldoAnterior(saldoAnterior)
                    .saldoNuevo(saldoNuevo)
                    .motivo(motivoCompleto)
                    .comprobanteUrl(requestDTO.comprobanteUrl())
                    .fechaMovimiento(OffsetDateTime.now())
                    .createdBy(usuarioEjecutor)
                    .build();

            SaldoCasaMovimientoEntity saved = saldoMovimientoRepository.save(ajusteMov);
            amortizarCargosPendientesConSaldo(casa, usuarioEjecutor);
            actualizarTotalAdeudoCasa(casa);

            log.info("Paso 4/4 - Ajuste a favor aplicado exitosamente. casaId={}, saldoFinal={}", casa.getId(),
                    casa.getSaldoAFavor());
            return SaldoMovimientoResponseDTO.fromEntity(saved);
        } else {
            log.debug("Paso 2/4 - Aplicando débito/deducción manual al saldo a favor.");
            if (requestDTO.monto().compareTo(saldoAnterior) > 0) {
                throw new CondominioException(CondominioErrorCode.ERR_SALDO_INSUFICIENTE);
            }
            saldoNuevo = saldoAnterior.subtract(requestDTO.monto());
            casa.setSaldoAFavor(saldoNuevo);
            motivoCompleto = "Ajuste correctivo (Débito): " + requestDTO.motivo().trim();

            SaldoCasaMovimientoEntity ajusteMov = SaldoCasaMovimientoEntity.builder()
                    .tenantId(tenantId)
                    .casa(casa)
                    .tipoMovimiento(TipoMovimientoSaldo.AJUSTE)
                    .monto(requestDTO.monto())
                    .saldoAnterior(saldoAnterior)
                    .saldoNuevo(saldoNuevo)
                    .motivo(motivoCompleto)
                    .comprobanteUrl(requestDTO.comprobanteUrl())
                    .fechaMovimiento(OffsetDateTime.now())
                    .createdBy(usuarioEjecutor)
                    .build();

            SaldoCasaMovimientoEntity saved = saldoMovimientoRepository.save(ajusteMov);
            actualizarTotalAdeudoCasa(casa);

            log.info("Paso 4/4 - Ajuste correctivo aplicado exitosamente. casaId={}, saldoFinal={}", casa.getId(),
                    casa.getSaldoAFavor());
            return SaldoMovimientoResponseDTO.fromEntity(saved);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SaldoMovimientoResponseDTO> listarMovimientosPorCasa(UUID casaId, String tenantId,
            TipoMovimientoSaldo tipoMovimiento, Pageable pageable) {
        log.debug("Consultando movimientos de saldo. casaId={}, tenantId={}, tipoMovimiento={}, page={}",
                casaId, tenantId, tipoMovimiento, pageable.getPageNumber());
        Page<SaldoCasaMovimientoEntity> page = saldoMovimientoRepository
                .findByTenantIdAndCasaIdAndTipoMovimiento(tenantId, casaId, tipoMovimiento, pageable);
        return page.map(SaldoMovimientoResponseDTO::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SaldoMovimientoResponseDTO> listarMovimientosPorCasa(UUID casaId, String tenantId,
            TipoMovimientoSaldo tipoMovimiento, String search, LocalDate fechaInicio, LocalDate fechaFin,
            Pageable pageable) {
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        ZoneId zone = resolverZonaHoraria();
        OffsetDateTime desde = fechaInicio != null
                ? fechaInicio.atStartOfDay(zone).toOffsetDateTime()
                : null;
        OffsetDateTime hasta = fechaFin != null
                ? fechaFin.atTime(LocalTime.MAX).atZone(zone).toOffsetDateTime()
                : null;

        log.debug(
                "Consultando movimientos de saldo con filtros. casaId={}, tenantId={}, tipoMovimiento={}, search={}, desde={}, hasta={}, page={}",
                casaId, tenantId, tipoMovimiento, cleanSearch, desde, hasta,
                (pageable != null && pageable.isPaged()) ? pageable.getPageNumber() : 0);

        Page<SaldoCasaMovimientoEntity> page = saldoMovimientoRepository.findMovimientosConFiltros(
                tenantId, casaId, tipoMovimiento, cleanSearch, desde, hasta, pageable);
        return page.map(SaldoMovimientoResponseDTO::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SaldoMovimientoResponseDTO> listarMisMovimientosSaldo(UUID casaId, String tenantId, UUID usuarioId,
            TipoMovimientoSaldo tipoMovimiento, String search, LocalDate fechaInicio, LocalDate fechaFin,
            Pageable pageable) {
        UUID targetCasaId = resolverCasaIdResidente(casaId, tenantId, usuarioId);
        return listarMovimientosPorCasa(targetCasaId, tenantId, tipoMovimiento, search, fechaInicio, fechaFin, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public EstadoCuentaCasaDTO consultarEstadoCuentaCasa(UUID casaId, String tenantId) {
        log.debug("Paso 1/3 - Consultando estado de cuenta integral. casaId={}, tenantId={}", casaId, tenantId);

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, casaId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        log.debug("Paso 2/3 - Recuperando cargos pendientes y últimos movimientos.");
        List<CargoCasaEntity> cargosPendientes = cargoCasaRepository.findCargosPendientesPorCasaOrdenados(
                tenantId, casaId, ESTATUS_PENDIENTES);

        Pageable ultimosDiez = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, FIELD_FECHA_MOVIMIENTO));
        Page<SaldoMovimientoResponseDTO> pageMovimientos = saldoMovimientoRepository
                .findByTenantIdAndCasaIdAndTipoMovimiento(tenantId, casaId, null, ultimosDiez)
                .map(SaldoMovimientoResponseDTO::fromEntity);
        List<SaldoMovimientoResponseDTO> ultimosMovimientos = pageMovimientos.getContent();

        BigDecimal totalAdeudoConsolidado = !cargosPendientes.isEmpty()
                ? cargosPendientes.stream()
                        .map(c -> c.getMontoPendiente() != null ? c.getMontoPendiente() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                : (casa.getTotalAdeudo() != null ? casa.getTotalAdeudo() : BigDecimal.ZERO);

        List<CargoCasaResponseDTO> cargosDTO = mapearCargosConTrazabilidadPago(tenantId, cargosPendientes);

        EstadoCuentaCasaDTO.PaginacionMetadataDTO cargosPaginacion = new EstadoCuentaCasaDTO.PaginacionMetadataDTO(
                0,
                Math.max(1, cargosDTO.size()),
                cargosDTO.size(),
                cargosDTO.isEmpty() ? 0 : 1,
                false,
                false);

        EstadoCuentaCasaDTO.PaginacionMetadataDTO movimientosPaginacion = EstadoCuentaCasaDTO.PaginacionMetadataDTO
                .fromPage(pageMovimientos);

        log.info("Paso 3/3 - Estado de cuenta consolidado exitosamente para casa {}", casa.getNumeroIdentificador());
        return new EstadoCuentaCasaDTO(
                casa.getId(),
                casa.getNumeroIdentificador(),
                casa.getCalleManzana(),
                casa.getSaldoAFavor(),
                totalAdeudoConsolidado,
                cargosDTO,
                ultimosMovimientos,
                cargosPaginacion,
                movimientosPaginacion);
    }

    @Override
    @Transactional(readOnly = true)
    public EstadoCuentaCasaDTO consultarEstadoCuentaCasa(
            UUID casaId,
            String tenantId,
            String searchCargo,
            TipoCargo tipoCargo,
            EstatusCargo estatusCargo,
            Integer anio,
            Integer mes,
            int cargosPage,
            int cargosSize,
            TipoMovimientoSaldo tipoMovimiento,
            String searchMovimiento,
            LocalDate fechaInicioMov,
            LocalDate fechaFinMov,
            int movimientosPage,
            int movimientosSize) {

        log.debug(
                "Paso 1/4 - Consultando estado de cuenta paginado y filtrado. casaId={}, tenantId={}, searchCargo={}, tipoCargo={}, estatusCargo={}, periodo={}/{}, cargosPage={}, cargosSize={}, tipoMov={}, searchMov={}, movPage={}, movSize={}",
                casaId, tenantId, searchCargo, tipoCargo, estatusCargo, anio, mes, cargosPage, cargosSize,
                tipoMovimiento, searchMovimiento, movimientosPage, movimientosSize);

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, casaId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        List<EstatusCargo> estatusesFiltro = estatusCargo != null
                ? List.of(estatusCargo)
                : ESTATUS_PENDIENTES;
        String cleanSearchCargo = (searchCargo != null && !searchCargo.isBlank()) ? searchCargo.trim() : null;

        int safeCargosPage = Math.max(0, cargosPage);
        int safeCargosSize = Math.min(100, Math.max(1, cargosSize));
        Pageable cargosPageable = PageRequest.of(safeCargosPage, safeCargosSize);

        log.debug("Paso 2/4 - Consultando página de cargos y adeudo global real de la casa.");
        Page<CargoCasaEntity> pageCargos = cargoCasaRepository.findCargosEstadoCuentaConFiltros(
                tenantId,
                casaId,
                estatusesFiltro,
                tipoCargo,
                anio,
                mes,
                cleanSearchCargo,
                cargosPageable);

        BigDecimal adeudoGlobalReal = cargoCasaRepository.sumMontoPendientePorCasa(
                tenantId, casaId, ESTATUS_PENDIENTES);
        BigDecimal totalAdeudoConsolidado = adeudoGlobalReal != null
                ? adeudoGlobalReal
                : (casa.getTotalAdeudo() != null ? casa.getTotalAdeudo() : BigDecimal.ZERO);

        List<CargoCasaResponseDTO> cargosDTO = mapearCargosConTrazabilidadPago(tenantId, pageCargos.getContent());

        log.debug("Paso 3/4 - Consultando página de movimientos del monedero de saldo a favor.");
        int safeMovPage = Math.max(0, movimientosPage);
        int safeMovSize = Math.min(100, Math.max(1, movimientosSize));
        Pageable movPageable = PageRequest.of(
                safeMovPage,
                safeMovSize,
                Sort.by(Sort.Direction.DESC, FIELD_FECHA_MOVIMIENTO));

        Page<SaldoMovimientoResponseDTO> pageMovimientos = listarMovimientosPorCasa(
                casaId,
                tenantId,
                tipoMovimiento,
                searchMovimiento,
                fechaInicioMov,
                fechaFinMov,
                movPageable);

        log.info(
                "Paso 4/4 - Estado de cuenta paginado consolidado exitosamente para casa {} (cargos={}/{}, movimientos={}/{})",
                casa.getNumeroIdentificador(),
                cargosDTO.size(),
                pageCargos.getTotalElements(),
                pageMovimientos.getNumberOfElements(),
                pageMovimientos.getTotalElements());

        return new EstadoCuentaCasaDTO(
                casa.getId(),
                casa.getNumeroIdentificador(),
                casa.getCalleManzana(),
                casa.getSaldoAFavor(),
                totalAdeudoConsolidado,
                cargosDTO,
                pageMovimientos.getContent(),
                EstadoCuentaCasaDTO.PaginacionMetadataDTO.fromPage(pageCargos),
                EstadoCuentaCasaDTO.PaginacionMetadataDTO.fromPage(pageMovimientos));
    }

    @Override
    @Transactional(readOnly = true)
    public EstadoCuentaCasaDTO consultarMiEstadoCuenta(UUID casaId, String tenantId, UUID usuarioId) {
        UUID targetCasaId = resolverCasaIdResidente(casaId, tenantId, usuarioId);
        log.debug("Paso 2/2 - Consultando estado de cuenta para casa asociada {}", targetCasaId);
        return consultarEstadoCuentaCasa(targetCasaId, tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public EstadoCuentaCasaDTO consultarMiEstadoCuenta(
            UUID casaId,
            String tenantId,
            UUID usuarioId,
            String searchCargo,
            TipoCargo tipoCargo,
            EstatusCargo estatusCargo,
            Integer anio,
            Integer mes,
            int cargosPage,
            int cargosSize,
            TipoMovimientoSaldo tipoMovimiento,
            String searchMovimiento,
            LocalDate fechaInicioMov,
            LocalDate fechaFinMov,
            int movimientosPage,
            int movimientosSize) {
        UUID targetCasaId = resolverCasaIdResidente(casaId, tenantId, usuarioId);
        log.debug("Paso 2/2 - Consultando estado de cuenta paginado y filtrado para casa asociada {}", targetCasaId);
        return consultarEstadoCuentaCasa(
                targetCasaId,
                tenantId,
                searchCargo,
                tipoCargo,
                estatusCargo,
                anio,
                mes,
                cargosPage,
                cargosSize,
                tipoMovimiento,
                searchMovimiento,
                fechaInicioMov,
                fechaFinMov,
                movimientosPage,
                movimientosSize);
    }

    private List<CargoCasaResponseDTO> mapearCargosConTrazabilidadPago(String tenantId, List<CargoCasaEntity> cargos) {
        if (cargos == null || cargos.isEmpty()) {
            return List.of();
        }
        Map<UUID, PagoEntity> ultimoPagoPorCargo = new HashMap<>();
        if (pagoDetalleCargoRepository != null) {
            List<UUID> cargoIdsConPago = cargos.stream()
                    .filter(c -> c.getId() != null
                            && c.getMontoPagado() != null
                            && c.getMontoPagado().compareTo(BigDecimal.ZERO) > 0)
                    .map(CargoCasaEntity::getId)
                    .toList();
            if (!cargoIdsConPago.isEmpty()) {
                List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository
                        .findDetallesPagosAprobadosPorCargos(tenantId, cargoIdsConPago);
                if (detalles != null) {
                    for (PagoDetalleCargoEntity det : detalles) {
                        if (det.getCargoCasa() != null && det.getPago() != null) {
                            ultimoPagoPorCargo.putIfAbsent(det.getCargoCasa().getId(), det.getPago());
                        }
                    }
                }
            }
        }
        return cargos.stream()
                .map(c -> {
                    PagoEntity pago = ultimoPagoPorCargo.get(c.getId());
                    return pago != null
                            ? CargoCasaResponseDTO.fromEntity(c, pago.getId(), pago.getFolioTransaccion(), pago.getMetodoPago())
                            : CargoCasaResponseDTO.fromEntity(c);
                })
                .toList();
    }

    private void amortizarCargosPendientesConSaldo(CasaEntity casa, UUID usuarioEjecutor) {
        List<CargoCasaEntity> cargosPendientes = cargoCasaRepository.findCargosPendientesPorCasaOrdenados(
                casa.getTenantId(), casa.getId(), ESTATUS_PENDIENTES);

        BigDecimal saldoDisponible = casa.getSaldoAFavor();
        OffsetDateTime now = OffsetDateTime.now();

        for (CargoCasaEntity cargo : cargosPendientes) {
            if (saldoDisponible.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }

            BigDecimal pendiente = cargo.getMontoPendiente();
            if (saldoDisponible.compareTo(pendiente) >= 0) {
                // Liquidar completamente el cargo
                saldoDisponible = saldoDisponible.subtract(pendiente);
                cargo.setMontoPagado(cargo.getMontoTotal());
                cargo.setMontoPendiente(BigDecimal.ZERO);
                cargo.setEstatus(EstatusCargo.PAGADO);
                cargo.setFechaPagoCompleto(now);
                cargo.setUpdatedBy(usuarioEjecutor);
                cargoCasaRepository.save(cargo);
                MultaServiceImpl.sincronizarMultaPagadaSiAplica(multaRepository, cargo, usuarioEjecutor);
                AccesoDispositivoServiceImpl.sincronizarSolicitudPagadaSiAplica(solicitudDispositivoRepository, notificationService, cargo, usuarioEjecutor);
                AmenidadServiceImpl.sincronizarReservaPagadaSiAplica(reservaAmenidadRepository, notificationService, cargo, usuarioEjecutor);
                ConstanciaNoAdeudoServiceImpl.sincronizarConstanciaPagadaSiAplica(
                        constanciaNoAdeudoRepository, constanciaNoAdeudoConfigRepository, notificationService, cargo, usuarioEjecutor);

                UUID pagoId = registrarPagoConSaldoAFavor(casa, cargo, pendiente, now, usuarioEjecutor);

                SaldoCasaMovimientoEntity mov = SaldoCasaMovimientoEntity.builder()
                        .tenantId(casa.getTenantId())
                        .casa(casa)
                        .tipoMovimiento(TipoMovimientoSaldo.CARGO)
                        .monto(pendiente)
                        .saldoAnterior(saldoDisponible.add(pendiente))
                        .saldoNuevo(saldoDisponible)
                        .motivo("Amortización automática de cargo: " + cargo.getConcepto())
                        .pagoId(pagoId)
                        .cargoCasaId(cargo.getId())
                        .fechaMovimiento(now)
                        .createdBy(usuarioEjecutor)
                        .build();
                saldoMovimientoRepository.save(mov);
            } else {
                // Liquidar parcialmente
                BigDecimal aplicado = saldoDisponible;
                BigDecimal nuevoPagado = cargo.getMontoPagado().add(aplicado);
                cargo.setMontoPagado(nuevoPagado);
                cargo.setMontoPendiente(cargo.getMontoTotal().subtract(nuevoPagado));
                cargo.setEstatus(EstatusCargo.PAGADO_PARCIAL);
                cargo.setUpdatedBy(usuarioEjecutor);
                cargoCasaRepository.save(cargo);
                MultaServiceImpl.sincronizarMultaPagadaSiAplica(multaRepository, cargo, usuarioEjecutor);

                UUID pagoId = registrarPagoConSaldoAFavor(casa, cargo, aplicado, now, usuarioEjecutor);

                SaldoCasaMovimientoEntity mov = SaldoCasaMovimientoEntity.builder()
                        .tenantId(casa.getTenantId())
                        .casa(casa)
                        .tipoMovimiento(TipoMovimientoSaldo.CARGO)
                        .monto(aplicado)
                        .saldoAnterior(aplicado)
                        .saldoNuevo(BigDecimal.ZERO)
                        .motivo("Amortización parcial de cargo: " + cargo.getConcepto())
                        .pagoId(pagoId)
                        .cargoCasaId(cargo.getId())
                        .fechaMovimiento(now)
                        .createdBy(usuarioEjecutor)
                        .build();
                saldoMovimientoRepository.save(mov);
                saldoDisponible = BigDecimal.ZERO;
            }
        }

        casa.setSaldoAFavor(saldoDisponible);
    }

    private UUID registrarPagoConSaldoAFavor(CasaEntity casa, CargoCasaEntity cargo, BigDecimal montoAplicado,
                                             OffsetDateTime fechaOperacion, UUID usuarioEjecutor) {
        if (pagoRepository == null || pagoDetalleCargoRepository == null || casa == null || cargo == null) {
            return null;
        }
        String tenantId = casa.getTenantId();
        UUID usuarioPagaId = resolverUsuarioPagadorCasa(tenantId, casa, usuarioEjecutor);
        OffsetDateTime fechaEfectiva = fechaOperacion != null ? fechaOperacion : OffsetDateTime.now();
        String folio = "PAG-" + fechaEfectiva.format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        PagoEntity pago = PagoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .usuarioPagaId(usuarioPagaId)
                .folioTransaccion(folio)
                .metodoPago(MetodoPago.SALDO_A_FAVOR)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .referenciaBancaria("Amortización automática con Saldo a Favor")
                .fechaOperacion(fechaEfectiva)
                .montoSubtotal(montoAplicado)
                .montoComision(BigDecimal.ZERO)
                .montoTotal(montoAplicado)
                .estatusPago(EstatusPago.APROBADO)
                .fechaConciliacion(fechaEfectiva)
                .conciliadoPorUsuarioId(usuarioEjecutor != null ? usuarioEjecutor : usuarioPagaId)
                .createdBy(usuarioEjecutor != null ? usuarioEjecutor : usuarioPagaId)
                .updatedBy(usuarioEjecutor != null ? usuarioEjecutor : usuarioPagaId)
                .build();

        PagoEntity savedPago = pagoRepository.save(pago);
        PagoEntity pagoEfectivo = savedPago != null ? savedPago : pago;

        PagoDetalleCargoEntity detalle = PagoDetalleCargoEntity.builder()
                .tenantId(tenantId)
                .pago(pagoEfectivo)
                .cargoCasa(cargo)
                .montoAplicado(montoAplicado)
                .build();
        pagoDetalleCargoRepository.save(detalle);

        return pagoEfectivo.getId();
    }

    private UUID resolverUsuarioPagadorCasa(String tenantId, CasaEntity casa, UUID usuarioFallback) {
        if (usuarioCasaRepository != null && casa != null && casa.getId() != null) {
            List<UsuarioCasaEntity> residentes = usuarioCasaRepository.findResidentesActivosPorCasa(
                    tenantId, casa.getId(), ESTATUS_APROBADOS);
            if (residentes != null && !residentes.isEmpty()) {
                return residentes.stream()
                        .filter(uc -> uc.getUsuarioId() != null && Boolean.TRUE.equals(uc.getEsPropietarioPrincipal()))
                        .map(UsuarioCasaEntity::getUsuarioId)
                        .findFirst()
                        .or(() -> residentes.stream()
                                .filter(uc -> uc.getUsuarioId() != null && uc.getTipoRelacion() == TipoRelacionUsuario.PROPIETARIO)
                                .map(UsuarioCasaEntity::getUsuarioId)
                                .findFirst())
                        .or(() -> residentes.stream()
                                .map(UsuarioCasaEntity::getUsuarioId)
                                .filter(Objects::nonNull)
                                .findFirst())
                        .orElse(usuarioFallback != null ? usuarioFallback
                                : (casa.getCreatedBy() != null ? casa.getCreatedBy() : SYSTEM_FALLBACK_USER_ID));
            }
        }
        if (usuarioFallback != null) {
            return usuarioFallback;
        }
        if (casa != null && casa.getCreatedBy() != null) {
            return casa.getCreatedBy();
        }
        return SYSTEM_FALLBACK_USER_ID;
    }

    private void actualizarTotalAdeudoCasa(CasaEntity casa) {
        BigDecimal totalAdeudo = cargoCasaRepository.sumMontoPendientePorCasa(
                casa.getTenantId(),
                casa.getId(),
                ESTATUS_PENDIENTES);
        casa.setTotalAdeudo(totalAdeudo != null ? totalAdeudo : BigDecimal.ZERO);
        casaRepository.save(casa);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generarPdfEstadoCuentaCasa(UUID casaId, String tenantId, Integer anio, Integer mes) {
        log.debug("Paso 1/4 - Preparando datos para PDF de estado de cuenta. casaId={}, tenant={}, anio={}, mes={}",
                casaId, tenantId, anio, mes);

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, casaId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        log.debug("Paso 2/4 - Obteniendo cargos y movimientos correspondientes al período solicitado.");
        List<CargoCasaEntity> cargos;
        List<SaldoCasaMovimientoEntity> movimientos;
        String periodoTexto;

        ZoneId zone = resolverZonaHoraria();
        OffsetDateTime now = OffsetDateTime.now(zone);

        if (anio != null && mes != null && mes >= 1 && mes <= 12) {
            cargos = cargoCasaRepository.findCargosPorCasaYPeriodo(tenantId, casaId, anio, mes);
            YearMonth yearMonth = YearMonth.of(anio, mes);
            OffsetDateTime fechaInicio = yearMonth.atDay(1).atStartOfDay(zone).toOffsetDateTime();
            OffsetDateTime fechaFin = yearMonth.atEndOfMonth().atTime(LocalTime.MAX).atZone(zone).toOffsetDateTime();
            movimientos = saldoMovimientoRepository.findMovimientosPorCasaYRangoFechas(tenantId, casaId, fechaInicio,
                    fechaFin);
            periodoTexto = NOMBRES_MESES[mes] + " " + anio;
        } else if (anio != null) {
            cargos = cargoCasaRepository.findCargosPorCasaYPeriodo(tenantId, casaId, anio, null);
            OffsetDateTime fechaInicio = LocalDate.of(anio, 1, 1).atStartOfDay(zone).toOffsetDateTime();
            OffsetDateTime fechaFin = LocalDate.of(anio, 12, 31).atTime(LocalTime.MAX).atZone(zone).toOffsetDateTime();
            movimientos = saldoMovimientoRepository.findMovimientosPorCasaYRangoFechas(tenantId, casaId, fechaInicio,
                    fechaFin);
            periodoTexto = "Año Fiscal " + anio;
        } else {
            cargos = cargoCasaRepository.findCargosPendientesPorCasaOrdenados(tenantId, casaId, ESTATUS_PENDIENTES);
            Pageable ultimosVeinte = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, FIELD_FECHA_MOVIMIENTO));
            movimientos = saldoMovimientoRepository
                    .findByTenantIdAndCasaIdAndTipoMovimiento(tenantId, casaId, null, ultimosVeinte).getContent();
            periodoTexto = "Al corte del " + now.format(PDF_DATE_FORMATTER);
        }

        BigDecimal totalCargosPeriodo = cargos.stream()
                .map(CargoCasaEntity::getMontoTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalAbonosPeriodo = movimientos.stream()
                .filter(m -> m.getTipoMovimiento() == TipoMovimientoSaldo.ABONO)
                .map(SaldoCasaMovimientoEntity::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal adeudoPendienteReal = cargoCasaRepository.sumMontoPendientePorCasa(
                tenantId, casaId, ESTATUS_PENDIENTES);
        BigDecimal totalAdeudoConsolidado = adeudoPendienteReal != null
                ? adeudoPendienteReal
                : (casa.getTotalAdeudo() != null ? casa.getTotalAdeudo() : BigDecimal.ZERO);

        log.debug("Paso 3/4 - Construyendo contexto de variables para renderizado Thymeleaf.");
        TenantBrandingDTO branding = tenantBrandingService != null
                ? tenantBrandingService.obtenerBranding(tenantId)
                : TenantBrandingDTO.DEFAULT;

        Map<String, Object> variables = new HashMap<>();
        variables.put("tenantId", tenantId);
        variables.put("condominioNombre", branding.condominioNombre());
        variables.put("logoBase64", branding.logoBase64());
        variables.put("casa", casa);
        variables.put("periodoTexto", periodoTexto);
        variables.put("fechaEmision", now.format(PDF_DATE_FORMATTER));
        variables.put("horaEmision", now.format(PDF_TIME_FORMATTER));
        variables.put("saldoAFavor", casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO);
        variables.put("totalAdeudo", totalAdeudoConsolidado);
        variables.put("totalCargosPeriodo", totalCargosPeriodo);
        variables.put("totalAbonosPeriodo", totalAbonosPeriodo);
        variables.put("cargos", cargos);
        variables.put("movimientos", movimientos);

        log.debug("Paso 4/4 - Invocando servicio transversal de generación de PDF.");
        return pdfGeneratorService.generatePdfFromTemplate("pdf/estado_cuenta_casa", variables);
    }

    private ZoneId resolverZonaHoraria() {
        ZoneId systemZone = ZoneId.systemDefault();
        if ("UTC".equalsIgnoreCase(systemZone.getId())
                || "Etc/UTC".equalsIgnoreCase(systemZone.getId())
                || "Z".equalsIgnoreCase(systemZone.getId())) {
            return ZONA_HORARIA_CONDOMINIO;
        }
        return systemZone;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generarPdfMiEstadoCuenta(UUID casaId, String tenantId, UUID usuarioId, Integer anio, Integer mes) {
        UUID targetCasaId = resolverCasaIdResidente(casaId, tenantId, usuarioId);
        log.debug("Paso 2/2 - Invocando generación de PDF de estado de cuenta para casa {}", targetCasaId);
        return generarPdfEstadoCuentaCasa(targetCasaId, tenantId, anio, mes);
    }

    private UUID resolverCasaIdResidente(UUID casaId, String tenantId, UUID usuarioId) {
        if (casaId != null) {
            log.debug(
                    "Paso 1/2 - Validando autorización de acceso para casa específica. casaId={}, usuarioId={}, tenantId={}",
                    casaId, usuarioId, tenantId);
            boolean pertenece = usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                    tenantId, usuarioId, casaId, ESTATUS_APROBADOS);
            if (!pertenece) {
                log.warn(
                        "Paso 1/2 - Acceso denegado: el usuario {} no tiene vinculación aprobada con la casa {} en tenant {}",
                        usuarioId, casaId, tenantId);
                throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
            }
            return casaId;
        }

        log.debug(
                "Paso 1/2 - Buscando casa favorita o predeterminada aprobada para el residente. usuarioId={}, tenantId={}",
                usuarioId, tenantId);
        Page<UsuarioCasaEntity> aprobadas = usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(
                tenantId, usuarioId, ESTATUS_APROBADOS, PageRequest.of(0, 1));

        if (aprobadas.isEmpty() || aprobadas.getContent().getFirst().getCasa() == null) {
            log.warn("Paso 1/2 - El usuario {} no cuenta con ninguna casa activa o aprobada en el tenant {}",
                    usuarioId, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND);
        }

        UUID resolvedId = aprobadas.getContent().getFirst().getCasa().getId();
        log.debug("Paso 1/2 - Casa por defecto resuelta exitosamente: {}", resolvedId);
        return resolvedId;
    }
}
