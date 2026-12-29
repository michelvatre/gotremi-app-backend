package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity;
import com.gotremi.modules.condominio.entity.PagoEntity;
import com.gotremi.modules.condominio.entity.SaldoCasaMovimientoEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoMovimientoSaldo;
import com.gotremi.modules.condominio.enums.TipoOperacionPago;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.repository.PagoDetalleCargoRepository;
import com.gotremi.modules.condominio.repository.PagoRepository;
import com.gotremi.modules.condominio.repository.SaldoCasaMovimientoRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.EmisionAutomaticaCargosService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmisionAutomaticaCargosServiceImpl implements EmisionAutomaticaCargosService {

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");
    private static final UUID SYSTEM_FALLBACK_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final CatalogoConceptoRepository catalogoRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaRepository cargoCasaRepository;
    private final SaldoCasaMovimientoRepository saldoMovimientoRepository;
    private final UsuarioCasaRepository usuarioCasaRepository;
    private final NotificationService notificationService;
    private final PagoRepository pagoRepository;
    private final PagoDetalleCargoRepository pagoDetalleCargoRepository;

    private static final List<EstatusCargo> ESTATUS_PENDIENTES = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO);

    private static final List<EstatusAprobacion> ESTATUS_APROBADOS = List.of(
            EstatusAprobacion.APROBADO_ADMIN,
            EstatusAprobacion.APROBADO_DUENO);

    @Override
    @Transactional
    public int reconciliarYEmitirCargosRecurrentes(LocalDate fechaReferencia, String tenantIdFiltro) {
        LocalDate hoyServidor = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        LocalDate hoy = fechaReferencia != null ? fechaReferencia : hoyServidor;

        if (hoy.isAfter(hoyServidor)) {
            log.warn("ALERTA DE SEGURIDAD: Intento bloqueado de emitir cargos recurrentes con fecha futura. fechaSolicitada={}, hoyServidor={}, tenant={}",
                    hoy, hoyServidor, tenantIdFiltro != null ? tenantIdFiltro : "TODOS");
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_PERIODO_RECURRENTE_NO_PERMITIDO);
        }

        int anioActual = hoy.getYear();
        int mesActual = hoy.getMonthValue();

        log.info("Paso 1/4 - Iniciando reconciliación de cargos recurrentes. Fecha={}, TenantFiltro={}",
                hoy, tenantIdFiltro != null ? tenantIdFiltro : "TODOS");

        List<CatalogoConceptoEntity> conceptosRecurrentes = tenantIdFiltro != null
                ? catalogoRepository.findByTenantIdAndActivoTrueAndEsRecurrenteTrue(tenantIdFiltro)
                : catalogoRepository.findByActivoTrueAndEsRecurrenteTrue();

        if (conceptosRecurrentes.isEmpty()) {
            regularizarPagosDeAmortizacionesHistoricas(tenantIdFiltro);
            log.info("Paso 2/4 - No se encontraron conceptos recurrentes activos para procesar.");
            return 0;
        }

        log.debug("Paso 2/4 - Evaluando {} conceptos recurrentes activos.", conceptosRecurrentes.size());
        int totalCargosEmitidosGlobal = 0;

        for (CatalogoConceptoEntity concepto : conceptosRecurrentes) {
            if (!aplicaParaEmision(concepto, hoy)) {
                log.debug("Omitiendo concepto '{}' ({}) para fecha {}", concepto.getNombre(), concepto.getFrecuencia(),
                        hoy);
                continue;
            }

            int emitidosConcepto = procesarEmisionParaConcepto(concepto, anioActual, mesActual, hoy);
            totalCargosEmitidosGlobal += emitidosConcepto;
        }

        regularizarPagosDeAmortizacionesHistoricas(tenantIdFiltro);

        log.info("Paso 4/4 - Proceso de reconciliación recurrente culminado exitosamente. Total cargos emitidos: {}",
                totalCargosEmitidosGlobal);
        return totalCargosEmitidosGlobal;
    }

    private boolean aplicaParaEmision(CatalogoConceptoEntity concepto, LocalDate hoy) {
        int diaCorte = concepto.getDiaCorteSugerido() != null ? concepto.getDiaCorteSugerido() : 1;
        int diaCorteEfectivo = Math.min(Math.max(diaCorte, 1), hoy.lengthOfMonth());
        FrecuenciaConcepto frecuencia = concepto.getFrecuencia() != null ? concepto.getFrecuencia()
                : FrecuenciaConcepto.EVENTUAL;

        // Catch-up: Si el día actual ya alcanzó o superó el día de corte efectivo del período
        boolean diaAlcanzado = hoy.getDayOfMonth() >= diaCorteEfectivo;
        int mesActual = hoy.getMonthValue();

        return switch (frecuencia) {
            case MENSUAL -> diaAlcanzado;
            case ANUAL -> diaAlcanzado && (mesActual == 1); // Anualidad por defecto en mes 1 o inicio de ciclo
            case BIMESTRAL -> diaAlcanzado && (mesActual % 2 == 1); // Meses impares
            default -> false;
        };
    }

    private int procesarEmisionParaConcepto(CatalogoConceptoEntity concepto, int anio, int mes, LocalDate hoy) {
        String tenantId = concepto.getTenantId();
        BigDecimal montoUnitario = concepto.getMontoBase();

        if (montoUnitario == null || montoUnitario.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("Concepto recurrente '{}' id={} tiene monto inválido ($0.00). Omitiendo.", concepto.getNombre(),
                    concepto.getId());
            return 0;
        }

        Page<CasaEntity> pageCasas = casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA,
                Pageable.unpaged());
        List<CasaEntity> casasActivas = pageCasas.getContent();

        if (casasActivas.isEmpty()) {
            return 0;
        }

        int diaCorte = concepto.getDiaCorteSugerido() != null ? concepto.getDiaCorteSugerido() : 1;
        int maxDiaMes = hoy.lengthOfMonth();
        int diaCorteEfectivo = Math.min(maxDiaMes, Math.max(diaCorte, 1));
        LocalDate fechaEmision = LocalDate.of(anio, mes, diaCorteEfectivo);
        int diasVencimiento = concepto.getDiasParaVencimiento() != null ? concepto.getDiasParaVencimiento() : 10;
        LocalDate fechaVencimiento = fechaEmision.plusDays(diasVencimiento);

        String descripcionCargo = String.format("%s - %02d/%d", concepto.getNombre(), mes, anio);
        List<CargoCasaEntity> nuevosCargos = new ArrayList<>();
        OffsetDateTime now = OffsetDateTime.now();

        for (CasaEntity casa : casasActivas) {
            if (Boolean.TRUE.equals(casa.getEsAreaComun())) {
                continue; // Unidades de área común no generan cuotas recurrentes
            }
            boolean yaExiste = cargoCasaRepository
                    .existsByTenantIdAndCasaIdAndTipoCargoAndPeriodoAnioAndPeriodoMesAndEstatusNot(
                            tenantId,
                            casa.getId(),
                            concepto.getTipoCargo(),
                            anio,
                            mes,
                            EstatusCargo.CANCELADO);

            if (yaExiste) {
                continue; // Idempotencia: no duplicar
            }

            CargoCasaEntity cargo = CargoCasaEntity.builder()
                    .tenantId(tenantId)
                    .casa(casa)
                    .catalogoConcepto(concepto)
                    .tipoCargo(concepto.getTipoCargo())
                    .idReferencia(concepto.getId())
                    .concepto(descripcionCargo)
                    .periodoAnio(anio)
                    .periodoMes(mes)
                    .montoOriginal(montoUnitario)
                    .montoDescuento(BigDecimal.ZERO)
                    .montoRecargo(BigDecimal.ZERO)
                    .montoTotal(montoUnitario)
                    .fechaEmision(fechaEmision)
                    .fechaVencimiento(fechaVencimiento)
                    .build();

            BigDecimal saldoDisponible = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;

            if (saldoDisponible.compareTo(BigDecimal.ZERO) > 0) {
                if (saldoDisponible.compareTo(montoUnitario) >= 0) {
                    casa.setSaldoAFavor(saldoDisponible.subtract(montoUnitario));
                    cargo.setMontoPagado(montoUnitario);
                    cargo.setMontoPendiente(BigDecimal.ZERO);
                    cargo.setEstatus(EstatusCargo.PAGADO);
                    cargo.setFechaPagoCompleto(now);

                    CargoCasaEntity saved = cargoCasaRepository.save(cargo);
                    CargoCasaEntity cargoEfectivo = saved != null ? saved : cargo;
                    UUID pagoId = registrarPagoConSaldoAFavor(casa, cargoEfectivo, montoUnitario, now,
                            concepto.getCreatedBy());

                    SaldoCasaMovimientoEntity mov = SaldoCasaMovimientoEntity.builder()
                            .tenantId(tenantId)
                            .casa(casa)
                            .tipoMovimiento(TipoMovimientoSaldo.CARGO)
                            .monto(montoUnitario)
                            .saldoAnterior(saldoDisponible)
                            .saldoNuevo(casa.getSaldoAFavor())
                            .motivo("Amortización automática de cargo recurrente: " + descripcionCargo)
                            .pagoId(pagoId)
                            .cargoCasaId(cargoEfectivo.getId())
                            .fechaMovimiento(now)
                            .build();
                    saldoMovimientoRepository.save(mov);
                } else {
                    BigDecimal aplicado = saldoDisponible;
                    casa.setSaldoAFavor(BigDecimal.ZERO);
                    cargo.setMontoPagado(aplicado);
                    cargo.setMontoPendiente(montoUnitario.subtract(aplicado));
                    cargo.setEstatus(EstatusCargo.PAGADO_PARCIAL);

                    CargoCasaEntity saved = cargoCasaRepository.save(cargo);
                    CargoCasaEntity cargoEfectivo = saved != null ? saved : cargo;
                    UUID pagoId = registrarPagoConSaldoAFavor(casa, cargoEfectivo, aplicado, now,
                            concepto.getCreatedBy());

                    SaldoCasaMovimientoEntity mov = SaldoCasaMovimientoEntity.builder()
                            .tenantId(tenantId)
                            .casa(casa)
                            .tipoMovimiento(TipoMovimientoSaldo.CARGO)
                            .monto(aplicado)
                            .saldoAnterior(saldoDisponible)
                            .saldoNuevo(BigDecimal.ZERO)
                            .motivo("Amortización parcial de cargo recurrente: " + descripcionCargo)
                            .pagoId(pagoId)
                            .cargoCasaId(cargoEfectivo.getId())
                            .fechaMovimiento(now)
                            .build();
                    saldoMovimientoRepository.save(mov);
                }
            } else {
                cargo.setMontoPagado(BigDecimal.ZERO);
                cargo.setMontoPendiente(montoUnitario);
                cargo.setEstatus(EstatusCargo.PENDIENTE);
                cargoCasaRepository.save(cargo);
            }

            nuevosCargos.add(cargo);
            actualizarTotalAdeudoCasa(casa);
            notificarEmisionCargoRecurrente(cargo, casa, tenantId);
        }

        log.info("Paso 3/4 - Emitidos {} cargos para concepto '{}' en tenant '{}'",
                nuevosCargos.size(), concepto.getNombre(), tenantId);
        return nuevosCargos.size();
    }

    private void actualizarTotalAdeudoCasa(CasaEntity casa) {
        BigDecimal totalAdeudo = cargoCasaRepository.sumMontoPendientePorCasa(
                casa.getTenantId(),
                casa.getId(),
                ESTATUS_PENDIENTES);
        casa.setTotalAdeudo(totalAdeudo != null ? totalAdeudo : BigDecimal.ZERO);
        casaRepository.save(casa);
    }

    private void regularizarPagosDeAmortizacionesHistoricas(String tenantIdFiltro) {
        if (saldoMovimientoRepository == null || pagoRepository == null || pagoDetalleCargoRepository == null) {
            return;
        }
        corregirBonificacionesExcedentesPorCancelacionCargos();

        List<SaldoCasaMovimientoEntity> movimientosSinPago = (tenantIdFiltro != null && !tenantIdFiltro.isBlank())
                ? saldoMovimientoRepository.findMovimientosAmortizacionSinPagoPorTenant(tenantIdFiltro)
                : saldoMovimientoRepository.findAllMovimientosAmortizacionSinPago();

        if (movimientosSinPago == null || movimientosSinPago.isEmpty()) {
            return;
        }

        int regularizados = 0;
        for (SaldoCasaMovimientoEntity mov : movimientosSinPago) {
            if (mov.getCargoCasaId() == null || mov.getCasa() == null) {
                continue;
            }
            Optional<CargoCasaEntity> cargoOpt = cargoCasaRepository.findByTenantIdAndId(mov.getTenantId(),
                    mov.getCargoCasaId());
            if (cargoOpt.isEmpty()) {
                continue;
            }
            CargoCasaEntity cargo = cargoOpt.get();
            OffsetDateTime fechaOp = mov.getFechaMovimiento() != null ? mov.getFechaMovimiento() : OffsetDateTime.now();
            UUID pagoId = registrarPagoConSaldoAFavor(mov.getCasa(), cargo, mov.getMonto(), fechaOp,
                    mov.getCreatedBy());
            if (pagoId != null) {
                mov.setPagoId(pagoId);
                saldoMovimientoRepository.save(mov);
                if (cargo.getEstatus() == EstatusCargo.PAGADO && cargo.getFechaPagoCompleto() == null) {
                    cargo.setFechaPagoCompleto(fechaOp);
                    cargoCasaRepository.save(cargo);
                }
                regularizados++;
            }
        }
        if (regularizados > 0) {
            log.info(
                    "Regularización contable de pagos con Saldo a Favor: {} movimiento(s) de amortización vinculados al historial de pagos.",
                    regularizados);
        }
    }

    private void corregirBonificacionesExcedentesPorCancelacionCargos() {
        List<SaldoCasaMovimientoEntity> bonificaciones = saldoMovimientoRepository
                .findAllBonificacionesPorCancelacionCargoActivas();
        if (bonificaciones == null || bonificaciones.isEmpty()) {
            return;
        }

        Map<UUID, List<SaldoCasaMovimientoEntity>> porCargo = new HashMap<>();
        for (SaldoCasaMovimientoEntity mov : bonificaciones) {
            if (mov.getCargoCasaId() != null) {
                porCargo.computeIfAbsent(mov.getCargoCasaId(), k -> new ArrayList<>()).add(mov);
            }
        }

        OffsetDateTime now = OffsetDateTime.now();
        for (Map.Entry<UUID, List<SaldoCasaMovimientoEntity>> entry : porCargo.entrySet()) {
            List<SaldoCasaMovimientoEntity> lista = entry.getValue();
            if (lista.size() <= 1) {
                continue;
            }
            SaldoCasaMovimientoEntity ref = lista.get(0);
            Optional<CargoCasaEntity> cargoOpt = cargoCasaRepository.findByTenantIdAndId(ref.getTenantId(),
                    entry.getKey());
            if (cargoOpt.isEmpty()) {
                continue;
            }
            CargoCasaEntity cargo = cargoOpt.get();
            BigDecimal maxPagado = cargo.getMontoPagado() != null ? cargo.getMontoPagado() : BigDecimal.ZERO;
            BigDecimal acumulado = BigDecimal.ZERO;

            for (SaldoCasaMovimientoEntity mov : lista) {
                BigDecimal monto = mov.getMonto() != null ? mov.getMonto() : BigDecimal.ZERO;
                if (acumulado.add(monto).compareTo(maxPagado) > 0) {
                    CasaEntity casa = mov.getCasa();
                    BigDecimal saldoAnterior = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;
                    BigDecimal descuento = monto.min(saldoAnterior);
                    BigDecimal saldoNuevo = saldoAnterior.subtract(descuento);
                    casa.setSaldoAFavor(saldoNuevo);
                    casaRepository.save(casa);

                    mov.setEsReversado(true);
                    saldoMovimientoRepository.save(mov);

                    SaldoCasaMovimientoEntity ajuste = SaldoCasaMovimientoEntity.builder()
                            .tenantId(mov.getTenantId())
                            .casa(casa)
                            .tipoMovimiento(TipoMovimientoSaldo.AJUSTE)
                            .monto(descuento)
                            .saldoAnterior(saldoAnterior)
                            .saldoNuevo(saldoNuevo)
                            .motivo("Ajuste automático por duplicidad de desglose histórico en cargo cancelado: "
                                    + cargo.getConcepto())
                            .cargoCasaId(cargo.getId())
                            .movimientoOrigenId(mov.getId())
                            .fechaMovimiento(now)
                            .build();
                    saldoMovimientoRepository.save(ajuste);
                    log.info("Auto-corregida bonificación excedente de ${} en {} para cargoId={}. Nuevo saldoAFavor={}",
                            descuento, casa.getNumeroIdentificador(), cargo.getId(), saldoNuevo);
                } else {
                    acumulado = acumulado.add(monto);
                }
            }
        }
    }

    private UUID registrarPagoConSaldoAFavor(CasaEntity casa, CargoCasaEntity cargo, BigDecimal montoAplicado,
            OffsetDateTime fechaOperacion, UUID usuarioFallback) {
        if (pagoRepository == null || pagoDetalleCargoRepository == null || casa == null || cargo == null) {
            return null;
        }
        String tenantId = casa.getTenantId();
        UUID usuarioPagaId = resolverUsuarioPagadorCasa(tenantId, casa, usuarioFallback);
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
                .conciliadoPorUsuarioId(usuarioFallback != null ? usuarioFallback : usuarioPagaId)
                .createdBy(usuarioFallback != null ? usuarioFallback : usuarioPagaId)
                .updatedBy(usuarioFallback != null ? usuarioFallback : usuarioPagaId)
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
                                .filter(uc -> uc.getUsuarioId() != null
                                        && uc.getTipoRelacion() == TipoRelacionUsuario.PROPIETARIO)
                                .map(UsuarioCasaEntity::getUsuarioId)
                                .findFirst())
                        .or(() -> residentes.stream()
                                .map(UsuarioCasaEntity::getUsuarioId)
                                .filter(java.util.Objects::nonNull)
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

    private void notificarEmisionCargoRecurrente(CargoCasaEntity cargo, CasaEntity casa, String tenantId) {
        try {
            if (casa == null || casa.getId() == null || usuarioCasaRepository == null || notificationService == null) {
                return;
            }
            List<UsuarioCasaEntity> residentes = usuarioCasaRepository.findResidentesActivosPorCasa(
                    tenantId, casa.getId(), ESTATUS_APROBADOS);
            if (residentes == null || residentes.isEmpty()) {
                return;
            }

            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.CARGO_EMITIDO.name());
            metadatos.put("accionSubEvento", "CARGO_RECURRENTE_EMITIDO");
            metadatos.put("cargoId", cargo.getId() != null ? cargo.getId().toString() : "");
            metadatos.put("casaId", casa.getId().toString());
            metadatos.put("casaNumero", casa.getNumeroIdentificador());
            metadatos.put("concepto", cargo.getConcepto());
            metadatos.put("montoOriginal", cargo.getMontoOriginal());
            metadatos.put("montoRecargo", cargo.getMontoRecargo() != null ? cargo.getMontoRecargo() : BigDecimal.ZERO);
            metadatos.put("montoDescuento",
                    cargo.getMontoDescuento() != null ? cargo.getMontoDescuento() : BigDecimal.ZERO);
            metadatos.put("montoTotal", cargo.getMontoTotal());
            metadatos.put("montoPagado", cargo.getMontoPagado() != null ? cargo.getMontoPagado() : BigDecimal.ZERO);
            metadatos.put("montoPendiente", cargo.getMontoPendiente());
            metadatos.put("estatus", cargo.getEstatus() != null ? cargo.getEstatus().name() : "");
            metadatos.put("totalAdeudo", casa.getTotalAdeudo() != null ? casa.getTotalAdeudo() : BigDecimal.ZERO);
            metadatos.put("saldoAFavor", casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO);
            metadatos.put("tipoCargo", cargo.getTipoCargo() != null ? cargo.getTipoCargo().name() : "");
            metadatos.put("fechaVencimiento",
                    cargo.getFechaVencimiento() != null ? cargo.getFechaVencimiento().toString() : "");
            metadatos.put("tieneEvidencia", false);
            metadatos.put("evidenciaUrl", "");
            metadatos.put("accionTipo", "NAVIGATE");
            metadatos.put("accionUrl", "/cuentas/mi-cuenta?cargoId=" + cargo.getId());
            metadatos.put("accionTexto", "Ver Detalle de Cargo");

            String titulo = "Nuevo cargo emitido: " + cargo.getConcepto();
            String contenido = String.format("Se ha emitido un cargo recurrente a %s por $%s MXN. Concepto: %s.",
                    casa.getNumeroIdentificador(), cargo.getMontoTotal(), cargo.getConcepto());

            for (UsuarioCasaEntity uc : residentes) {
                if (uc.getUsuarioId() == null)
                    continue;
                NotificationRequestDTO notif = NotificationRequestDTO.builder()
                        .titulo(titulo)
                        .contenido(contenido)
                        .tipo(TipoNotificacion.INFO.name())
                        .canal("WEBSOCKET")
                        .usuarioDestinoId(uc.getUsuarioId().toString())
                        .esBroadcast(false)
                        .metadatos(metadatos)
                        .build();

                notificationService.sendNotification(notif, tenantId, "SYSTEM");
            }
        } catch (Exception e) {
            log.warn("No se pudo despachar notificación de cargo recurrente {}: {}", cargo.getId(), e.getMessage());
        }
    }
}
