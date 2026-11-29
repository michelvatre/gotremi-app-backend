package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.*;
import com.gotremi.modules.condominio.enums.*;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.*;
import com.gotremi.modules.condominio.service.DashboardService;
import com.gotremi.modules.condominio.service.MorosidadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Month;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

        private final CasaRepository casaRepository;
        private final UsuarioCasaRepository usuarioCasaRepository;
        private final CargoCasaRepository cargoCasaRepository;
        private final PagoRepository pagoRepository;
        private final LecturaAguaRepository lecturaAguaRepository;
        private final MacroMedidorLecturaRepository macroMedidorLecturaRepository;
        private final MovimientoCajaCondominioRepository movimientoCajaRepository;
        private final SolicitudDispositivoRepository solicitudDispositivoRepository;
        private final AccesoDispositivoRepository accesoDispositivoRepository;
        private final ReservaAmenidadRepository reservaAmenidadRepository;
        private final MultaRepository multaRepository;
        private final MorosidadService morosidadService;

        private static final Set<EstatusAprobacion> ESTATUS_APROBADOS = Set.of(
                        EstatusAprobacion.APROBADO_DUENO,
                        EstatusAprobacion.APROBADO_ADMIN);

        @Override
        @Transactional(readOnly = true)
        public DashboardResidenteDTO obtenerDashboardResidente(UUID casaId, Integer anio, String tenantId,
                        UUID usuarioId) {
                log.debug("Generando Dashboard 360 de Residente. casaId={}, anio={}, tenantId={}, usuarioId={}",
                                casaId, anio, tenantId, usuarioId);

                UUID targetCasaId = casaId;
                if (targetCasaId == null) {
                        var vinculaciones = usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId,
                                        Pageable.unpaged());
                        var vinculacionValida = vinculaciones.stream()
                                        .filter(v -> ESTATUS_APROBADOS.contains(v.getEstatusAprobacion()))
                                        .findFirst()
                                        .orElseThrow(() -> new CondominioException(
                                                        CondominioErrorCode.ERR_CASA_NOT_FOUND));
                        targetCasaId = vinculacionValida.getCasa().getId();
                } else {
                        boolean perteneceACasa = usuarioCasaRepository
                                        .existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                                                        tenantId, usuarioId, targetCasaId, ESTATUS_APROBADOS);
                        if (!perteneceACasa) {
                                log.warn("Acceso denegado al dashboard de casa ajena {}. usuarioId={}", targetCasaId,
                                                usuarioId);
                                throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
                        }
                }

                CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, targetCasaId)
                                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

                BigDecimal totalAdeudo = cargoCasaRepository.sumMontoPendientePorCasa(
                                tenantId, casa.getId(),
                                List.of(EstatusCargo.PENDIENTE, EstatusCargo.PAGADO_PARCIAL, EstatusCargo.VENCIDO));
                if (totalAdeudo == null)
                        totalAdeudo = BigDecimal.ZERO;

                ReglaMorosidadResponseDTO regla = morosidadService.obtenerRegla(casa.getId(), tenantId);
                int diasGracia = regla != null && regla.diasGracia() != null ? regla.diasGracia() : 10;

                List<CargoCasaEntity> cargosPendientes = cargoCasaRepository.findCargosPendientesPorCasaOrdenados(
                                tenantId, casa.getId(),
                                List.of(EstatusCargo.PENDIENTE, EstatusCargo.PAGADO_PARCIAL, EstatusCargo.VENCIDO));

                String estatusMorosidad = "AL_CORRIENTE";
                if (totalAdeudo.compareTo(BigDecimal.ZERO) > 0) {
                        LocalDate hoy = LocalDate.now();
                        boolean tieneVencidos = cargosPendientes.stream()
                                        .anyMatch(c -> c.getEstatus() == EstatusCargo.VENCIDO
                                                        || hoy.isAfter(c.getFechaVencimiento().plusDays(diasGracia)));
                        estatusMorosidad = tieneVencidos ? "MOROSO" : "CON_ADEUDO";
                }

                CargoCasaResponseDTO proximoCargo = cargosPendientes.isEmpty() ? null
                                : CargoCasaResponseDTO.fromEntity(cargosPendientes.get(0));

                List<UsuarioCasaResponseDTO> habitantes = usuarioCasaRepository.findByTenantIdAndCasaId(
                                tenantId, casa.getId(), PageRequest.of(0, 20)).map(UsuarioCasaResponseDTO::fromEntity)
                                .getContent();

                List<AccesoDispositivoDTO> dispositivos = accesoDispositivoRepository.findByTenantIdAndCasaId(
                                tenantId, casa.getId()).stream().map(AccesoDispositivoDTO::fromEntity).toList();

                List<CargoCasaResponseDTO> ultimosCargos = cargoCasaRepository
                                .findTop5ByTenantIdAndCasaIdOrderByCreatedAtDesc(tenantId, casa.getId())
                                .stream()
                                .map(CargoCasaResponseDTO::fromEntity)
                                .toList();

                List<PagoResponseDTO> ultimosPagos = pagoRepository
                                .findTop5ByTenantIdAndCasaIdOrderByCreatedAtDesc(tenantId, casa.getId())
                                .stream()
                                .map(PagoResponseDTO::fromEntity)
                                .toList();

                int targetAnio = anio != null ? anio : LocalDate.now().getYear();
                List<HistorialPagoMesDTO> historialPagos = calcularHistorialPagosAnual(casa.getId(), targetAnio,
                                tenantId);

                List<HistorialConsumoAguaMesDTO> historialAgua = calcularHistorialAgua(casa.getId(), tenantId);

                List<ReservaAmenidadResponseDTO> proximasReservas = reservaAmenidadRepository
                                .findByTenantIdAndCasaIdAndFechaEventoGreaterThanEqualOrderByFechaEventoAscHoraInicioAsc(
                                                tenantId, casa.getId(), LocalDate.now())
                                .stream().map(ReservaAmenidadResponseDTO::fromEntity).toList();

                return new DashboardResidenteDTO(
                                casa.getId(),
                                casa.getNumeroIdentificador(),
                                totalAdeudo,
                                casa.getSaldoAFavor() != null ? casa.getSaldoAFavor() : BigDecimal.ZERO,
                                estatusMorosidad,
                                diasGracia,
                                proximoCargo,
                                habitantes,
                                dispositivos,
                                ultimosCargos,
                                ultimosPagos,
                                historialPagos,
                                historialAgua,
                                proximasReservas);
        }

        @Override
        @Transactional(readOnly = true)
        public DashboardAdminDTO obtenerDashboardAdmin(Integer anio, Integer mes, String tenantId) {
                log.debug("Generando Dashboard Ejecutivo de Administración. anio={}, mes={}, tenantId={}",
                                anio, mes, tenantId);

                int targetAnio = anio != null ? anio : LocalDate.now().getYear();
                int targetMes = mes != null ? mes : LocalDate.now().getMonthValue();

                long totalCasasActivas = casaRepository.countByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA);

                List<CasaEntity> casasActivas = casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA);
                long morosasCount = 0;
                List<TopDeudorDTO> rankingDeudores = new ArrayList<>();

                for (CasaEntity c : casasActivas) {
                        BigDecimal adeudoCasa = cargoCasaRepository.sumMontoPendientePorCasa(
                                        tenantId, c.getId(), List.of(EstatusCargo.PENDIENTE,
                                                        EstatusCargo.PAGADO_PARCIAL, EstatusCargo.VENCIDO));
                        if (adeudoCasa != null && adeudoCasa.compareTo(BigDecimal.ZERO) > 0) {
                                morosasCount++;
                                List<CargoCasaEntity> vencidos = cargoCasaRepository
                                                .findCargosPendientesPorCasaOrdenados(
                                                                tenantId, c.getId(), List.of(EstatusCargo.VENCIDO));
                                BigDecimal saldoVencido = vencidos.stream()
                                                .map(CargoCasaEntity::getMontoPendiente)
                                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                                rankingDeudores.add(new TopDeudorDTO(
                                                c.getId(),
                                                c.getNumeroIdentificador(),
                                                adeudoCasa,
                                                saldoVencido,
                                                vencidos.size()));
                        }
                }

                rankingDeudores.sort((a, b) -> b.totalAdeudo().compareTo(a.totalAdeudo()));
                List<TopDeudorDTO> topDeudores = rankingDeudores.stream().limit(5).toList();

                long alCorrienteCount = Math.max(0, totalCasasActivas - morosasCount);
                BigDecimal porcentajeMorosidad = totalCasasActivas > 0
                                ? BigDecimal.valueOf(morosasCount * 100.0 / totalCasasActivas).setScale(2,
                                                RoundingMode.HALF_UP)
                                : BigDecimal.ZERO;

                BigDecimal carteraVencida = cargoCasaRepository.sumMontoPendientePorTenantAndEstatus(tenantId,
                                EstatusCargo.VENCIDO);
                if (carteraVencida == null)
                        carteraVencida = BigDecimal.ZERO;

                OffsetDateTime inicioMes = OffsetDateTime.of(targetAnio, targetMes, 1, 0, 0, 0, 0, ZoneOffset.UTC);
                OffsetDateTime finMes = inicioMes.plusMonths(1).minusNanos(1);

                BigDecimal ingresosMes = movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                                tenantId, TipoMovimientoCaja.INGRESO, inicioMes, finMes);
                if (ingresosMes == null)
                        ingresosMes = BigDecimal.ZERO;

                BigDecimal egresosMes = movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                                tenantId, TipoMovimientoCaja.EGRESO, inicioMes, finMes);
                if (egresosMes == null)
                        egresosMes = BigDecimal.ZERO;

                BigDecimal balanceMes = ingresosMes.subtract(egresosMes);

                List<FlujoCajaMesDTO> flujoCajaAnual = calcularFlujoCajaAnual(targetAnio, tenantId);

                long solicitudesResidentes = usuarioCasaRepository.findByTenantIdAndEstatusAprobacion(
                                tenantId, EstatusAprobacion.PENDIENTE, Pageable.unpaged()).getTotalElements();

                long solicitudesDispositivos = solicitudDispositivoRepository.countByTenantIdAndEstatus(
                                tenantId, EstatusSolicitudDispositivo.SOLICITADO);

                long pagosPendientes = pagoRepository.countByTenantIdAndEstatusPago(
                                tenantId, EstatusPago.PENDIENTE_CONCILIACION);

                long multasPendientes = multaRepository.countByTenantIdAndEstatus(
                                tenantId, EstatusMulta.PENDIENTE_PAGO);

                PendientesAtencionDTO pendientes = new PendientesAtencionDTO(
                                solicitudesResidentes,
                                solicitudesDispositivos,
                                pagosPendientes,
                                multasPendientes);

                BigDecimal consumoMicroM3 = lecturaAguaRepository.sumConsumoM3PorPeriodo(tenantId, targetAnio,
                                targetMes);
                if (consumoMicroM3 == null)
                        consumoMicroM3 = BigDecimal.ZERO;

                BigDecimal macroM3 = macroMedidorLecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(
                                tenantId, targetAnio, targetMes).map(MacroMedidorLecturaEntity::getConsumoTotalM3)
                                .orElse(BigDecimal.ZERO);

                BigDecimal diferenciaM3 = macroM3.subtract(consumoMicroM3);

                return new DashboardAdminDTO(
                                targetAnio,
                                targetMes,
                                totalCasasActivas,
                                alCorrienteCount,
                                morosasCount,
                                porcentajeMorosidad,
                                carteraVencida,
                                ingresosMes,
                                egresosMes,
                                balanceMes,
                                flujoCajaAnual,
                                topDeudores,
                                pendientes,
                                consumoMicroM3,
                                macroM3,
                                diferenciaM3);
        }

        private List<HistorialPagoMesDTO> calcularHistorialPagosAnual(UUID casaId, int anio, String tenantId) {
                List<PagoEntity> pagos = pagoRepository.findByTenantIdAndCasaIdAndEstatusPago(
                                tenantId, casaId, EstatusPago.APROBADO);

                Map<Integer, List<PagoEntity>> pagosPorMes = pagos.stream()
                                .filter(p -> p.getFechaOperacion() != null && p.getFechaOperacion().getYear() == anio)
                                .collect(Collectors.groupingBy(p -> p.getFechaOperacion().getMonthValue()));

                List<HistorialPagoMesDTO> result = new ArrayList<>();
                Locale localeEs = Locale.forLanguageTag("es-MX");

                for (int m = 1; m <= 12; m++) {
                        List<PagoEntity> pagosMes = pagosPorMes.getOrDefault(m, Collections.emptyList());
                        BigDecimal suma = pagosMes.stream()
                                        .map(PagoEntity::getMontoTotal)
                                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                        String nombreMes = Month.of(m).getDisplayName(TextStyle.FULL, localeEs);
                        String nombreCapitalizado = nombreMes.substring(0, 1).toUpperCase() + nombreMes.substring(1);

                        result.add(new HistorialPagoMesDTO(m, nombreCapitalizado, suma, pagosMes.size()));
                }

                return result;
        }

        private List<HistorialConsumoAguaMesDTO> calcularHistorialAgua(UUID casaId, String tenantId) {
                List<LecturaAguaEntity> lecturas = lecturaAguaRepository
                                .findByTenantIdAndCasaIdOrderByPeriodoAnioDescPeriodoMesDesc(tenantId, casaId,
                                                PageRequest.of(0, 12));

                List<LecturaAguaEntity> ordenadas = new ArrayList<>(lecturas);
                Collections.reverse(ordenadas);

                Locale localeEs = Locale.forLanguageTag("es-MX");
                return ordenadas.stream().map(l -> {
                        String nombreMes = Month.of(l.getPeriodoMes()).getDisplayName(TextStyle.SHORT, localeEs);
                        return new HistorialConsumoAguaMesDTO(
                                        l.getPeriodoAnio(),
                                        l.getPeriodoMes(),
                                        nombreMes.toUpperCase(),
                                        l.getConsumoM3() != null ? l.getConsumoM3() : BigDecimal.ZERO,
                                        l.getMontoTotal() != null ? l.getMontoTotal() : BigDecimal.ZERO);
                }).toList();
        }

        private List<FlujoCajaMesDTO> calcularFlujoCajaAnual(int anio, String tenantId) {
                List<FlujoCajaMesDTO> list = new ArrayList<>();
                Locale localeEs = Locale.forLanguageTag("es-MX");

                for (int m = 1; m <= 12; m++) {
                        OffsetDateTime desde = OffsetDateTime.of(anio, m, 1, 0, 0, 0, 0, ZoneOffset.UTC);
                        OffsetDateTime hasta = desde.plusMonths(1).minusNanos(1);

                        BigDecimal ingresos = movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                                        tenantId, TipoMovimientoCaja.INGRESO, desde, hasta);
                        if (ingresos == null)
                                ingresos = BigDecimal.ZERO;

                        BigDecimal egresos = movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                                        tenantId, TipoMovimientoCaja.EGRESO, desde, hasta);
                        if (egresos == null)
                                egresos = BigDecimal.ZERO;

                        String nombreMes = Month.of(m).getDisplayName(TextStyle.FULL, localeEs);
                        String nombreCapitalizado = nombreMes.substring(0, 1).toUpperCase() + nombreMes.substring(1);

                        list.add(new FlujoCajaMesDTO(
                                        m,
                                        nombreCapitalizado,
                                        ingresos,
                                        egresos,
                                        ingresos.subtract(egresos)));
                }

                return list;
        }
}
