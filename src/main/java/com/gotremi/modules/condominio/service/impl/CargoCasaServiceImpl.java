package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.CargoKpiResponseDTO;
import com.gotremi.modules.condominio.dto.CargoMasivoRequestDTO;
import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity;
import com.gotremi.modules.condominio.entity.PagoEntity;
import com.gotremi.modules.condominio.entity.SaldoCasaMovimientoEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoMovimientoSaldo;
import com.gotremi.modules.condominio.enums.TipoOperacionPago;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.repository.ConstanciaNoAdeudoConfigRepository;
import com.gotremi.modules.condominio.repository.ConstanciaNoAdeudoRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
import com.gotremi.modules.condominio.repository.PagoDetalleCargoRepository;
import com.gotremi.modules.condominio.repository.PagoRepository;
import com.gotremi.modules.condominio.repository.ReservaAmenidadRepository;
import com.gotremi.modules.condominio.repository.SaldoCasaMovimientoRepository;
import com.gotremi.modules.condominio.repository.SolicitudDispositivoRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.CargoCasaService;
import com.gotremi.modules.condominio.service.InventarioDispositivoService;
import com.gotremi.modules.condominio.service.MorosidadService;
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
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CargoCasaServiceImpl implements CargoCasaService {

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");
    private static final UUID SYSTEM_FALLBACK_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final CargoCasaRepository cargoCasaRepository;
    private final CasaRepository casaRepository;
    private final CatalogoConceptoRepository catalogoConceptoRepository;
    private final SaldoCasaMovimientoRepository saldoMovimientoRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final UsuarioCasaRepository usuarioCasaRepository;
    private final MorosidadService morosidadService;
    private final PagoRepository pagoRepository;
    private final PagoDetalleCargoRepository pagoDetalleCargoRepository;
    private final MultaRepository multaRepository;
    private final SolicitudDispositivoRepository solicitudDispositivoRepository;
    private final InventarioDispositivoService inventarioDispositivoService;
    private final ReservaAmenidadRepository reservaAmenidadRepository;
    private final ConstanciaNoAdeudoRepository constanciaNoAdeudoRepository;
    private final ConstanciaNoAdeudoConfigRepository constanciaNoAdeudoConfigRepository;

    private static final List<EstatusCargo> ESTATUS_PENDIENTES = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO);

    private static final Set<EstatusAprobacion> ESTATUS_APROBADOS = Set.of(
            EstatusAprobacion.APROBADO_DUENO,
            EstatusAprobacion.APROBADO_ADMIN);

    @Override
    @Transactional
    public CargoCasaResponseDTO emitirCargoIndividual(CargoCasaRequestDTO requestDTO, String tenantId,
            UUID usuarioEjecutor) {
        log.debug(
                "Paso 1/4 - Validando datos de emisión del cargo. tenantId={}, casaId={}, conceptoId={}, tipoCargo={}",
                tenantId, requestDTO.casaId(), requestDTO.conceptoId(), requestDTO.tipoCargo());

        if (tenantId == null || tenantId.isBlank()) {
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
        }

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, requestDTO.casaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        LocalDate fechaEmision = requestDTO.fechaEmision() != null ? requestDTO.fechaEmision() : LocalDate.now();

        CatalogoConceptoEntity conceptoEntity = null;
        TipoCargo tipoCargoEfectivo;
        String conceptoEfectivo;
        BigDecimal montoOriginalEfectivo;
        LocalDate fechaVencimientoEfectiva;

        if (requestDTO.conceptoId() != null) {
            // Escenario Catálogo: Obtención y control estricto de tarifa y vencimiento
            conceptoEntity = catalogoConceptoRepository.findByTenantIdAndId(tenantId, requestDTO.conceptoId())
                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));

            if (!Boolean.TRUE.equals(conceptoEntity.getActivo())) {
                log.warn("Fallo de negocio: El concepto {} ({}) se encuentra inactivo.", conceptoEntity.getId(),
                        conceptoEntity.getNombre());
                throw new CondominioException(CondominioErrorCode.ERR_CONCEPTO_INACTIVO);
            }

            tipoCargoEfectivo = conceptoEntity.getTipoCargo();

            if (requestDTO.concepto() != null && !requestDTO.concepto().isBlank()) {
                conceptoEfectivo = requestDTO.concepto().trim();
            } else {
                conceptoEfectivo = conceptoEntity.getNombre();
            }

            // Regla Antifraude / Control de captura:
            // Si el concepto NO es de monto editable, se toma estrictamente el montoBase
            // del catálogo
            if (!Boolean.TRUE.equals(conceptoEntity.getEsMontoEditable())) {
                montoOriginalEfectivo = conceptoEntity.getMontoBase();
                log.debug("Concepto con monto fijo no editable. Forzando montoBase={}", montoOriginalEfectivo);
            } else {
                // Si es editable, se respeta el monto enviado (si es > 0) o se toma el
                // montoBase como fallback
                if (requestDTO.montoOriginal() != null && requestDTO.montoOriginal().compareTo(BigDecimal.ZERO) > 0) {
                    montoOriginalEfectivo = requestDTO.montoOriginal();
                } else {
                    montoOriginalEfectivo = conceptoEntity.getMontoBase();
                }
            }

            if (requestDTO.fechaVencimiento() != null) {
                fechaVencimientoEfectiva = requestDTO.fechaVencimiento();
            } else {
                int diasVenc = conceptoEntity.getDiasParaVencimiento() != null ? conceptoEntity.getDiasParaVencimiento()
                        : 10;
                fechaVencimientoEfectiva = fechaEmision.plusDays(diasVenc);
            }

        } else {
            // Escenario Fallback: Cargo manual libre extraordinario sin concepto de
            // catálogo
            if (requestDTO.tipoCargo() == null) {
                throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS);
            }
            if (requestDTO.concepto() == null || requestDTO.concepto().isBlank()) {
                throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS);
            }
            if (requestDTO.montoOriginal() == null || requestDTO.montoOriginal().compareTo(BigDecimal.ZERO) <= 0) {
                throw new CondominioException(CondominioErrorCode.ERR_CARGO_MONTO_INVALIDO);
            }
            if (requestDTO.fechaVencimiento() == null) {
                throw new CondominioException(CondominioErrorCode.ERR_CARGO_FECHA_INVALIDA);
            }

            tipoCargoEfectivo = requestDTO.tipoCargo();
            conceptoEfectivo = requestDTO.concepto().trim();
            montoOriginalEfectivo = requestDTO.montoOriginal();
            fechaVencimientoEfectiva = requestDTO.fechaVencimiento();
        }

        if (tipoCargoEfectivo == TipoCargo.MULTA && requestDTO.idReferencia() == null) {
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_MULTA_REQUIERE_MODULO_MULTAS);
        }

        if (montoOriginalEfectivo == null || montoOriginalEfectivo.compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_MONTO_INVALIDO);
        }

        if (fechaVencimientoEfectiva.isBefore(fechaEmision)) {
            log.warn("Fallo de negocio: La fecha de vencimiento {} es anterior a la fecha de emisión {}",
                    fechaVencimientoEfectiva, fechaEmision);
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_FECHA_INVALIDA);
        }

        BigDecimal montoDescuento = requestDTO.montoDescuento() != null ? requestDTO.montoDescuento() : BigDecimal.ZERO;
        BigDecimal montoTotal = montoOriginalEfectivo.subtract(montoDescuento);
        if (montoTotal.compareTo(BigDecimal.ZERO) < 0) {
            montoTotal = BigDecimal.ZERO;
        }

        Integer periodoAnio = requestDTO.periodoAnio() != null ? requestDTO.periodoAnio() : fechaEmision.getYear();
        Integer periodoMes = requestDTO.periodoMes() != null ? requestDTO.periodoMes() : fechaEmision.getMonthValue();

        log.debug("Paso 2/4 - Construyendo cargo y evaluando amortización con saldo a favor.");
        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .catalogoConcepto(conceptoEntity)
                .tipoCargo(tipoCargoEfectivo)
                .idReferencia(requestDTO.idReferencia() != null ? requestDTO.idReferencia()
                        : (conceptoEntity != null ? conceptoEntity.getId() : null))
                .concepto(conceptoEfectivo)
                .periodoAnio(periodoAnio)
                .periodoMes(periodoMes)
                .montoOriginal(montoOriginalEfectivo)
                .montoDescuento(montoDescuento)
                .montoRecargo(BigDecimal.ZERO)
                .montoTotal(montoTotal)
                .fechaEmision(fechaEmision)
                .fechaVencimiento(fechaVencimientoEfectiva)
                .evidenciaUrl(requestDTO.evidenciaUrl() != null && !requestDTO.evidenciaUrl().isBlank()
                        ? requestDTO.evidenciaUrl().trim()
                        : null)
                .createdBy(usuarioEjecutor)
                .updatedBy(usuarioEjecutor)
                .build();

        BigDecimal saldoDisponible = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;
        OffsetDateTime now = OffsetDateTime.now();

        if (saldoDisponible.compareTo(BigDecimal.ZERO) > 0) {
            if (saldoDisponible.compareTo(montoTotal) >= 0) {
                // Pago total con saldo a favor
                casa.setSaldoAFavor(saldoDisponible.subtract(montoTotal));
                cargo.setMontoPagado(montoTotal);
                cargo.setMontoPendiente(BigDecimal.ZERO);
                cargo.setEstatus(EstatusCargo.PAGADO);
                cargo.setFechaPagoCompleto(now);

                CargoCasaEntity savedCargo = cargoCasaRepository.save(cargo);
                CargoCasaEntity cargoEfectivo = savedCargo != null ? savedCargo : cargo;
                MultaServiceImpl.sincronizarMultaPagadaSiAplica(multaRepository, cargoEfectivo, usuarioEjecutor);
                AccesoDispositivoServiceImpl.sincronizarSolicitudPagadaSiAplica(solicitudDispositivoRepository, notificationService, cargoEfectivo, usuarioEjecutor);
                AmenidadServiceImpl.sincronizarReservaPagadaSiAplica(reservaAmenidadRepository, notificationService, cargoEfectivo, usuarioEjecutor);
                ConstanciaNoAdeudoServiceImpl.sincronizarConstanciaPagadaSiAplica(
                        constanciaNoAdeudoRepository, constanciaNoAdeudoConfigRepository, notificationService, cargoEfectivo, usuarioEjecutor);
                UUID pagoId = registrarPagoConSaldoAFavor(casa, cargoEfectivo, montoTotal, now, usuarioEjecutor);

                SaldoCasaMovimientoEntity mov = SaldoCasaMovimientoEntity.builder()
                        .tenantId(tenantId)
                        .casa(casa)
                        .tipoMovimiento(TipoMovimientoSaldo.CARGO)
                        .monto(montoTotal)
                        .saldoAnterior(saldoDisponible)
                        .saldoNuevo(casa.getSaldoAFavor())
                        .motivo("Amortización automática de cargo: " + cargo.getConcepto())
                        .pagoId(pagoId)
                        .cargoCasaId(cargoEfectivo.getId())
                        .fechaMovimiento(now)
                        .createdBy(usuarioEjecutor)
                        .build();
                saldoMovimientoRepository.save(mov);
            } else {
                // Pago parcial con saldo a favor
                BigDecimal aplicado = saldoDisponible;
                casa.setSaldoAFavor(BigDecimal.ZERO);
                cargo.setMontoPagado(aplicado);
                cargo.setMontoPendiente(montoTotal.subtract(aplicado));
                cargo.setEstatus(EstatusCargo.PAGADO_PARCIAL);

                CargoCasaEntity savedCargo = cargoCasaRepository.save(cargo);
                CargoCasaEntity cargoEfectivo = savedCargo != null ? savedCargo : cargo;
                UUID pagoId = registrarPagoConSaldoAFavor(casa, cargoEfectivo, aplicado, now, usuarioEjecutor);

                SaldoCasaMovimientoEntity mov = SaldoCasaMovimientoEntity.builder()
                        .tenantId(tenantId)
                        .casa(casa)
                        .tipoMovimiento(TipoMovimientoSaldo.CARGO)
                        .monto(aplicado)
                        .saldoAnterior(saldoDisponible)
                        .saldoNuevo(BigDecimal.ZERO)
                        .motivo("Amortización parcial automática de cargo: " + cargo.getConcepto())
                        .pagoId(pagoId)
                        .cargoCasaId(cargoEfectivo.getId())
                        .fechaMovimiento(now)
                        .createdBy(usuarioEjecutor)
                        .build();
                saldoMovimientoRepository.save(mov);
            }
        } else {
            cargo.setMontoPagado(BigDecimal.ZERO);
            cargo.setMontoPendiente(montoTotal);
            cargo.setEstatus(EstatusCargo.PENDIENTE);
            cargoCasaRepository.save(cargo);
        }

        log.debug("Paso 3/4 - Recalculando balance total de la casa.");
        actualizarTotalAdeudoCasa(casa);

        BigDecimal recargoPrevioEmision = cargo.getMontoRecargo() != null ? cargo.getMontoRecargo() : BigDecimal.ZERO;
        LocalDate hoy = LocalDate.now(resolverZonaHoraria());
        if (ESTATUS_PENDIENTES.contains(cargo.getEstatus())
                && cargo.getFechaVencimiento() != null
                && cargo.getFechaVencimiento().isBefore(hoy)) {
            cargoCasaRepository.flush();
            morosidadService.aplicarRecargosMorosidad(tenantId, usuarioEjecutor);
        }

        BigDecimal recargoPosteriorEmision = cargo.getMontoRecargo() != null ? cargo.getMontoRecargo()
                : BigDecimal.ZERO;
        if (recargoPosteriorEmision.compareTo(recargoPrevioEmision) == 0) {
            notificarEmisionCargo(cargo, casa, tenantId);
        }

        log.info("Paso 4/4 - Cargo emitido exitosamente. id={}, estatus={}, montoPendiente={}",
                cargo.getId(), cargo.getEstatus(), cargo.getMontoPendiente());
        return enriquecerCargoConDatosPago(cargo);
    }

    @Override
    @Transactional
    public CargoCasaResponseDTO actualizarCargo(UUID id, CargoCasaRequestDTO requestDTO, String tenantId,
            UUID usuarioEjecutor) {
        log.debug("Paso 1/4 - Localizando cargo para actualización. id={}, tenantId={}", id, tenantId);

        CargoCasaEntity cargo = cargoCasaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CARGO_NOT_FOUND));

        if (cargo.getEstatus() == EstatusCargo.CANCELADO) {
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_YA_LIQUIDADO);
        }

        log.debug("Paso 2/4 - Modificando datos del cargo y recalculando montos.");
        LocalDate fechaEmisionPrevia = cargo.getFechaEmision();
        LocalDate fechaVencimientoPrevia = cargo.getFechaVencimiento();

        if (requestDTO.concepto() != null && !requestDTO.concepto().isBlank()) {
            cargo.setConcepto(requestDTO.concepto().trim());
        }
        if (requestDTO.periodoAnio() != null) {
            cargo.setPeriodoAnio(requestDTO.periodoAnio());
        }
        if (requestDTO.periodoMes() != null) {
            cargo.setPeriodoMes(requestDTO.periodoMes());
        }
        if (requestDTO.fechaEmision() != null) {
            cargo.setFechaEmision(requestDTO.fechaEmision());
        }

        boolean fechaEmisionCambio = requestDTO.fechaEmision() != null
                && !Objects.equals(requestDTO.fechaEmision(), fechaEmisionPrevia);
        boolean fechaVencimientoCambioExplicito = requestDTO.fechaVencimiento() != null
                && !Objects.equals(requestDTO.fechaVencimiento(), fechaVencimientoPrevia);

        if (fechaVencimientoCambioExplicito) {
            cargo.setFechaVencimiento(requestDTO.fechaVencimiento());
        } else if (fechaEmisionCambio && cargo.getCatalogoConcepto() != null) {
            int diasVenc = cargo.getCatalogoConcepto().getDiasParaVencimiento() != null
                    ? cargo.getCatalogoConcepto().getDiasParaVencimiento()
                    : 10;
            LocalDate nuevaFechaVencimiento = requestDTO.fechaEmision().plusDays(diasVenc);
            log.debug(
                    "Recalculando fechaVencimiento={} a partir de nueva fechaEmision={} y diasParaVencimiento={} del concepto '{}'",
                    nuevaFechaVencimiento, requestDTO.fechaEmision(), diasVenc,
                    cargo.getCatalogoConcepto().getNombre());
            cargo.setFechaVencimiento(nuevaFechaVencimiento);
        } else if (requestDTO.fechaVencimiento() != null) {
            cargo.setFechaVencimiento(requestDTO.fechaVencimiento());
        }

        if (cargo.getFechaEmision() != null
                && cargo.getFechaVencimiento() != null
                && cargo.getFechaVencimiento().isBefore(cargo.getFechaEmision())) {
            log.warn("Fallo de negocio al actualizar cargo {}: fechaVencimiento={} es anterior a fechaEmision={}",
                    id, cargo.getFechaVencimiento(), cargo.getFechaEmision());
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_FECHA_INVALIDA);
        }

        if (requestDTO.montoOriginal() != null) {
            // Protección de integridad: solo si no tiene concepto o tiene monto editable
            if (cargo.getCatalogoConcepto() == null
                    || Boolean.TRUE.equals(cargo.getCatalogoConcepto().getEsMontoEditable())) {
                cargo.setMontoOriginal(requestDTO.montoOriginal());
            } else {
                log.debug("Omitiendo actualización de monto: el concepto '{}' tiene tarifa fija no editable.",
                        cargo.getCatalogoConcepto().getNombre());
            }
        }
        if (requestDTO.montoDescuento() != null) {
            cargo.setMontoDescuento(requestDTO.montoDescuento());
        }

        String nuevaEvidencia = requestDTO.evidenciaUrl() != null ? requestDTO.evidenciaUrl().trim() : null;
        String viejaEvidencia = cargo.getEvidenciaUrl();
        if (viejaEvidencia != null && !viejaEvidencia.isBlank() && !viejaEvidencia.equals(nuevaEvidencia)) {
            log.debug("Paso 2.1/4 - Purgando archivo de evidencia anterior en storage R2. url={}", viejaEvidencia);
            try {
                fileStorageService.deleteFileByUrl(viejaEvidencia, true, tenantId, usuarioEjecutor.toString(),
                        "127.0.0.1");
            } catch (Exception e) {
                log.warn("No se pudo eliminar la evidencia anterior del storage ({}): {}", viejaEvidencia,
                        e.getMessage());
            }
        }
        cargo.setEvidenciaUrl(nuevaEvidencia != null && !nuevaEvidencia.isBlank() ? nuevaEvidencia : null);

        BigDecimal recargo = cargo.getMontoRecargo() != null ? cargo.getMontoRecargo() : BigDecimal.ZERO;
        BigDecimal descuento = cargo.getMontoDescuento() != null ? cargo.getMontoDescuento() : BigDecimal.ZERO;
        BigDecimal nuevoMontoTotal = cargo.getMontoOriginal().add(recargo).subtract(descuento);
        cargo.setMontoTotal(nuevoMontoTotal);

        BigDecimal pagado = cargo.getMontoPagado() != null ? cargo.getMontoPagado() : BigDecimal.ZERO;
        BigDecimal nuevoPendiente = nuevoMontoTotal.subtract(pagado);
        cargo.setMontoPendiente(nuevoPendiente.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : nuevoPendiente);

        LocalDate hoy = LocalDate.now(resolverZonaHoraria());
        if (cargo.getMontoPendiente().compareTo(BigDecimal.ZERO) == 0 && pagado.compareTo(BigDecimal.ZERO) > 0) {
            cargo.setEstatus(EstatusCargo.PAGADO);
        } else if (cargo.getFechaVencimiento() != null && !cargo.getFechaVencimiento().isBefore(hoy)
                && cargo.getEstatus() == EstatusCargo.VENCIDO) {
            cargo.setEstatus(
                    pagado.compareTo(BigDecimal.ZERO) > 0 ? EstatusCargo.PAGADO_PARCIAL : EstatusCargo.PENDIENTE);
        }

        cargo.setUpdatedBy(usuarioEjecutor);

        log.debug("Paso 3/4 - Guardando cargo modificado y actualizando saldo de la casa.");
        CargoCasaEntity saved = cargoCasaRepository.save(cargo);
        MultaServiceImpl.sincronizarMultaPagadaSiAplica(multaRepository, saved, usuarioEjecutor);
        AccesoDispositivoServiceImpl.sincronizarSolicitudPagadaSiAplica(solicitudDispositivoRepository, notificationService, saved, usuarioEjecutor);
        AmenidadServiceImpl.sincronizarReservaPagadaSiAplica(reservaAmenidadRepository, notificationService, saved, usuarioEjecutor);
        ConstanciaNoAdeudoServiceImpl.sincronizarConstanciaPagadaSiAplica(
                constanciaNoAdeudoRepository, constanciaNoAdeudoConfigRepository, notificationService, saved, usuarioEjecutor);
        actualizarTotalAdeudoCasa(cargo.getCasa());

        BigDecimal recargoPrevioMora = saved.getMontoRecargo() != null ? saved.getMontoRecargo() : BigDecimal.ZERO;
        if (ESTATUS_PENDIENTES.contains(saved.getEstatus())
                && saved.getFechaVencimiento() != null
                && saved.getFechaVencimiento().isBefore(hoy)) {
            cargoCasaRepository.flush();
            morosidadService.aplicarRecargosMorosidad(tenantId, usuarioEjecutor);
        }

        BigDecimal recargoPosteriorMora = saved.getMontoRecargo() != null ? saved.getMontoRecargo() : BigDecimal.ZERO;
        if (recargoPosteriorMora.compareTo(recargoPrevioMora) == 0) {
            notificarActualizacionCargo(saved, saved.getCasa(), tenantId);
        }

        log.info(
                "Paso 4/4 - Cargo actualizado exitosamente. id={}, fechaEmision={}, fechaVencimiento={}, montoTotal={}, montoPendiente={}",
                saved.getId(), saved.getFechaEmision(), saved.getFechaVencimiento(), saved.getMontoTotal(),
                saved.getMontoPendiente());
        return enriquecerCargoConDatosPago(saved);
    }

    @Override
    @Transactional
    public int emitirCargosMasivos(CargoMasivoRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor) {
        log.debug(
                "Paso 1/4 - Validando datos de emisión masiva. tenantId={}, conceptoId={}, tipoCargo={}, periodo={}/{}",
                tenantId, requestDTO.conceptoId(), requestDTO.tipoCargo(), requestDTO.periodoMes(),
                requestDTO.periodoAnio());

        if (tenantId == null || tenantId.isBlank()) {
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
        }

        LocalDate fechaEmision = requestDTO.fechaEmision() != null ? requestDTO.fechaEmision() : LocalDate.now();

        CatalogoConceptoEntity conceptoEntity = null;
        TipoCargo tipoCargoEfectivo;
        String conceptoEfectivo;
        BigDecimal montoUnitario;
        LocalDate fechaVencimientoEfectiva;

        if (requestDTO.conceptoId() != null) {
            conceptoEntity = catalogoConceptoRepository.findByTenantIdAndId(tenantId, requestDTO.conceptoId())
                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));

            if (!Boolean.TRUE.equals(conceptoEntity.getActivo())) {
                throw new CondominioException(CondominioErrorCode.ERR_CONCEPTO_INACTIVO);
            }

            tipoCargoEfectivo = conceptoEntity.getTipoCargo();

            if (requestDTO.concepto() != null && !requestDTO.concepto().isBlank()) {
                conceptoEfectivo = requestDTO.concepto().trim();
            } else {
                conceptoEfectivo = String.format("%s - %02d/%d", conceptoEntity.getNombre(), requestDTO.periodoMes(),
                        requestDTO.periodoAnio());
            }

            if (!Boolean.TRUE.equals(conceptoEntity.getEsMontoEditable())) {
                montoUnitario = conceptoEntity.getMontoBase();
            } else {
                montoUnitario = (requestDTO.montoFijoSobrescribir() != null
                        && requestDTO.montoFijoSobrescribir().compareTo(BigDecimal.ZERO) > 0)
                                ? requestDTO.montoFijoSobrescribir()
                                : conceptoEntity.getMontoBase();
            }

            if (requestDTO.fechaVencimiento() != null) {
                fechaVencimientoEfectiva = requestDTO.fechaVencimiento();
            } else {
                int diasVenc = conceptoEntity.getDiasParaVencimiento() != null ? conceptoEntity.getDiasParaVencimiento()
                        : 10;
                fechaVencimientoEfectiva = fechaEmision.plusDays(diasVenc);
            }
        } else {
            if (requestDTO.tipoCargo() == null) {
                throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS);
            }
            if (requestDTO.concepto() == null || requestDTO.concepto().isBlank()) {
                throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS);
            }
            if (requestDTO.montoFijoSobrescribir() == null
                    || requestDTO.montoFijoSobrescribir().compareTo(BigDecimal.ZERO) <= 0) {
                throw new CondominioException(CondominioErrorCode.ERR_CARGO_MONTO_INVALIDO);
            }
            if (requestDTO.fechaVencimiento() == null) {
                throw new CondominioException(CondominioErrorCode.ERR_CARGO_FECHA_INVALIDA);
            }

            tipoCargoEfectivo = requestDTO.tipoCargo();
            conceptoEfectivo = requestDTO.concepto().trim();
            montoUnitario = requestDTO.montoFijoSobrescribir();
            fechaVencimientoEfectiva = requestDTO.fechaVencimiento();
        }

        if (montoUnitario == null || montoUnitario.compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_MONTO_INVALIDO);
        }

        if (fechaVencimientoEfectiva.isBefore(fechaEmision)) {
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_FECHA_INVALIDA);
        }

        log.debug("Paso 2/4 - Obteniendo todas las casas activas del condominio.");
        Page<CasaEntity> pageCasas = casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA,
                Pageable.unpaged());
        List<CasaEntity> casasActivas = pageCasas.getContent();

        log.debug("Paso 3/4 - Generando cargos para {} casas activas.", casasActivas.size());
        List<CargoCasaEntity> nuevosCargos = new ArrayList<>();

        for (CasaEntity casa : casasActivas) {
            if (Boolean.TRUE.equals(casa.getEsAreaComun())) {
                log.debug("Omitiendo unidad de área común '{}' (id={}) en emisión masiva de cargos.",
                        casa.getNumeroIdentificador(), casa.getId());
                continue;
            }
            boolean yaExiste = cargoCasaRepository
                    .existsByTenantIdAndCasaIdAndTipoCargoAndPeriodoAnioAndPeriodoMesAndEstatusNot(
                            tenantId,
                            casa.getId(),
                            tipoCargoEfectivo,
                            requestDTO.periodoAnio(),
                            requestDTO.periodoMes(),
                            EstatusCargo.CANCELADO);

            if (yaExiste) {
                log.debug("Omitiendo casa {} por cargo ya emitido en período {}/{}",
                        casa.getNumeroIdentificador(), requestDTO.periodoMes(), requestDTO.periodoAnio());
                continue;
            }

            CargoCasaEntity cargo = CargoCasaEntity.builder()
                    .tenantId(tenantId)
                    .casa(casa)
                    .catalogoConcepto(conceptoEntity)
                    .tipoCargo(tipoCargoEfectivo)
                    .idReferencia(conceptoEntity != null ? conceptoEntity.getId() : null)
                    .concepto(conceptoEfectivo)
                    .periodoAnio(requestDTO.periodoAnio())
                    .periodoMes(requestDTO.periodoMes())
                    .montoOriginal(montoUnitario)
                    .montoDescuento(BigDecimal.ZERO)
                    .montoRecargo(BigDecimal.ZERO)
                    .montoTotal(montoUnitario)
                    .montoPagado(BigDecimal.ZERO)
                    .montoPendiente(montoUnitario)
                    .fechaEmision(fechaEmision)
                    .fechaVencimiento(fechaVencimientoEfectiva)
                    .estatus(EstatusCargo.PENDIENTE)
                    .createdBy(usuarioEjecutor)
                    .updatedBy(usuarioEjecutor)
                    .build();

            nuevosCargos.add(cargo);
        }

        if (!nuevosCargos.isEmpty()) {
            OffsetDateTime now = OffsetDateTime.now();
            for (CargoCasaEntity c : nuevosCargos) {
                CasaEntity casa = c.getCasa();
                BigDecimal saldoDisp = (casa != null && casa.getSaldoAFavor() != null) ? casa.getSaldoAFavor()
                        : BigDecimal.ZERO;
                if (saldoDisp.compareTo(BigDecimal.ZERO) > 0) {
                    if (saldoDisp.compareTo(montoUnitario) >= 0) {
                        casa.setSaldoAFavor(saldoDisp.subtract(montoUnitario));
                        c.setMontoPagado(montoUnitario);
                        c.setMontoPendiente(BigDecimal.ZERO);
                        c.setEstatus(EstatusCargo.PAGADO);
                        c.setFechaPagoCompleto(now);
                    } else {
                        c.setMontoPagado(saldoDisp);
                        c.setMontoPendiente(montoUnitario.subtract(saldoDisp));
                        c.setEstatus(EstatusCargo.PAGADO_PARCIAL);
                        casa.setSaldoAFavor(BigDecimal.ZERO);
                    }
                }
            }
            cargoCasaRepository.saveAll(nuevosCargos);
            for (CargoCasaEntity c : nuevosCargos) {
                CasaEntity casa = c.getCasa();
                BigDecimal pagadoConSaldo = c.getMontoPagado() != null ? c.getMontoPagado() : BigDecimal.ZERO;
                if (pagadoConSaldo.compareTo(BigDecimal.ZERO) > 0 && casa != null) {
                    BigDecimal saldoActual = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;
                    BigDecimal saldoAnterior = saldoActual.add(pagadoConSaldo);
                    UUID pagoId = registrarPagoConSaldoAFavor(casa, c, pagadoConSaldo, now, usuarioEjecutor);
                    SaldoCasaMovimientoEntity mov = SaldoCasaMovimientoEntity.builder()
                            .tenantId(tenantId)
                            .casa(casa)
                            .tipoMovimiento(TipoMovimientoSaldo.CARGO)
                            .monto(pagadoConSaldo)
                            .saldoAnterior(saldoAnterior)
                            .saldoNuevo(saldoActual)
                            .motivo((c.getEstatus() == EstatusCargo.PAGADO
                                    ? "Amortización automática de cargo: "
                                    : "Amortización parcial automática de cargo: ") + c.getConcepto())
                            .pagoId(pagoId)
                            .cargoCasaId(c.getId())
                            .fechaMovimiento(now)
                            .createdBy(usuarioEjecutor)
                            .build();
                    saldoMovimientoRepository.save(mov);
                }
                actualizarTotalAdeudoCasa(casa);
                notificarEmisionCargo(c, casa, tenantId);
            }
        }

        log.info("Paso 4/4 - Emisión masiva completada. Total cargos generados={}", nuevosCargos.size());
        return nuevosCargos.size();
    }

    @Override
    @Transactional(readOnly = true)
    public CargoCasaResponseDTO obtenerCargoPorId(UUID id, String tenantId) {
        log.debug("Paso 1/2 - Consultando cargo por ID. id={}, tenantId={}", id, tenantId);
        CargoCasaEntity cargo = cargoCasaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CARGO_NOT_FOUND));

        log.info("Paso 2/2 - Cargo localizado exitosamente. id={}, concepto={}", cargo.getId(), cargo.getConcepto());
        return enriquecerCargoConDatosPago(cargo);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CargoCasaResponseDTO> listarCargosPaginado(String tenantId, UUID casaId, EstatusCargo estatus,
            TipoCargo tipoCargo, Integer anio, Integer mes, Pageable pageable) {
        return listarCargosPaginado(tenantId, casaId, estatus, tipoCargo, anio, mes, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CargoCasaResponseDTO> listarCargosPaginado(String tenantId, UUID casaId, EstatusCargo estatus,
            TipoCargo tipoCargo, Integer anio, Integer mes, String search, Pageable pageable) {
        String filtroBusqueda = (search != null && !search.isBlank()) ? search.trim() : null;
        int pageNum = (pageable != null && pageable.isPaged()) ? pageable.getPageNumber() : 0;
        log.debug("Consultando cargos con filtros. tenantId={}, casaId={}, estatus={}, search={}, page={}",
                tenantId, casaId, estatus, filtroBusqueda, pageNum);

        Page<CargoCasaEntity> page = (filtroBusqueda != null)
                ? cargoCasaRepository.findWithFiltersAndSearch(tenantId, casaId, estatus, tipoCargo, anio, mes, filtroBusqueda, pageable)
                : cargoCasaRepository.findWithFilters(tenantId, casaId, estatus, tipoCargo, anio, mes, pageable);

        return enriquecerPaginaCargosConDatosPago(tenantId, page);
    }

    @Override
    @Transactional(readOnly = true)
    public CargoKpiResponseDTO obtenerKpisCargos(String tenantId, UUID casaId, TipoCargo tipoCargo, Integer anio,
            Integer mes) {
        log.debug(
                "Paso 1/2 - Consultando KPIs de cobranza y finanzas. tenantId={}, casaId={}, tipoCargo={}, anio={}, mes={}",
                tenantId, casaId, tipoCargo, anio, mes);

        if (tenantId == null || tenantId.isBlank()) {
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
        }

        LocalDate hoy = LocalDate.now();
        CargoKpiResponseDTO kpis = cargoCasaRepository.calcularKpisCargos(
                tenantId, casaId, tipoCargo, anio, mes, hoy);

        if (kpis == null) {
            kpis = CargoKpiResponseDTO.empty();
        }

        log.info("Paso 2/2 - KPIs calculados. emitido={}, pendiente={}, vencido={}, recaudado={}, totalRegistros={}",
                kpis.totalEmitido(), kpis.totalPendiente(), kpis.totalVencido(), kpis.totalRecaudado(),
                kpis.totalRegistros());
        return kpis;
    }

    @Override
    @Transactional
    public void cancelarCargo(UUID id, String tenantId, UUID usuarioEjecutor, String motivo) {
        log.debug("Paso 1/3 - Localizando cargo a cancelar. id={}, tenantId={}", id, tenantId);

        CargoCasaEntity cargo = cargoCasaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CARGO_NOT_FOUND));

        if (cargo.getEstatus() == EstatusCargo.CANCELADO) {
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_YA_LIQUIDADO);
        }

        log.debug("Paso 2/3 - Marcando cargo como CANCELADO y evaluando reintegro/bonificación de pagos previos.");
        BigDecimal montoReintegrado = reintegrarSaldoAFavorPorCancelacionCargo(cargo, tenantId, usuarioEjecutor, motivo);
        cargo.setEstatus(EstatusCargo.CANCELADO);
        cargo.setMontoPendiente(BigDecimal.ZERO);
        cargo.setUpdatedBy(usuarioEjecutor);

        String evidenciaUrl = cargo.getEvidenciaUrl();
        if (evidenciaUrl != null && !evidenciaUrl.isBlank()) {
            log.debug("Paso 2.1/3 - Purgando archivo de evidencia en Cloudflare R2 por cancelación de cargo. url={}",
                    evidenciaUrl);
            try {
                fileStorageService.deleteFileByUrl(evidenciaUrl, true, tenantId, usuarioEjecutor.toString(),
                        "127.0.0.1");
            } catch (Exception e) {
                log.warn("No se pudo eliminar la evidencia del storage ({}): {}", evidenciaUrl, e.getMessage());
            }
            cargo.setEvidenciaUrl(null);
        }

        cargoCasaRepository.save(cargo);
        AccesoDispositivoServiceImpl.sincronizarSolicitudCanceladaSiAplica(
                solicitudDispositivoRepository, notificationService, inventarioDispositivoService,
                cargo, usuarioEjecutor, motivo);
        AmenidadServiceImpl.sincronizarReservaCanceladaSiAplica(
                reservaAmenidadRepository, notificationService, cargo, usuarioEjecutor, motivo);
        ConstanciaNoAdeudoServiceImpl.sincronizarConstanciaCanceladaSiAplica(
                constanciaNoAdeudoRepository, notificationService, cargo, usuarioEjecutor, motivo);

        actualizarTotalAdeudoCasa(cargo.getCasa());
        notificarCancelacionCargo(cargo, tenantId, motivo, montoReintegrado);
        log.info("Paso 3/3 - Cargo cancelado exitosamente. id={}, motivo={}, montoReintegradoASaldoAFavor={}",
                id, motivo, montoReintegrado);
    }

    private CargoCasaResponseDTO enriquecerCargoConDatosPago(CargoCasaEntity cargo) {
        if (cargo == null) {
            return null;
        }
        if (pagoDetalleCargoRepository == null || cargo.getId() == null || cargo.getTenantId() == null) {
            return CargoCasaResponseDTO.fromEntity(cargo);
        }
        List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository
                .findDetallesPagosAprobadosPorCargos(cargo.getTenantId(), List.of(cargo.getId()));
        if (detalles != null && !detalles.isEmpty()) {
            PagoEntity pago = detalles.get(0).getPago();
            if (pago != null) {
                return CargoCasaResponseDTO.fromEntity(cargo, pago.getId(), pago.getFolioTransaccion(), pago.getMetodoPago());
            }
        }
        return CargoCasaResponseDTO.fromEntity(cargo);
    }

    private Page<CargoCasaResponseDTO> enriquecerPaginaCargosConDatosPago(String tenantId, Page<CargoCasaEntity> page) {
        if (page == null || page.isEmpty()) {
            return page != null ? page.map(CargoCasaResponseDTO::fromEntity) : Page.empty();
        }
        if (pagoDetalleCargoRepository == null || tenantId == null) {
            return page.map(CargoCasaResponseDTO::fromEntity);
        }
        List<UUID> cargoIds = page.getContent().stream()
                .map(CargoCasaEntity::getId)
                .filter(Objects::nonNull)
                .toList();
        if (cargoIds.isEmpty()) {
            return page.map(CargoCasaResponseDTO::fromEntity);
        }
        List<PagoDetalleCargoEntity> detalles = pagoDetalleCargoRepository
                .findDetallesPagosAprobadosPorCargos(tenantId, cargoIds);
        Map<UUID, PagoEntity> pagoPorCargo = new HashMap<>();
        if (detalles != null) {
            for (PagoDetalleCargoEntity det : detalles) {
                if (det.getCargoCasa() != null && det.getCargoCasa().getId() != null && det.getPago() != null) {
                    pagoPorCargo.putIfAbsent(det.getCargoCasa().getId(), det.getPago());
                }
            }
        }
        return page.map(c -> {
            PagoEntity pago = c.getId() != null ? pagoPorCargo.get(c.getId()) : null;
            return pago != null
                    ? CargoCasaResponseDTO.fromEntity(c, pago.getId(), pago.getFolioTransaccion(), pago.getMetodoPago())
                    : CargoCasaResponseDTO.fromEntity(c);
        });
    }

    private void actualizarTotalAdeudoCasa(CasaEntity casa) {
        BigDecimal totalAdeudo = cargoCasaRepository.sumMontoPendientePorCasa(
                casa.getTenantId(),
                casa.getId(),
                ESTATUS_PENDIENTES);
        casa.setTotalAdeudo(totalAdeudo != null ? totalAdeudo : BigDecimal.ZERO);
        casaRepository.save(casa);
    }

    private BigDecimal reintegrarSaldoAFavorPorCancelacionCargo(CargoCasaEntity cargo, String tenantId,
                                                                UUID usuarioEjecutor, String motivo) {
        if (saldoMovimientoRepository == null || cargo == null || cargo.getId() == null || cargo.getCasa() == null) {
            return BigDecimal.ZERO;
        }

        CasaEntity casa = cargo.getCasa();
        OffsetDateTime now = OffsetDateTime.now();
        String motivoLimpio = (motivo != null && !motivo.isBlank()) ? motivo.trim() : "Cancelación administrativa";
        BigDecimal maximoReintegrable = cargo.getMontoPagado() != null ? cargo.getMontoPagado() : BigDecimal.ZERO;
        BigDecimal totalReintegrado = BigDecimal.ZERO;

        // 1. Escenario 1: Reintegro de amortizaciones previas hechas con SALDO_A_FAVOR
        List<SaldoCasaMovimientoEntity> amortizaciones = saldoMovimientoRepository
                .findAmortizacionesActivasPorCargo(tenantId, cargo.getId());
        if (amortizaciones != null && !amortizaciones.isEmpty()) {
            for (SaldoCasaMovimientoEntity movAmort : amortizaciones) {
                BigDecimal montoMov = movAmort.getMonto() != null ? movAmort.getMonto() : BigDecimal.ZERO;
                if (montoMov.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                BigDecimal montoReintegrar = (maximoReintegrable.compareTo(BigDecimal.ZERO) > 0)
                        ? montoMov.min(maximoReintegrable.subtract(totalReintegrado).max(BigDecimal.ZERO))
                        : montoMov;
                if (montoReintegrar.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                BigDecimal saldoAnterior = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;
                BigDecimal saldoNuevo = saldoAnterior.add(montoReintegrar);
                casa.setSaldoAFavor(saldoNuevo);
                totalReintegrado = totalReintegrado.add(montoReintegrar);

                movAmort.setEsReversado(true);
                saldoMovimientoRepository.save(movAmort);

                String motivoAjuste = String.format("Reintegro por cancelación de cargo (%s): %s",
                        cargo.getConcepto(), motivoLimpio);
                if (motivoAjuste.length() > 255) {
                    motivoAjuste = motivoAjuste.substring(0, 252) + "...";
                }

                SaldoCasaMovimientoEntity reintegroMov = SaldoCasaMovimientoEntity.builder()
                        .tenantId(tenantId)
                        .casa(casa)
                        .tipoMovimiento(TipoMovimientoSaldo.AJUSTE)
                        .monto(montoReintegrar)
                        .saldoAnterior(saldoAnterior)
                        .saldoNuevo(saldoNuevo)
                        .motivo(motivoAjuste)
                        .cargoCasaId(cargo.getId())
                        .movimientoOrigenId(movAmort.getId())
                        .fechaMovimiento(now)
                        .createdBy(usuarioEjecutor)
                        .build();
                saldoMovimientoRepository.save(reintegroMov);

                if (movAmort.getPagoId() != null && pagoRepository != null) {
                    pagoRepository.findByTenantIdAndId(tenantId, movAmort.getPagoId()).ifPresent(pago -> {
                        if (pago.getMetodoPago() == MetodoPago.SALDO_A_FAVOR) {
                            pago.setEstatusPago(EstatusPago.CANCELADO);
                            pago.setMotivoRechazo("Cargo cancelado: " + motivoLimpio);
                            pago.setUpdatedBy(usuarioEjecutor);
                            pagoRepository.save(pago);
                        }
                    });
                }
            }
        }

        // 2. Escenario 2: Bonificación a Saldo a Favor por pagos con dinero real, estrictamente topada a cargo.getMontoPagado()
        BigDecimal remanentePorBonificar = maximoReintegrable.subtract(totalReintegrado);
        if (pagoDetalleCargoRepository != null && remanentePorBonificar.compareTo(BigDecimal.ZERO) > 0) {
            List<PagoDetalleCargoEntity> detallesAprobados = pagoDetalleCargoRepository
                    .findDetallesPagosAprobadosPorCargos(tenantId, List.of(cargo.getId()));
            if (detallesAprobados != null && !detallesAprobados.isEmpty()) {
                for (PagoDetalleCargoEntity det : detallesAprobados) {
                    remanentePorBonificar = maximoReintegrable.subtract(totalReintegrado);
                    if (remanentePorBonificar.compareTo(BigDecimal.ZERO) <= 0) {
                        break;
                    }
                    PagoEntity pago = det.getPago();
                    if (pago == null || pago.getId() == null || pago.getMetodoPago() == MetodoPago.SALDO_A_FAVOR) {
                        continue;
                    }
                    BigDecimal montoAplicado = det.getMontoAplicado() != null ? det.getMontoAplicado() : BigDecimal.ZERO;
                    if (montoAplicado.compareTo(BigDecimal.ZERO) <= 0) {
                        continue;
                    }
                    boolean yaBonificado = saldoMovimientoRepository
                            .existsByTenantIdAndCargoCasaIdAndPagoIdAndTipoMovimientoAndEsReversadoFalse(
                                    tenantId, cargo.getId(), pago.getId(), TipoMovimientoSaldo.ABONO);
                    if (yaBonificado) {
                        continue;
                    }

                    BigDecimal montoABonificar = montoAplicado.min(remanentePorBonificar);
                    if (montoABonificar.compareTo(BigDecimal.ZERO) <= 0) {
                        continue;
                    }

                    BigDecimal saldoAnterior = casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO;
                    BigDecimal saldoNuevo = saldoAnterior.add(montoABonificar);
                    casa.setSaldoAFavor(saldoNuevo);
                    totalReintegrado = totalReintegrado.add(montoABonificar);

                    String motivoBonificacion = String.format(
                            "Bonificación a saldo a favor por cancelación de cargo pagado (%s) [Folio: %s]: %s",
                            cargo.getConcepto(), pago.getFolioTransaccion(), motivoLimpio);
                    if (motivoBonificacion.length() > 255) {
                        motivoBonificacion = motivoBonificacion.substring(0, 252) + "...";
                    }

                    SaldoCasaMovimientoEntity abonoMov = SaldoCasaMovimientoEntity.builder()
                            .tenantId(tenantId)
                            .casa(casa)
                            .tipoMovimiento(TipoMovimientoSaldo.ABONO)
                            .monto(montoABonificar)
                            .saldoAnterior(saldoAnterior)
                            .saldoNuevo(saldoNuevo)
                            .motivo(motivoBonificacion)
                            .pagoId(pago.getId())
                            .cargoCasaId(cargo.getId())
                            .fechaMovimiento(now)
                            .createdBy(usuarioEjecutor)
                            .build();
                    saldoMovimientoRepository.save(abonoMov);
                }
            }
        }

        return totalReintegrado;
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
                                .filter(uc -> uc.getUsuarioId() != null
                                        && uc.getTipoRelacion() == TipoRelacionUsuario.PROPIETARIO)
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

    private ZoneId resolverZonaHoraria() {
        ZoneId systemZone = ZoneId.systemDefault();
        if ("UTC".equalsIgnoreCase(systemZone.getId())
                || "Etc/UTC".equalsIgnoreCase(systemZone.getId())
                || "Z".equalsIgnoreCase(systemZone.getId())) {
            return ZONA_HORARIA_CONDOMINIO;
        }
        return systemZone;
    }

    private void notificarEmisionCargo(CargoCasaEntity cargo, CasaEntity casa, String tenantId) {
        try {
            List<UsuarioCasaEntity> residentes = usuarioCasaRepository.findResidentesActivosPorCasa(
                    tenantId, casa.getId(), ESTATUS_APROBADOS);

            if (residentes.isEmpty()) {
                log.debug("No hay residentes o dueños activos vinculados a {} para notificar emisión de cargo.",
                        casa.getNumeroIdentificador());
                return;
            }

            boolean tieneEvidencia = cargo.getEvidenciaUrl() != null && !cargo.getEvidenciaUrl().isBlank();
            String titulo = (cargo.getTipoCargo() == TipoCargo.MULTA)
                    ? "Sanción aplicada: " + cargo.getConcepto()
                    : "Nuevo cargo emitido: " + cargo.getConcepto();
            String sufijoEvidencia = tieneEvidencia ? " (Cuenta con evidencia visual adjunta)." : ".";
            String contenido = String.format("Se ha emitido un cargo a %s por $%s MXN. Concepto: %s%s",
                    casa.getNumeroIdentificador(), cargo.getMontoTotal(), cargo.getConcepto(), sufijoEvidencia);

            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.CARGO_EMITIDO.name());
            metadatos.put("accionSubEvento", "CARGO_EMITIDO");
            metadatos.put("cargoId", cargo.getId() != null ? cargo.getId().toString() : "");
            metadatos.put("casaId", casa.getId() != null ? casa.getId().toString() : "");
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
            metadatos.put("tieneEvidencia", tieneEvidencia);
            metadatos.put("evidenciaUrl", tieneEvidencia ? cargo.getEvidenciaUrl() : "");
            metadatos.put("accionTipo", "NAVIGATE");
            metadatos.put("accionUrl", "/cuentas/mi-cuenta?cargoId=" + cargo.getId());
            metadatos.put("accionTexto", tieneEvidencia ? "Ver Detalle y Evidencia" : "Ver Detalle de Cargo");

            for (UsuarioCasaEntity uc : residentes) {
                if (uc.getUsuarioId() == null)
                    continue;
                NotificationRequestDTO notif = NotificationRequestDTO.builder()
                        .titulo(titulo)
                        .contenido(contenido)
                        .tipo(cargo.getTipoCargo() == TipoCargo.MULTA ? TipoNotificacion.WARNING.name()
                                : TipoNotificacion.INFO.name())
                        .canal("WEBSOCKET")
                        .usuarioDestinoId(uc.getUsuarioId().toString())
                        .esBroadcast(false)
                        .metadatos(metadatos)
                        .build();

                notificationService.sendNotification(notif, tenantId, "SYSTEM");
            }
            log.info("Notificación de cargo emitido despachada a {} destinatarios de {}",
                    residentes.size(), casa.getNumeroIdentificador());
        } catch (Exception e) {
            log.warn("No se pudo despachar la notificación de emisión de cargo {}: {}", cargo.getId(), e.getMessage());
        }
    }

    private void notificarActualizacionCargo(CargoCasaEntity cargo, CasaEntity casa, String tenantId) {
        try {
            if (casa == null)
                return;
            List<UsuarioCasaEntity> residentes = usuarioCasaRepository.findResidentesActivosPorCasa(
                    tenantId, casa.getId(), ESTATUS_APROBADOS);

            if (residentes.isEmpty()) {
                return;
            }

            boolean tieneEvidencia = cargo.getEvidenciaUrl() != null && !cargo.getEvidenciaUrl().isBlank();
            String titulo = "Cargo actualizado: " + cargo.getConcepto();
            String contenido = String.format("Se ha actualizado el cargo '%s' en %s. Importe pendiente: $%s MXN.",
                    cargo.getConcepto(), casa.getNumeroIdentificador(), cargo.getMontoPendiente());

            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.CARGO_EMITIDO.name());
            metadatos.put("accionSubEvento", "CARGO_ACTUALIZADO");
            metadatos.put("cargoId", cargo.getId() != null ? cargo.getId().toString() : "");
            metadatos.put("casaId", casa.getId() != null ? casa.getId().toString() : "");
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
            metadatos.put("tieneEvidencia", tieneEvidencia);
            metadatos.put("evidenciaUrl", tieneEvidencia ? cargo.getEvidenciaUrl() : "");
            metadatos.put("accionTipo", "NAVIGATE");
            metadatos.put("accionUrl", "/cuentas/mi-cuenta?cargoId=" + cargo.getId());
            metadatos.put("accionTexto", "Ver Estado de Cuenta");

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
            log.info("Notificación de actualización de cargo despachada a {} destinatarios de {}",
                    residentes.size(), casa.getNumeroIdentificador());
        } catch (Exception e) {
            log.warn("No se pudo despachar la notificación de actualización de cargo {}: {}", cargo.getId(),
                    e.getMessage());
        }
    }

    private void notificarCancelacionCargo(CargoCasaEntity cargo, String tenantId, String motivo,
            BigDecimal montoReintegrado) {
        try {
            CasaEntity casa = cargo.getCasa();
            if (casa == null)
                return;

            List<UsuarioCasaEntity> residentes = usuarioCasaRepository.findResidentesActivosPorCasa(
                    tenantId, casa.getId(), ESTATUS_APROBADOS);

            if (residentes.isEmpty())
                return;

            BigDecimal reintegro = montoReintegrado != null ? montoReintegrado : BigDecimal.ZERO;
            boolean huboReintegro = reintegro.compareTo(BigDecimal.ZERO) > 0;

            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.CARGO_CANCELADO.name());
            metadatos.put("accionSubEvento", huboReintegro ? "CARGO_CANCELADO_CON_ABONO_SALDO" : "CARGO_CANCELADO");
            metadatos.put("cargoId", cargo.getId() != null ? cargo.getId().toString() : "");
            metadatos.put("casaId", casa.getId() != null ? casa.getId().toString() : "");
            metadatos.put("casaNumero", casa.getNumeroIdentificador());
            metadatos.put("concepto", cargo.getConcepto());
            metadatos.put("montoReintegradoSaldoAFavor", reintegro);
            metadatos.put("totalAdeudo", casa.getTotalAdeudo() != null ? casa.getTotalAdeudo() : BigDecimal.ZERO);
            metadatos.put("saldoAFavor", casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO);
            metadatos.put("motivoCancelacion", motivo != null ? motivo : "Cancelación administrativa");
            metadatos.put("accionTipo", "NAVIGATE");
            metadatos.put("accionUrl", "/cuentas/mi-cuenta");
            metadatos.put("accionTexto", "Ver Estado de Cuenta");

            String contenido = huboReintegro
                    ? String.format(
                            "Se ha cancelado el cargo '%s' en %s y se han acreditado $%s MXN a tu Saldo a Favor. Motivo: %s",
                            cargo.getConcepto(), casa.getNumeroIdentificador(), reintegro,
                            motivo != null ? motivo : "Ajuste administrativo")
                    : String.format("Se ha cancelado el cargo '%s' en %s. Motivo: %s",
                            cargo.getConcepto(), casa.getNumeroIdentificador(),
                            motivo != null ? motivo : "Ajuste administrativo");

            for (UsuarioCasaEntity uc : residentes) {
                if (uc.getUsuarioId() == null)
                    continue;
                NotificationRequestDTO notif = NotificationRequestDTO.builder()
                        .titulo("Cargo cancelado: " + cargo.getConcepto())
                        .contenido(contenido)
                        .tipo(huboReintegro ? TipoNotificacion.SUCCESS.name() : TipoNotificacion.INFO.name())
                        .canal("WEBSOCKET")
                        .usuarioDestinoId(uc.getUsuarioId().toString())
                        .esBroadcast(false)
                        .metadatos(metadatos)
                        .build();

                notificationService.sendNotification(notif, tenantId, "SYSTEM");
            }
        } catch (Exception e) {
            log.warn("No se pudo despachar notificación de cancelación de cargo {}: {}", cargo.getId(), e.getMessage());
        }
    }
}