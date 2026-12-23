package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.ReglaMorosidadRequestDTO;
import com.gotremi.modules.condominio.dto.ReglaMorosidadResponseDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.ReglaMorosidadEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.ReglaMorosidadRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.MorosidadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MorosidadServiceImpl implements MorosidadService {

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");

    private static final List<EstatusCargo> ESTATUS_PENDIENTES = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO
    );

    private static final List<EstatusAprobacion> ESTATUS_APROBADOS = List.of(
            EstatusAprobacion.APROBADO_ADMIN,
            EstatusAprobacion.APROBADO_DUENO
    );

    private final ReglaMorosidadRepository reglaMorosidadRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaRepository cargoCasaRepository;
    private final UsuarioCasaRepository usuarioCasaRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public ReglaMorosidadResponseDTO guardarRegla(ReglaMorosidadRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor) {
        log.debug("Paso 1/3 - Guardando regla de morosidad. tenantId={}, casaId={}", tenantId, requestDTO.casaId());

        CasaEntity casa = null;
        if (requestDTO.casaId() != null) {
            casa = casaRepository.findByTenantIdAndId(tenantId, requestDTO.casaId())
                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));
        }

        Optional<ReglaMorosidadEntity> existente = (casa != null)
                ? reglaMorosidadRepository.findReglaPorCasa(tenantId, casa.getId())
                : reglaMorosidadRepository.findReglaGlobalTenant(tenantId);

        ReglaMorosidadEntity entity = existente.orElseGet(() -> ReglaMorosidadEntity.builder()
                .tenantId(tenantId)
                .casa(null)
                .createdBy(usuarioEjecutor)
                .build());

        entity.setCasa(casa);
        entity.setPorcentajeRecargoMensual(requestDTO.porcentajeRecargoMensual());
        entity.setMontoFijoRecargo(requestDTO.montoFijoRecargo() != null ? requestDTO.montoFijoRecargo() : BigDecimal.ZERO);
        entity.setDiasGracia(requestDTO.diasGracia());
        entity.setTipoCalculo(requestDTO.tipoCalculo() != null ? requestDTO.tipoCalculo() : "PORCENTAJE_SALDO");
        entity.setAplicaRecargoAutomatico(requestDTO.aplicaRecargoAutomatico() != null ? requestDTO.aplicaRecargoAutomatico() : true);
        entity.setMotivoPersonalizacion(requestDTO.motivoPersonalizacion());
        entity.setActivo(requestDTO.activo() != null ? requestDTO.activo() : true);
        entity.setUpdatedBy(usuarioEjecutor);

        ReglaMorosidadEntity saved = reglaMorosidadRepository.save(entity);
        log.info("Paso 3/3 - Regla de morosidad guardada exitosamente. id={}, global={}", saved.getId(), casa == null);
        return ReglaMorosidadResponseDTO.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ReglaMorosidadResponseDTO obtenerRegla(UUID casaId, String tenantId) {
        log.debug("Consultando regla de morosidad aplicable. casaId={}, tenantId={}", casaId, tenantId);

        if (casaId != null) {
            Optional<ReglaMorosidadEntity> reglaCasa = reglaMorosidadRepository.findReglaPorCasa(tenantId, casaId);
            if (reglaCasa.isPresent()) {
                return ReglaMorosidadResponseDTO.fromEntity(reglaCasa.get());
            }
        }

        ReglaMorosidadEntity reglaGlobal = reglaMorosidadRepository.findReglaGlobalTenant(tenantId)
                .orElseGet(() -> ReglaMorosidadEntity.builder()
                        .tenantId(tenantId)
                        .porcentajeRecargoMensual(new BigDecimal("5.00"))
                        .montoFijoRecargo(BigDecimal.ZERO)
                        .diasGracia(10)
                        .tipoCalculo("PORCENTAJE_SALDO")
                        .aplicaRecargoAutomatico(true)
                        .activo(true)
                        .build());

        return ReglaMorosidadResponseDTO.fromEntity(reglaGlobal);
    }

    @Override
    @Transactional(readOnly = true)
    public ReglaMorosidadResponseDTO obtenerReglaPorId(UUID reglaId, String tenantId) {
        log.debug("Consultando regla de morosidad por ID. id={}, tenantId={}", reglaId, tenantId);

        ReglaMorosidadEntity entity = reglaMorosidadRepository.findByTenantIdAndId(tenantId, reglaId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_MORO_NOT_FOUND));

        return ReglaMorosidadResponseDTO.fromEntity(entity);
    }

    @Override
    @Transactional
    public ReglaMorosidadResponseDTO actualizarRegla(UUID reglaId, ReglaMorosidadRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor) {
        log.debug("Actualizando regla de morosidad. id={}, tenantId={}", reglaId, tenantId);

        ReglaMorosidadEntity entity = reglaMorosidadRepository.findByTenantIdAndId(tenantId, reglaId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_MORO_NOT_FOUND));

        if (requestDTO.casaId() != null) {
            CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, requestDTO.casaId())
                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));
            entity.setCasa(casa);
        }

        entity.setPorcentajeRecargoMensual(requestDTO.porcentajeRecargoMensual());
        if (requestDTO.montoFijoRecargo() != null) {
            entity.setMontoFijoRecargo(requestDTO.montoFijoRecargo());
        }
        entity.setDiasGracia(requestDTO.diasGracia());
        if (requestDTO.tipoCalculo() != null) {
            entity.setTipoCalculo(requestDTO.tipoCalculo());
        }
        if (requestDTO.aplicaRecargoAutomatico() != null) {
            entity.setAplicaRecargoAutomatico(requestDTO.aplicaRecargoAutomatico());
        }
        entity.setMotivoPersonalizacion(requestDTO.motivoPersonalizacion());
        if (requestDTO.activo() != null) {
            entity.setActivo(requestDTO.activo());
        }
        entity.setUpdatedBy(usuarioEjecutor);

        ReglaMorosidadEntity saved = reglaMorosidadRepository.save(entity);
        log.info("Regla de morosidad actualizada exitosamente. id={}", saved.getId());
        return ReglaMorosidadResponseDTO.fromEntity(saved);
    }

    @Override
    @Transactional
    public void eliminarRegla(UUID reglaId, String tenantId, UUID usuarioEjecutor) {
        log.debug("Eliminando regla de morosidad. id={}, tenantId={}", reglaId, tenantId);

        ReglaMorosidadEntity entity = reglaMorosidadRepository.findByTenantIdAndId(tenantId, reglaId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_MORO_NOT_FOUND));

        if (entity.getCasa() == null) {
            log.warn("Intento de eliminar regla global de morosidad. reglaId={}", reglaId);
            throw new CondominioException(CondominioErrorCode.ERR_MORO_GLOBAL_NO_ELIMINABLE);
        }

        reglaMorosidadRepository.delete(entity);
        log.info("Regla personalizada de morosidad eliminada exitosamente. id={}, casaId={}", reglaId, entity.getCasa().getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReglaMorosidadResponseDTO> listarReglas(String tenantId, Pageable pageable) {
        return reglaMorosidadRepository.findByTenantId(tenantId, pageable)
                .map(ReglaMorosidadResponseDTO::fromEntity);
    }

    @Override
    @Transactional
    public int aplicarRecargosMorosidadGlobal() {
        return aplicarRecargosMorosidad(null, null);
    }

    @Override
    @Transactional
    public int aplicarRecargosMorosidad(String tenantId, UUID usuarioEjecutor) {
        LocalDate hoy = LocalDate.now(resolverZonaHoraria());
        String alcanceTenant = (tenantId != null && !tenantId.isBlank()) ? tenantId : "TODOS_LOS_TENANTS";
        log.debug("Paso 1/4 - Buscando cargos vencidos para evaluación de morosidad. tenant={}, fechaCorte={}", alcanceTenant, hoy);

        List<CargoCasaEntity> cargosVencidos = (tenantId != null && !tenantId.isBlank())
                ? cargoCasaRepository.findCargosVencidosParaMorosidad(tenantId, ESTATUS_PENDIENTES, hoy)
                : cargoCasaRepository.findAllCargosVencidosParaMorosidad(ESTATUS_PENDIENTES, hoy);

        if (cargosVencidos.isEmpty()) {
            reconciliarBalancesCasas(tenantId);
            log.info("Paso 2/4 - No existen cargos pendientes vencidos para procesar morosidad (tenant={}).", alcanceTenant);
            return 0;
        }

        log.debug("Paso 2/4 - Evaluando reglas de morosidad para {} cargos vencidos identificados.", cargosVencidos.size());
        int recargosAplicados = 0;
        int marcadosVencidosSinRecargo = 0;

        for (CargoCasaEntity cargo : cargosVencidos) {
            String cargoTenantId = cargo.getTenantId();
            CasaEntity casa = cargo.getCasa();
            ReglaMorosidadResponseDTO regla = obtenerRegla(casa.getId(), cargoTenantId);

            int diasGracia = regla.diasGracia() != null ? Math.max(0, regla.diasGracia()) : 0;
            LocalDate fechaLimiteConGracia = cargo.getFechaVencimiento().plusDays(diasGracia);
            BigDecimal recargoActual = cargo.getMontoRecargo() != null ? cargo.getMontoRecargo() : BigDecimal.ZERO;

            if (!Boolean.TRUE.equals(regla.activo()) || !Boolean.TRUE.equals(regla.aplicaRecargoAutomatico())) {
                if (cargo.getEstatus() == EstatusCargo.PENDIENTE) {
                    cargo.setEstatus(EstatusCargo.VENCIDO);
                    cargo.setUpdatedBy(usuarioEjecutor);
                    cargoCasaRepository.save(cargo);
                    marcadosVencidosSinRecargo++;
                }
                reconciliarTotalAdeudoCasaSiDesfasado(casa);
                log.debug("Paso 3/4 - Omitiendo recargo automático para cargoId={} (casa={}, tenant={}): regla inactiva o recargo automático deshabilitado.",
                        cargo.getId(), casa.getNumeroIdentificador(), cargoTenantId);
                continue;
            }

            if (recargoActual.compareTo(BigDecimal.ZERO) > 0) {
                reconciliarTotalAdeudoCasaSiDesfasado(casa);
                log.debug("Paso 3/4 - Cargo ya cuenta con recargo de morosidad aplicado previamente. cargoId={}, montoRecargo={}",
                        cargo.getId(), recargoActual);
                continue;
            }

            if (!hoy.isAfter(fechaLimiteConGracia)) {
                if (cargo.getEstatus() == EstatusCargo.PENDIENTE) {
                    cargo.setEstatus(EstatusCargo.VENCIDO);
                    cargo.setUpdatedBy(usuarioEjecutor);
                    cargoCasaRepository.save(cargo);
                    marcadosVencidosSinRecargo++;
                }
                reconciliarTotalAdeudoCasaSiDesfasado(casa);
                log.debug("Paso 3/4 - Cargo vencido aún dentro de días de gracia. cargoId={}, casa={}, fechaVencimiento={}, diasGracia={}, fechaLimiteGracia={}, hoy={}",
                        cargo.getId(), casa.getNumeroIdentificador(), cargo.getFechaVencimiento(), diasGracia, fechaLimiteConGracia, hoy);
                continue;
            }

            BigDecimal baseCalculo = cargo.getMontoPendiente();
            BigDecimal recargo;

            String tipo = regla.tipoCalculo() != null ? regla.tipoCalculo() : "PORCENTAJE_SALDO";
            if ("MONTO_FIJO".equalsIgnoreCase(tipo)) {
                recargo = regla.montoFijoRecargo() != null ? regla.montoFijoRecargo() : BigDecimal.ZERO;
            } else if ("MIXTO".equalsIgnoreCase(tipo)) {
                BigDecimal porcentaje = baseCalculo.multiply(regla.porcentajeRecargoMensual())
                        .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
                BigDecimal fijo = regla.montoFijoRecargo() != null ? regla.montoFijoRecargo() : BigDecimal.ZERO;
                recargo = porcentaje.add(fijo);
            } else {
                // PORCENTAJE_SALDO por defecto
                recargo = baseCalculo.multiply(regla.porcentajeRecargoMensual())
                        .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            }

            if (recargo.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal descuento = cargo.getMontoDescuento() != null ? cargo.getMontoDescuento() : BigDecimal.ZERO;
                BigDecimal pagado = cargo.getMontoPagado() != null ? cargo.getMontoPagado() : BigDecimal.ZERO;

                cargo.setMontoRecargo(recargo);
                cargo.setMontoTotal(cargo.getMontoOriginal().add(recargo).subtract(descuento));
                cargo.setMontoPendiente(cargo.getMontoTotal().subtract(pagado));
                cargo.setEstatus(EstatusCargo.VENCIDO);
                cargo.setUpdatedBy(usuarioEjecutor);

                cargoCasaRepository.save(cargo);
                cargoCasaRepository.flush();
                actualizarTotalAdeudoCasa(casa);
                notificarCambioMorosidadCargo(cargo, casa, cargoTenantId, recargo, false, null);
                recargosAplicados++;

                log.info("Paso 3/4 - Recargo por morosidad aplicado. cargoId={}, casa={}, tenant={}, recargo={}, nuevoPendiente={}",
                        cargo.getId(), casa.getNumeroIdentificador(), cargoTenantId, recargo, cargo.getMontoPendiente());
            } else {
                if (cargo.getEstatus() == EstatusCargo.PENDIENTE) {
                    cargo.setEstatus(EstatusCargo.VENCIDO);
                    cargo.setUpdatedBy(usuarioEjecutor);
                    cargoCasaRepository.save(cargo);
                    marcadosVencidosSinRecargo++;
                }
                reconciliarTotalAdeudoCasaSiDesfasado(casa);
                log.debug("Paso 3/4 - Cargo vencido con recargo calculado en $0.00; no se aplica recargo ni se emite notificación. cargoId={}, casa={}, tenant={}",
                        cargo.getId(), casa.getNumeroIdentificador(), cargoTenantId);
            }
        }

        reconciliarBalancesCasas(tenantId);

        log.info("Paso 4/4 - Proceso de morosidad concluido (tenant={}). Recargos aplicados={}, Cargos actualizados a VENCIDO en gracia={}",
                alcanceTenant, recargosAplicados, marcadosVencidosSinRecargo);
        return recargosAplicados;
    }

    private void reconciliarBalancesCasas(String tenantId) {
        int casasReconciliadas = (tenantId != null && !tenantId.isBlank())
                ? casaRepository.reconciliarTotalAdeudoPorTenant(tenantId)
                : casaRepository.reconciliarTotalAdeudoGlobal();
        if (casasReconciliadas > 0) {
            log.info("Reconciliación automática de condominio.casas.total_adeudo: {} casa(s) sincronizada(s) con sus cargos pendientes.",
                    casasReconciliadas);
        }
    }

    @Override
    @Transactional
    public void condonarRecargo(UUID cargoId, String motivo, String tenantId, UUID usuarioEjecutor) {
        log.debug("Paso 1/3 - Condonando recargo de morosidad para cargoId={}, tenantId={}", cargoId, tenantId);

        CargoCasaEntity cargo = cargoCasaRepository.findByTenantIdAndId(tenantId, cargoId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CARGO_NOT_FOUND));

        if (cargo.getMontoRecargo() == null || cargo.getMontoRecargo().compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("Intento de condonar recargo a cargo sin morosidad aplicada. cargoId={}", cargoId);
            throw new CondominioException(CondominioErrorCode.ERR_MORO_CARGO_SIN_RECARGO);
        }

        BigDecimal recargoRemovido = cargo.getMontoRecargo();
        BigDecimal descuento = cargo.getMontoDescuento() != null ? cargo.getMontoDescuento() : BigDecimal.ZERO;
        BigDecimal pagado = cargo.getMontoPagado() != null ? cargo.getMontoPagado() : BigDecimal.ZERO;

        cargo.setMontoRecargo(BigDecimal.ZERO);
        cargo.setMontoTotal(cargo.getMontoOriginal().subtract(descuento));
        cargo.setMontoPendiente(cargo.getMontoTotal().subtract(pagado));

        LocalDate hoy = LocalDate.now(resolverZonaHoraria());
        // Actualizar estatus según el nuevo saldo
        if (cargo.getMontoPendiente().compareTo(BigDecimal.ZERO) <= 0) {
            cargo.setEstatus(EstatusCargo.PAGADO);
        } else if (pagado.compareTo(BigDecimal.ZERO) > 0) {
            cargo.setEstatus(EstatusCargo.PAGADO_PARCIAL);
        } else if (hoy.isAfter(cargo.getFechaVencimiento())) {
            cargo.setEstatus(EstatusCargo.VENCIDO);
        } else {
            cargo.setEstatus(EstatusCargo.PENDIENTE);
        }

        cargo.setUpdatedBy(usuarioEjecutor);
        cargoCasaRepository.save(cargo);
        cargoCasaRepository.flush();
        actualizarTotalAdeudoCasa(cargo.getCasa());
        notificarCambioMorosidadCargo(cargo, cargo.getCasa(), tenantId, recargoRemovido, true, motivo);

        log.info("Paso 3/3 - Recargo de morosidad condonado exitosamente. cargoId={}, recargoRemovido={}, motivo={}",
                cargoId, recargoRemovido, motivo);
    }

    private void notificarCambioMorosidadCargo(CargoCasaEntity cargo, CasaEntity casa, String tenantId,
                                               BigDecimal montoRecargoMovimiento, boolean esCondonacion, String motivo) {
        try {
            if (casa == null || casa.getId() == null || usuarioCasaRepository == null || notificationService == null) {
                return;
            }

            List<UsuarioCasaEntity> residentes = usuarioCasaRepository.findResidentesActivosPorCasa(
                    tenantId, casa.getId(), ESTATUS_APROBADOS);

            if (residentes == null || residentes.isEmpty()) {
                return;
            }

            boolean tieneEvidencia = cargo.getEvidenciaUrl() != null && !cargo.getEvidenciaUrl().isBlank();
            String titulo = esCondonacion
                    ? "Recargo condonado: " + cargo.getConcepto()
                    : "Recargo por morosidad: " + cargo.getConcepto();
            String contenido = esCondonacion
                    ? String.format("Se ha condonado el recargo por $%s MXN del cargo '%s' en %s. Nuevo saldo del cargo: $%s MXN.",
                            montoRecargoMovimiento, cargo.getConcepto(), casa.getNumeroIdentificador(), cargo.getMontoPendiente())
                    : String.format("Se ha aplicado un recargo por morosidad de $%s MXN al cargo vencido '%s' en %s. Nuevo importe pendiente: $%s MXN.",
                            montoRecargoMovimiento, cargo.getConcepto(), casa.getNumeroIdentificador(), cargo.getMontoPendiente());

            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.CARGO_EMITIDO.name());
            metadatos.put("accionSubEvento", esCondonacion ? "RECARGO_MOROSIDAD_CONDONADO" : "RECARGO_MOROSIDAD_APLICADO");
            metadatos.put("cargoId", cargo.getId() != null ? cargo.getId().toString() : "");
            metadatos.put("casaId", casa.getId().toString());
            metadatos.put("casaNumero", casa.getNumeroIdentificador());
            metadatos.put("concepto", cargo.getConcepto());
            metadatos.put("montoOriginal", cargo.getMontoOriginal());
            metadatos.put("montoRecargo", cargo.getMontoRecargo() != null ? cargo.getMontoRecargo() : BigDecimal.ZERO);
            metadatos.put("montoDescuento", cargo.getMontoDescuento() != null ? cargo.getMontoDescuento() : BigDecimal.ZERO);
            metadatos.put("montoTotal", cargo.getMontoTotal());
            metadatos.put("montoPagado", cargo.getMontoPagado() != null ? cargo.getMontoPagado() : BigDecimal.ZERO);
            metadatos.put("montoPendiente", cargo.getMontoPendiente());
            metadatos.put("estatus", cargo.getEstatus() != null ? cargo.getEstatus().name() : "");
            metadatos.put("totalAdeudo", casa.getTotalAdeudo() != null ? casa.getTotalAdeudo() : BigDecimal.ZERO);
            metadatos.put("saldoAFavor", casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO);
            metadatos.put("tipoCargo", cargo.getTipoCargo() != null ? cargo.getTipoCargo().name() : "");
            metadatos.put("fechaVencimiento", cargo.getFechaVencimiento() != null ? cargo.getFechaVencimiento().toString() : "");
            metadatos.put("tieneEvidencia", tieneEvidencia);
            metadatos.put("evidenciaUrl", tieneEvidencia ? cargo.getEvidenciaUrl() : "");
            if (motivo != null && !motivo.isBlank()) {
                metadatos.put("motivo", motivo);
            }
            metadatos.put("accionTipo", "NAVIGATE");
            metadatos.put("accionUrl", "/cuentas/mi-cuenta?cargoId=" + cargo.getId());
            metadatos.put("accionTexto", "Ver Estado de Cuenta");

            for (UsuarioCasaEntity uc : residentes) {
                if (uc.getUsuarioId() == null) continue;
                NotificationRequestDTO notif = NotificationRequestDTO.builder()
                        .titulo(titulo)
                        .contenido(contenido)
                        .tipo(esCondonacion ? TipoNotificacion.SUCCESS.name() : TipoNotificacion.WARNING.name())
                        .canal("WEBSOCKET")
                        .usuarioDestinoId(uc.getUsuarioId().toString())
                        .esBroadcast(false)
                        .metadatos(metadatos)
                        .build();

                notificationService.sendNotification(notif, tenantId, "SYSTEM");
            }
        } catch (Exception e) {
            log.warn("No se pudo despachar notificación de morosidad para cargo {}: {}", cargo.getId(), e.getMessage());
        }
    }

    private void reconciliarTotalAdeudoCasaSiDesfasado(CasaEntity casa) {
        if (casa == null || casa.getId() == null) {
            return;
        }
        BigDecimal totalReal = cargoCasaRepository.sumMontoPendientePorCasa(
                casa.getTenantId(),
                casa.getId(),
                ESTATUS_PENDIENTES
        );
        BigDecimal adeudoEsperado = totalReal != null ? totalReal : BigDecimal.ZERO;
        BigDecimal adeudoActual = casa.getTotalAdeudo() != null ? casa.getTotalAdeudo() : BigDecimal.ZERO;
        if (adeudoActual.compareTo(adeudoEsperado) != 0) {
            log.info("Auto-corrigiendo desfase en totalAdeudo para casa {} (id={}): anterior={}, real={}",
                    casa.getNumeroIdentificador(), casa.getId(), adeudoActual, adeudoEsperado);
            casa.setTotalAdeudo(adeudoEsperado);
            casaRepository.save(casa);
        }
    }

    private void actualizarTotalAdeudoCasa(CasaEntity casa) {
        if (casa == null || casa.getId() == null) {
            return;
        }
        BigDecimal totalAdeudo = cargoCasaRepository.sumMontoPendientePorCasa(
                casa.getTenantId(),
                casa.getId(),
                ESTATUS_PENDIENTES
        );
        casa.setTotalAdeudo(totalAdeudo != null ? totalAdeudo : BigDecimal.ZERO);
        casaRepository.save(casa);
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
}
