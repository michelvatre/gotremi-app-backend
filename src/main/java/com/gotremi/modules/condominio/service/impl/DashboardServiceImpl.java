package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.pdf.dto.TenantBrandingDTO;
import com.gotremi.core.pdf.service.PdfGeneratorService;
import com.gotremi.core.pdf.service.TenantBrandingService;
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
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.Month;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");
    private static final Locale LOCALE_MX = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter PDF_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Set<EstatusAprobacion> ESTATUS_APROBADOS = Set.of(
            EstatusAprobacion.APROBADO_DUENO,
            EstatusAprobacion.APROBADO_ADMIN);

    private static final List<EstatusCargo> ESTATUS_CON_ADEUDO = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO);

    private static final Set<EstatusReserva> ESTATUS_RESERVA_CANCELADOS = Set.of(
            EstatusReserva.CANCELADA,
            EstatusReserva.RECHAZADA);

    private static final BigDecimal UMBRAL_FUGA_PORCENTAJE = new BigDecimal("40.00");
    private static final BigDecimal UMBRAL_ATENCION_PORCENTAJE = new BigDecimal("25.00");
    private static final BigDecimal UMBRAL_FUGA_DELTA_M3 = new BigDecimal("3.00");
    private static final BigDecimal UMBRAL_ATENCION_DELTA_M3 = new BigDecimal("2.00");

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
    private final InventarioDispositivoRepository inventarioDispositivoRepository;
    private final ConstanciaNoAdeudoRepository constanciaNoAdeudoRepository;
    private final DocumentoCondominioRepository documentoCondominioRepository;
    private final PdfGeneratorService pdfGeneratorService;
    private final TenantBrandingService tenantBrandingService;

    @Override
    @Transactional(readOnly = true)
    public DashboardResidenteDTO obtenerDashboardResidente(
            UUID casaId,
            Integer anio,
            String tenantId,
            UUID usuarioId) {
        log.debug("Paso 1/4 - Resolviendo vivienda y validando pertenencia anti-IDOR. casaId={}, anio={}, usuarioId={}",
                casaId, anio, usuarioId);

        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        int targetAnio = validarAnio(anio, hoy.getYear());
        int mesActual = hoy.getMonthValue();

        UUID targetCasaId = resolverCasaResidente(casaId, tenantId, usuarioId);
        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, targetCasaId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        log.debug("Paso 2/4 - Calculando situación financiera y transparencia del condominio.");
        BigDecimal totalAdeudo = nvl(cargoCasaRepository.sumMontoPendientePorCasa(
                tenantId, casa.getId(), ESTATUS_CON_ADEUDO));

        ReglaMorosidadResponseDTO regla = morosidadService != null
                ? morosidadService.obtenerRegla(casa.getId(), tenantId)
                : null;
        int diasGracia = regla != null && regla.diasGracia() != null ? regla.diasGracia() : 10;

        List<CargoCasaEntity> cargosPendientes = cargoCasaRepository.findCargosPendientesPorCasaOrdenados(
                tenantId, casa.getId(), ESTATUS_CON_ADEUDO);
        if (cargosPendientes == null) {
            cargosPendientes = List.of();
        }

        String estatusMorosidad = "AL_CORRIENTE";
        if (totalAdeudo.compareTo(BigDecimal.ZERO) > 0) {
            boolean tieneVencidos = cargosPendientes.stream()
                    .anyMatch(c -> c.getEstatus() == EstatusCargo.VENCIDO
                            || (c.getFechaVencimiento() != null && hoy.isAfter(c.getFechaVencimiento().plusDays(diasGracia))));
            estatusMorosidad = tieneVencidos ? "MOROSO" : "CON_ADEUDO";
        }

        CargoCasaResponseDTO proximoCargo = cargosPendientes.isEmpty()
                ? null
                : CargoCasaResponseDTO.fromEntity(cargosPendientes.get(0));

        TransparenciaFinancieraCondominioDTO transparencia = construirTransparenciaCondominio(
                tenantId, hoy.getYear(), mesActual);

        log.debug("Paso 3/4 - Evaluando historial de agua comparativo y detección inteligente de fuga.");
        List<LecturaAguaEntity> lecturasAprobadas = lecturaAguaRepository
                .findByTenantIdAndCasaIdAndEstatusOrderByPeriodoAnioDescPeriodoMesDesc(
                        tenantId, casa.getId(), EstatusLecturaAgua.APROBADA, PageRequest.of(0, 24));
        if (lecturasAprobadas == null) {
            lecturasAprobadas = List.of();
        }
        List<HistorialConsumoAguaMesDTO> historialAgua = construirHistorialAgua(lecturasAprobadas);
        AlertaFugaCasaDTO alertaFuga = evaluarAlertaFugaCasa(lecturasAprobadas);
        List<ConsumoAguaComparativoMesDTO> aguaComparativo = calcularConsumoAguaComparativoAnual(
                casa.getId(), targetAnio, tenantId);

        log.debug("Paso 4/4 - Consolidando habitantes, dispositivos, calendario comunitario, documentos y constancia.");
        EstadoConstanciaResumenDTO estadoConstancia = construirEstadoConstancia(
                tenantId, casa.getId(), totalAdeudo, hoy);

        List<UsuarioCasaResponseDTO> habitantes = usuarioCasaRepository.findByTenantIdAndCasaId(
                        tenantId, casa.getId(), PageRequest.of(0, 20))
                .map(UsuarioCasaResponseDTO::fromEntity)
                .getContent();

        List<AccesoDispositivoDTO> dispositivos = accesoDispositivoRepository.findByTenantIdAndCasaId(
                        tenantId, casa.getId())
                .stream()
                .map(AccesoDispositivoDTO::fromEntity)
                .toList();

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

        List<HistorialPagoMesDTO> historialPagos = calcularHistorialPagosAnual(casa.getId(), targetAnio, tenantId);

        List<ReservaAmenidadResponseDTO> proximasReservas = reservaAmenidadRepository
                .findByTenantIdAndCasaIdAndFechaEventoGreaterThanEqualOrderByFechaEventoAscHoraInicioAsc(
                        tenantId, casa.getId(), hoy)
                .stream()
                .map(r -> ReservaAmenidadResponseDTO.fromEntity(r, usuarioId, false))
                .toList();

        List<EventoCalendarioAmenidadDTO> calendarioAmenidades = construirCalendarioComunitario(
                tenantId, casa.getId(), hoy);

        List<DocumentoCondominioDTO> documentosRecientes = construirDocumentosRecientes(tenantId);

        log.info("Dashboard Residente generado exitosamente. casaId={}, anio={}, estatus={}",
                casa.getId(), targetAnio, estatusMorosidad);
        return new DashboardResidenteDTO(
                casa.getId(),
                casa.getNumeroIdentificador(),
                targetAnio,
                totalAdeudo,
                nvl(casa.getSaldoAFavor()),
                estatusMorosidad,
                diasGracia,
                proximoCargo,
                transparencia,
                alertaFuga,
                aguaComparativo,
                estadoConstancia,
                habitantes,
                dispositivos,
                ultimosCargos,
                ultimosPagos,
                historialPagos,
                historialAgua,
                proximasReservas,
                calendarioAmenidades,
                documentosRecientes);
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardAdminDTO obtenerDashboardAdmin(Integer anio, Integer mes, String tenantId) {
        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        int targetAnio = validarAnio(anio, hoy.getYear());
        int targetMes = validarMes(mes, hoy.getMonthValue());

        log.debug("Paso 1/4 - Cargando casas residenciales activas y morosidad en lote. anio={}, mes={}, tenantId={}",
                targetAnio, targetMes, tenantId);

        List<CasaEntity> casasActivasRaw = casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA);
        List<CasaEntity> casasResidenciales = casasActivasRaw == null
                ? List.of()
                : casasActivasRaw.stream()
                        .filter(c -> !Boolean.TRUE.equals(c.getEsAreaComun()))
                        .toList();

        long totalCasasActivas = !casasResidenciales.isEmpty()
                ? casasResidenciales.size()
                : casaRepository.countByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA);

        List<UUID> casaIds = casasResidenciales.stream().map(CasaEntity::getId).toList();
        Map<UUID, BigDecimal> adeudoTotalPorCasa = cargarAdeudosBatch(tenantId, casaIds, ESTATUS_CON_ADEUDO);
        Map<UUID, BigDecimal> adeudoVencidoPorCasa = cargarAdeudosBatch(tenantId, casaIds, List.of(EstatusCargo.VENCIDO));

        long morosasCount = 0;
        List<TopDeudorDTO> rankingDeudores = new ArrayList<>();
        for (CasaEntity c : casasResidenciales) {
            BigDecimal adeudoCasa = adeudoTotalPorCasa.getOrDefault(c.getId(), BigDecimal.ZERO);
            if (adeudoCasa.compareTo(BigDecimal.ZERO) > 0) {
                morosasCount++;
                BigDecimal vencidoCasa = adeudoVencidoPorCasa.getOrDefault(c.getId(), BigDecimal.ZERO);
                rankingDeudores.add(new TopDeudorDTO(
                        c.getId(),
                        c.getNumeroIdentificador(),
                        adeudoCasa,
                        vencidoCasa,
                        vencidoCasa.compareTo(BigDecimal.ZERO) > 0 ? 1 : 0));
            }
        }
        rankingDeudores.sort((a, b) -> b.totalAdeudo().compareTo(a.totalAdeudo()));
        List<TopDeudorDTO> topDeudores = rankingDeudores.stream().limit(5).toList();

        long alCorrienteCount = Math.max(0, totalCasasActivas - morosasCount);
        BigDecimal porcentajeMorosidad = totalCasasActivas > 0
                ? BigDecimal.valueOf(morosasCount * 100.0 / totalCasasActivas).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal carteraVencida = nvl(cargoCasaRepository.sumMontoPendientePorTenantAndEstatus(
                tenantId, EstatusCargo.VENCIDO));

        log.debug("Paso 2/4 - Calculando saldo global en caja, flujo anual y egresos por categoría.");
        BigDecimal saldoCajaGlobal = obtenerSaldoCajaGlobal(tenantId);
        BigDecimal saldoBanco = obtenerSaldoPorFondo(tenantId, FondoCaja.BANCO);
        BigDecimal saldoCajaChica = obtenerSaldoPorFondo(tenantId, FondoCaja.CAJA_CHICA);

        OffsetDateTime inicioMes = inicioDelMes(targetAnio, targetMes);
        OffsetDateTime finMes = finDelMes(targetAnio, targetMes);
        BigDecimal ingresosMes = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                tenantId, TipoMovimientoCaja.INGRESO, inicioMes, finMes));
        BigDecimal egresosMes = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                tenantId, TipoMovimientoCaja.EGRESO, inicioMes, finMes));
        BigDecimal balanceMes = ingresosMes.subtract(egresosMes);

        List<FlujoCajaMesDTO> flujoCajaAnual = calcularFlujoCajaAnual(targetAnio, tenantId);
        List<CategoriaEgresoDTO> egresosPorCategoriaMes = calcularEgresosPorCategoria(tenantId, inicioMes, finMes);

        OffsetDateTime inicioAnio = inicioDelMes(targetAnio, 1);
        OffsetDateTime finAnio = finDelMes(targetAnio, 12);
        List<CategoriaEgresoDTO> egresosPorCategoriaAnio = calcularEgresosPorCategoria(tenantId, inicioAnio, finAnio);

        log.debug("Paso 3/4 - Consolidando bandeja de pendientes operativos.");
        PendientesAtencionDTO pendientes = construirPendientesAdmin(tenantId, targetAnio, targetMes);

        log.debug("Paso 4/4 - Evaluando balance hidráulico y semáforo de fuga de macro-medidor.");
        BigDecimal consumoMicroM3 = nvl(lecturaAguaRepository.sumConsumoM3PorPeriodo(tenantId, targetAnio, targetMes));
        BigDecimal macroM3 = macroMedidorLecturaRepository
                .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, targetAnio, targetMes)
                .map(MacroMedidorLecturaEntity::getConsumoTotalM3)
                .orElse(BigDecimal.ZERO);
        BigDecimal diferenciaM3 = macroM3.subtract(consumoMicroM3);
        BigDecimal porcentajeFugaAgua = BigDecimal.ZERO;
        String estatusFugaAgua = "SIN_DATOS";

        if (macroM3.compareTo(BigDecimal.ZERO) > 0) {
            porcentajeFugaAgua = diferenciaM3.multiply(new BigDecimal("100"))
                    .divide(macroM3, 2, RoundingMode.HALF_UP);
            if (porcentajeFugaAgua.compareTo(new BigDecimal("15.00")) > 0) {
                estatusFugaAgua = "CRITICO";
            } else if (porcentajeFugaAgua.compareTo(new BigDecimal("5.00")) >= 0) {
                estatusFugaAgua = "ALERTA";
            } else {
                estatusFugaAgua = "NORMAL";
            }
        }

        List<ConsumoAguaComparativoMesDTO> macroAguaComparativo = calcularConsumoMacroAguaComparativoAnual(
                targetAnio, tenantId);

        log.info("Dashboard Admin generado exitosamente. anio={}, mes={}, saldoCajaGlobal={}, morosidad={}%",
                targetAnio, targetMes, saldoCajaGlobal, porcentajeMorosidad);
        return new DashboardAdminDTO(
                targetAnio,
                targetMes,
                totalCasasActivas,
                alCorrienteCount,
                morosasCount,
                porcentajeMorosidad,
                carteraVencida,
                saldoCajaGlobal,
                saldoBanco,
                saldoCajaChica,
                ingresosMes,
                egresosMes,
                balanceMes,
                flujoCajaAnual,
                egresosPorCategoriaMes,
                egresosPorCategoriaAnio,
                topDeudores,
                pendientes,
                consumoMicroM3,
                macroM3,
                diferenciaM3,
                porcentajeFugaAgua,
                estatusFugaAgua,
                macroAguaComparativo);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generarPdfEstadoCuentaCondominio(Integer anio, Integer mes, String tenantId) {
        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        int targetAnio = validarAnio(anio, hoy.getYear());
        boolean esAnual = (mes == null);
        int targetMes = esAnual ? 1 : validarMes(mes, hoy.getMonthValue());

        log.debug("Paso 1/4 - Preparando reporte financiero del condominio. tenantId={}, anio={}, mes={}",
                tenantId, targetAnio, mes);

        OffsetDateTime desde = esAnual ? inicioDelMes(targetAnio, 1) : inicioDelMes(targetAnio, targetMes);
        OffsetDateTime hasta = esAnual ? finDelMes(targetAnio, 12) : finDelMes(targetAnio, targetMes);

        BigDecimal saldoCajaGlobal = obtenerSaldoCajaGlobal(tenantId);
        BigDecimal saldoBanco = obtenerSaldoPorFondo(tenantId, FondoCaja.BANCO);
        BigDecimal saldoCajaChica = obtenerSaldoPorFondo(tenantId, FondoCaja.CAJA_CHICA);
        BigDecimal ingresosPeriodo = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                tenantId, TipoMovimientoCaja.INGRESO, desde, hasta));
        BigDecimal egresosPeriodo = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                tenantId, TipoMovimientoCaja.EGRESO, desde, hasta));
        BigDecimal balancePeriodo = ingresosPeriodo.subtract(egresosPeriodo);

        log.debug("Paso 2/4 - Calculando cumplimiento financiero por unidad privativa (sin PII).");
        List<CasaEntity> casas = casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA)
                .stream()
                .filter(c -> !Boolean.TRUE.equals(c.getEsAreaComun()))
                .sorted(Comparator.comparing(CasaEntity::getNumeroIdentificador, DashboardServiceImpl::compararNatural))
                .toList();

        List<UUID> casaIds = casas.stream().map(CasaEntity::getId).toList();
        Map<UUID, BigDecimal> adeudoActualPorCasa = cargarAdeudosBatch(tenantId, casaIds, ESTATUS_CON_ADEUDO);
        Map<UUID, BigDecimal> vencidoPorCasa = cargarAdeudosBatch(tenantId, casaIds, List.of(EstatusCargo.VENCIDO));

        List<CargoCasaEntity> cargosPeriodo = esAnual
                ? cargoCasaRepository.findByTenantIdAndPeriodoAnioAndEstatusNot(tenantId, targetAnio, EstatusCargo.CANCELADO)
                : cargoCasaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatusNot(
                        tenantId, targetAnio, targetMes, EstatusCargo.CANCELADO);

        Map<UUID, List<CargoCasaEntity>> cargosPorCasa = (cargosPeriodo == null ? List.<CargoCasaEntity>of() : cargosPeriodo)
                .stream()
                .filter(c -> c.getCasa() != null && c.getCasa().getId() != null)
                .collect(Collectors.groupingBy(c -> c.getCasa().getId()));

        List<Map<String, Object>> unidadesVm = new ArrayList<>();
        BigDecimal totalMtto = BigDecimal.ZERO;
        BigDecimal totalAgua = BigDecimal.ZERO;
        BigDecimal totalOtros = BigDecimal.ZERO;
        BigDecimal totalPagadoGlobal = BigDecimal.ZERO;
        BigDecimal totalAdeudoGlobal = BigDecimal.ZERO;

        for (CasaEntity casa : casas) {
            List<CargoCasaEntity> listaCargos = cargosPorCasa.getOrDefault(casa.getId(), List.of());
            BigDecimal mtto = BigDecimal.ZERO;
            BigDecimal agua = BigDecimal.ZERO;
            BigDecimal otros = BigDecimal.ZERO;

            for (CargoCasaEntity c : listaCargos) {
                BigDecimal pagado = nvl(c.getMontoPagado());
                if (c.getTipoCargo() == TipoCargo.MTTO) {
                    mtto = mtto.add(pagado);
                } else if (c.getTipoCargo() == TipoCargo.AGUA) {
                    agua = agua.add(pagado);
                } else {
                    otros = otros.add(pagado);
                }
            }

            BigDecimal totalCasaPagado = mtto.add(agua).add(otros);
            BigDecimal adeudoVigente = adeudoActualPorCasa.getOrDefault(casa.getId(), BigDecimal.ZERO);
            BigDecimal vencido = vencidoPorCasa.getOrDefault(casa.getId(), BigDecimal.ZERO);

            String estatus = "AL_CORRIENTE";
            if (adeudoVigente.compareTo(BigDecimal.ZERO) > 0) {
                estatus = vencido.compareTo(BigDecimal.ZERO) > 0 ? "MOROSO" : "CON_ADEUDO";
            }

            totalMtto = totalMtto.add(mtto);
            totalAgua = totalAgua.add(agua);
            totalOtros = totalOtros.add(otros);
            totalPagadoGlobal = totalPagadoGlobal.add(totalCasaPagado);
            totalAdeudoGlobal = totalAdeudoGlobal.add(adeudoVigente);

            Map<String, Object> row = new HashMap<>();
            row.put("numeroCasa", casa.getNumeroIdentificador());
            row.put("mttoPagadoFmt", formatearMoneda(mtto));
            row.put("aguaPagadoFmt", formatearMoneda(agua));
            row.put("otrosPagadoFmt", formatearMoneda(otros));
            row.put("totalPagadoFmt", formatearMoneda(totalCasaPagado));
            row.put("adeudoVigenteFmt", formatearMoneda(adeudoVigente));
            row.put("estatus", estatus);
            unidadesVm.add(row);
        }

        log.debug("Paso 3/4 - Construyendo desglose de egresos y flujo del período.");
        List<Map<String, Object>> egresosCatVm = calcularEgresosPorCategoria(tenantId, desde, hasta).stream()
                .map(c -> Map.<String, Object>of(
                        "categoria", c.categoria(),
                        "cantidadMovimientos", c.cantidadMovimientos(),
                        "porcentajeFmt", c.porcentaje() + "%",
                        "montoFmt", formatearMoneda(c.montoTotal())))
                .toList();

        List<Map<String, Object>> flujoMensualVm = List.of();
        List<Map<String, Object>> detalleEgresosMesVm = List.of();

        if (esAnual) {
            flujoMensualVm = calcularFlujoCajaAnual(targetAnio, tenantId).stream()
                    .map(f -> Map.<String, Object>of(
                            "mes", f.nombreMes(),
                            "ingresosFmt", formatearMoneda(f.ingresos()),
                            "egresosFmt", formatearMoneda(f.egresos()),
                            "balanceFmt", formatearMoneda(f.balanceNeto())))
                    .toList();
        } else {
            List<MovimientoCajaCondominioEntity> movs = movimientoCajaRepository
                    .findByTenantIdAndFechaMovimientoBetweenOrderByFechaMovimientoAsc(tenantId, desde, hasta);
            detalleEgresosMesVm = (movs == null ? List.<MovimientoCajaCondominioEntity>of() : movs).stream()
                    .filter(m -> m.getTipoMovimiento() == TipoMovimientoCaja.EGRESO)
                    .filter(m -> !Boolean.TRUE.equals(m.getEsTraspaso()))
                    .map(m -> Map.<String, Object>of(
                            "fecha", m.getFechaMovimiento() != null
                                    ? m.getFechaMovimiento().atZoneSameInstant(ZONA_HORARIA_CONDOMINIO).toLocalDate().format(PDF_DATE_FMT)
                                    : "-",
                            "categoria", m.getCategoria() != null ? m.getCategoria() : "GENERAL",
                            "concepto", m.getConcepto() != null ? m.getConcepto() : "-",
                            "montoFmt", formatearMoneda(nvl(m.getMonto()))))
                    .toList();
        }

        TenantBrandingDTO branding = tenantBrandingService != null
                ? tenantBrandingService.obtenerBranding(tenantId)
                : TenantBrandingDTO.DEFAULT;
        String condoNombre = branding != null && branding.condominioNombre() != null
                ? branding.condominioNombre()
                : "Condominio Residencial";
        String inicial = !condoNombre.isBlank() ? condoNombre.substring(0, 1).toUpperCase(LOCALE_MX) : "C";

        String nombreMes = Month.of(targetMes).getDisplayName(TextStyle.FULL, LOCALE_MX);
        nombreMes = nombreMes.substring(0, 1).toUpperCase(LOCALE_MX) + nombreMes.substring(1);

        Map<String, Object> vars = new HashMap<>();
        vars.put("logoBase64", branding != null ? branding.logoBase64() : null);
        vars.put("condominioNombre", condoNombre);
        vars.put("condominioInicial", inicial);
        vars.put("tituloReporte", esAnual
                ? "ESTADO DE CUENTA ANUAL DEL CONDOMINIO"
                : "ESTADO DE CUENTA MENSUAL DEL CONDOMINIO");
        vars.put("periodoTexto", esAnual ? "Ejercicio " + targetAnio : nombreMes + " " + targetAnio);
        vars.put("fechaEmision", hoy.format(PDF_DATE_FMT));
        vars.put("saldoCajaGlobalFmt", formatearMoneda(saldoCajaGlobal));
        vars.put("saldoBancoFmt", formatearMoneda(saldoBanco));
        vars.put("saldoCajaChicaFmt", formatearMoneda(saldoCajaChica));
        vars.put("ingresosPeriodoFmt", formatearMoneda(ingresosPeriodo));
        vars.put("egresosPeriodoFmt", formatearMoneda(egresosPeriodo));
        vars.put("balancePeriodoFmt", formatearMoneda(balancePeriodo));
        vars.put("unidades", unidadesVm);
        vars.put("totalMttoPagadoFmt", formatearMoneda(totalMtto));
        vars.put("totalAguaPagadoFmt", formatearMoneda(totalAgua));
        vars.put("totalOtrosPagadoFmt", formatearMoneda(totalOtros));
        vars.put("totalPagadoUnidadesFmt", formatearMoneda(totalPagadoGlobal));
        vars.put("totalAdeudoUnidadesFmt", formatearMoneda(totalAdeudoGlobal));
        vars.put("egresosPorCategoria", egresosCatVm);
        vars.put("esAnual", esAnual);
        vars.put("flujoMensual", flujoMensualVm);
        vars.put("detalleEgresosMes", detalleEgresosMesVm);

        byte[] pdf = pdfGeneratorService.generatePdfFromTemplate("pdf/estado_cuenta_condominio", vars);
        log.info("Paso 4/4 - PDF Estado de Cuenta del Condominio generado exitosamente. bytes={}", pdf.length);
        return pdf;
    }

    // ========================================================================
    // HELPERS PRIVADOS
    // ========================================================================

    private UUID resolverCasaResidente(UUID casaId, String tenantId, UUID usuarioId) {
        if (casaId == null) {
            var vinculaciones = usuarioCasaRepository.findByTenantIdAndUsuarioId(
                    tenantId, usuarioId, Pageable.unpaged());
            return vinculaciones.stream()
                    .filter(v -> ESTATUS_APROBADOS.contains(v.getEstatusAprobacion()))
                    .map(v -> v.getCasa().getId())
                    .findFirst()
                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));
        }

        boolean perteneceACasa = usuarioCasaRepository
                .existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                        tenantId, usuarioId, casaId, ESTATUS_APROBADOS);
        if (!perteneceACasa) {
            log.warn("Acceso denegado al dashboard de casa ajena {}. usuarioId={}", casaId, usuarioId);
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
        }
        return casaId;
    }

    private TransparenciaFinancieraCondominioDTO construirTransparenciaCondominio(
            String tenantId,
            int anioActual,
            int mesActual) {
        BigDecimal saldoCajaGlobal = obtenerSaldoCajaGlobal(tenantId);
        BigDecimal saldoBanco = obtenerSaldoPorFondo(tenantId, FondoCaja.BANCO);
        BigDecimal saldoCajaChica = obtenerSaldoPorFondo(tenantId, FondoCaja.CAJA_CHICA);
        OffsetDateTime inicioMes = inicioDelMes(anioActual, mesActual);
        OffsetDateTime finMes = finDelMes(anioActual, mesActual);

        BigDecimal ingresosMes = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                tenantId, TipoMovimientoCaja.INGRESO, inicioMes, finMes));
        BigDecimal egresosMes = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                tenantId, TipoMovimientoCaja.EGRESO, inicioMes, finMes));

        List<FlujoCajaMesDTO> ultimos6Meses = new ArrayList<>();
        YearMonth ym = YearMonth.of(anioActual, mesActual);
        for (int i = 5; i >= 0; i--) {
            YearMonth periodo = ym.minusMonths(i);
            OffsetDateTime desde = inicioDelMes(periodo.getYear(), periodo.getMonthValue());
            OffsetDateTime hasta = finDelMes(periodo.getYear(), periodo.getMonthValue());
            BigDecimal ing = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                    tenantId, TipoMovimientoCaja.INGRESO, desde, hasta));
            BigDecimal egr = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                    tenantId, TipoMovimientoCaja.EGRESO, desde, hasta));
            String nombreMes = capitalizarMes(periodo.getMonthValue());
            ultimos6Meses.add(new FlujoCajaMesDTO(periodo.getMonthValue(), nombreMes, ing, egr, ing.subtract(egr)));
        }

        return new TransparenciaFinancieraCondominioDTO(
                saldoCajaGlobal,
                saldoBanco,
                saldoCajaChica,
                ingresosMes,
                egresosMes,
                ingresosMes.subtract(egresosMes),
                anioActual,
                mesActual,
                ultimos6Meses);
    }

    private List<HistorialConsumoAguaMesDTO> construirHistorialAgua(List<LecturaAguaEntity> lecturasDesc) {
        List<LecturaAguaEntity> ordenadas = lecturasDesc.stream().limit(12).collect(Collectors.toCollection(ArrayList::new));
        Collections.reverse(ordenadas);

        return ordenadas.stream().map(l -> {
            String nombreMes = Month.of(l.getPeriodoMes()).getDisplayName(TextStyle.SHORT, LOCALE_MX).toUpperCase(LOCALE_MX);
            return new HistorialConsumoAguaMesDTO(
                    l.getPeriodoAnio(),
                    l.getPeriodoMes(),
                    nombreMes,
                    nvl(l.getConsumoM3()),
                    nvl(l.getMontoTotal()));
        }).toList();
    }

    private AlertaFugaCasaDTO evaluarAlertaFugaCasa(List<LecturaAguaEntity> lecturasDesc) {
        if (lecturasDesc == null || lecturasDesc.isEmpty()) {
            return new AlertaFugaCasaDTO(
                    false,
                    "SIN_DATOS",
                    BigDecimal.ZERO,
                    null,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    "Aún no cuentas con lecturas aprobadas para evaluar variaciones de consumo.");
        }

        LecturaAguaEntity ultima = lecturasDesc.get(0);
        BigDecimal ultimoConsumo = nvl(ultima.getConsumoM3());
        String periodoEtiqueta = String.format("%02d/%d", ultima.getPeriodoMes(), ultima.getPeriodoAnio());

        List<LecturaAguaEntity> previas = lecturasDesc.stream().skip(1).limit(12).toList();
        if (previas.size() < 2) {
            return new AlertaFugaCasaDTO(
                    false,
                    "NORMAL",
                    ultimoConsumo,
                    periodoEtiqueta,
                    ultimoConsumo,
                    BigDecimal.ZERO,
                    "Historial en construcción; se requieren al menos 3 lecturas aprobadas para detectar anomalías.");
        }

        BigDecimal sumaPrevias = previas.stream()
                .map(l -> nvl(l.getConsumoM3()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal promedioPrevio = sumaPrevias.divide(BigDecimal.valueOf(previas.size()), 2, RoundingMode.HALF_UP);
        BigDecimal diferencia = ultimoConsumo.subtract(promedioPrevio);

        BigDecimal variacionPct;
        if (promedioPrevio.compareTo(BigDecimal.ZERO) > 0) {
            variacionPct = diferencia.multiply(new BigDecimal("100"))
                    .divide(promedioPrevio, 2, RoundingMode.HALF_UP);
        } else {
            variacionPct = diferencia.compareTo(BigDecimal.ZERO) > 0 ? new BigDecimal("100.00") : BigDecimal.ZERO;
        }

        if (variacionPct.compareTo(UMBRAL_FUGA_PORCENTAJE) >= 0 && diferencia.compareTo(UMBRAL_FUGA_DELTA_M3) >= 0) {
            return new AlertaFugaCasaDTO(
                    true,
                    "POSIBLE_FUGA",
                    ultimoConsumo,
                    periodoEtiqueta,
                    promedioPrevio,
                    variacionPct,
                    String.format("Alerta: tu consumo de %s m³ subió %s%% frente a tu promedio previo (%s m³). Revisa sanitarios, cisternas y llaves.",
                            ultimoConsumo, variacionPct, promedioPrevio));
        }

        if (variacionPct.compareTo(UMBRAL_ATENCION_PORCENTAJE) >= 0 && diferencia.compareTo(UMBRAL_ATENCION_DELTA_M3) >= 0) {
            return new AlertaFugaCasaDTO(
                    false,
                    "ATENCION",
                    ultimoConsumo,
                    periodoEtiqueta,
                    promedioPrevio,
                    variacionPct,
                    String.format("Tu consumo (%s m³) incrementó %s%% respecto a tu promedio (%s m³); monitorea tu medidor.",
                            ultimoConsumo, variacionPct, promedioPrevio));
        }

        return new AlertaFugaCasaDTO(
                false,
                "NORMAL",
                ultimoConsumo,
                periodoEtiqueta,
                promedioPrevio,
                variacionPct,
                "Tu consumo hidráulico se mantiene dentro del comportamiento habitual de tu vivienda.");
    }

    private List<ConsumoAguaComparativoMesDTO> calcularConsumoAguaComparativoAnual(
            UUID casaId,
            int anioActual,
            String tenantId) {
        int anioAnterior = anioActual - 1;
        List<LecturaAguaEntity> lecturas = lecturaAguaRepository
                .findByTenantIdAndCasaIdAndEstatusAndPeriodoAnioInOrderByPeriodoAnioAscPeriodoMesAsc(
                        tenantId, casaId, EstatusLecturaAgua.APROBADA, List.of(anioAnterior, anioActual));
        Map<Integer, BigDecimal> m3Anterior = new HashMap<>();
        Map<Integer, BigDecimal> m3Actual = new HashMap<>();
        Map<Integer, BigDecimal> montoActual = new HashMap<>();

        if (lecturas != null) {
            for (LecturaAguaEntity l : lecturas) {
                if (Objects.equals(l.getPeriodoAnio(), anioAnterior)) {
                    m3Anterior.putIfAbsent(l.getPeriodoMes(), nvl(l.getConsumoM3()));
                } else if (Objects.equals(l.getPeriodoAnio(), anioActual)) {
                    m3Actual.putIfAbsent(l.getPeriodoMes(), nvl(l.getConsumoM3()));
                    montoActual.putIfAbsent(l.getPeriodoMes(), nvl(l.getMontoTotal()));
                }
            }
        }
        return construirSerieAguaComparativa(m3Anterior, m3Actual, montoActual);
    }

    private List<ConsumoAguaComparativoMesDTO> calcularConsumoMacroAguaComparativoAnual(
            int anioActual,
            String tenantId) {
        int anioAnterior = anioActual - 1;
        List<MacroMedidorLecturaEntity> macros = macroMedidorLecturaRepository != null
                ? macroMedidorLecturaRepository.findByTenantIdAndPeriodoAnioIn(tenantId, List.of(anioAnterior, anioActual))
                : List.of();
        Map<Integer, BigDecimal> m3Anterior = new HashMap<>();
        Map<Integer, BigDecimal> m3Actual = new HashMap<>();
        Map<Integer, BigDecimal> montoActual = new HashMap<>();

        if (macros != null) {
            for (MacroMedidorLecturaEntity m : macros) {
                if (Objects.equals(m.getPeriodoAnio(), anioAnterior)) {
                    m3Anterior.putIfAbsent(m.getPeriodoMes(), nvl(m.getConsumoTotalM3()));
                } else if (Objects.equals(m.getPeriodoAnio(), anioActual)) {
                    m3Actual.putIfAbsent(m.getPeriodoMes(), nvl(m.getConsumoTotalM3()));
                    montoActual.putIfAbsent(m.getPeriodoMes(), nvl(m.getMontoReciboOficial()));
                }
            }
        }
        return construirSerieAguaComparativa(m3Anterior, m3Actual, montoActual);
    }

    private List<ConsumoAguaComparativoMesDTO> construirSerieAguaComparativa(
            Map<Integer, BigDecimal> m3Anterior,
            Map<Integer, BigDecimal> m3Actual,
            Map<Integer, BigDecimal> montoActual) {
        List<ConsumoAguaComparativoMesDTO> series = new ArrayList<>(12);
        for (int m = 1; m <= 12; m++) {
            String nombreCorto = Month.of(m).getDisplayName(TextStyle.SHORT, LOCALE_MX).toUpperCase(LOCALE_MX);
            series.add(new ConsumoAguaComparativoMesDTO(
                    m,
                    nombreCorto,
                    m3Anterior.getOrDefault(m, BigDecimal.ZERO),
                    m3Actual.getOrDefault(m, BigDecimal.ZERO),
                    montoActual.getOrDefault(m, BigDecimal.ZERO)));
        }
        return series;
    }

    private EstadoConstanciaResumenDTO construirEstadoConstancia(
            String tenantId,
            UUID casaId,
            BigDecimal totalAdeudo,
            LocalDate hoy) {
        Optional<ConstanciaNoAdeudoEntity> vigenteOpt = constanciaNoAdeudoRepository != null
                ? constanciaNoAdeudoRepository.findFirstByTenantIdAndCasaIdAndEstatusAndFechaCorteGreaterThanEqualOrderByFechaEmisionDesc(
                        tenantId, casaId, EstatusConstanciaNoAdeudo.EMITIDA, hoy)
                : Optional.empty();

        boolean tieneAdeudo = totalAdeudo.compareTo(BigDecimal.ZERO) > 0;
        if (vigenteOpt.isPresent()) {
            ConstanciaNoAdeudoEntity c = vigenteOpt.get();
            return new EstadoConstanciaResumenDTO(
                    false,
                    !tieneAdeudo,
                    c.getId(),
                    c.getFolio(),
                    c.getFechaCorte(),
                    tieneAdeudo ? "Presentas adeudo actual; liquida tu saldo para descargar la constancia vigente." : null);
        }

        return new EstadoConstanciaResumenDTO(
                !tieneAdeudo,
                false,
                null,
                null,
                null,
                tieneAdeudo ? "Tu vivienda presenta adeudo pendiente. Liquida tu saldo para solicitar Constancia de No Adeudo." : null);
    }

    private List<EventoCalendarioAmenidadDTO> construirCalendarioComunitario(
            String tenantId,
            UUID miCasaId,
            LocalDate hoy) {
        List<ReservaAmenidadEntity> proximas = reservaAmenidadRepository
                .findByTenantIdAndFechaEventoGreaterThanEqualAndEstatusNotInOrderByFechaEventoAscHoraInicioAsc(
                        tenantId, hoy, ESTATUS_RESERVA_CANCELADOS, PageRequest.of(0, 15));
        if (proximas == null || proximas.isEmpty()) {
            return List.of();
        }
        return proximas.stream()
                .map(r -> new EventoCalendarioAmenidadDTO(
                        r.getId(),
                        r.getAmenidad() != null ? r.getAmenidad().getId() : null,
                        r.getAmenidad() != null ? r.getAmenidad().getNombre() : "Amenidad",
                        r.getFechaEvento(),
                        r.getHoraInicio(),
                        r.getHoraFin(),
                        r.getEstatus() != null ? r.getEstatus().name() : null,
                        r.getCasa() != null && Objects.equals(r.getCasa().getId(), miCasaId)))
                .toList();
    }

    private List<DocumentoCondominioDTO> construirDocumentosRecientes(String tenantId) {
        if (documentoCondominioRepository == null) {
            return List.of();
        }
        List<DocumentoCondominioEntity> docs = documentoCondominioRepository
                .findTop5ByTenantIdAndEsPublicoResidentesTrueOrderByCreatedAtDesc(tenantId);
        if (docs == null || docs.isEmpty()) {
            return List.of();
        }
        return docs.stream()
                .map(d -> DocumentoCondominioDTO.builder()
                        .id(d.getId())
                        .titulo(d.getTitulo())
                        .categoria(d.getCategoria())
                        .descripcion(d.getDescripcion())
                        .archivoUrl(d.getArchivoUrl())
                        .esPublicoResidentes(d.getEsPublicoResidentes())
                        .createdAt(d.getCreatedAt())
                        .updatedAt(d.getUpdatedAt())
                        .build())
                .toList();
    }

    private PendientesAtencionDTO construirPendientesAdmin(String tenantId, int anio, int mes) {
        long solicitudesResidentes = usuarioCasaRepository.findByTenantIdAndEstatusAprobacion(
                tenantId, EstatusAprobacion.PENDIENTE, Pageable.unpaged()).getTotalElements();
        long solicitudesDispositivos = solicitudDispositivoRepository.countByTenantIdAndEstatus(
                tenantId, EstatusSolicitudDispositivo.SOLICITADO);
        long pagosPendientes = pagoRepository.countByTenantIdAndEstatusPago(
                tenantId, EstatusPago.PENDIENTE_CONCILIACION);
        long multasPendientes = multaRepository.countByTenantIdAndEstatus(
                tenantId, EstatusMulta.PENDIENTE_PAGO);
        long reservasPendientes = reservaAmenidadRepository.countByTenantIdAndEstatus(
                tenantId, EstatusReserva.PENDIENTE_APROBACION);
        long constanciasPendientes = constanciaNoAdeudoRepository != null
                ? constanciaNoAdeudoRepository.countByTenantIdAndEstatus(tenantId, EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION)
                : 0L;
        long stockBajo = inventarioDispositivoRepository != null
                ? inventarioDispositivoRepository.findByTenantId(tenantId).stream()
                        .filter(i -> Boolean.TRUE.equals(i.getActivo()) && Boolean.TRUE.equals(i.getControlarStock()))
                        .filter(i -> i.getStockDisponible() <= (i.getStockMinimoAlerta() != null ? i.getStockMinimoAlerta() : 0))
                        .count()
                : 0L;
        long lecturasBorrador = lecturaAguaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                tenantId, anio, mes, EstatusLecturaAgua.BORRADOR);

        return new PendientesAtencionDTO(
                solicitudesResidentes,
                solicitudesDispositivos,
                pagosPendientes,
                multasPendientes,
                reservasPendientes,
                constanciasPendientes,
                stockBajo,
                lecturasBorrador);
    }

    private BigDecimal obtenerSaldoCajaGlobal(String tenantId) {
        BigDecimal totalIngresos = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimiento(
                tenantId, TipoMovimientoCaja.INGRESO));
        BigDecimal totalEgresos = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimiento(
                tenantId, TipoMovimientoCaja.EGRESO));
        return totalIngresos.subtract(totalEgresos);
    }

    private BigDecimal obtenerSaldoPorFondo(String tenantId, FondoCaja fondo) {
        BigDecimal totalIngresos = nvl(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(
                tenantId, fondo, TipoMovimientoCaja.INGRESO));
        BigDecimal totalEgresos = nvl(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(
                tenantId, fondo, TipoMovimientoCaja.EGRESO));
        return totalIngresos.subtract(totalEgresos);
    }

    private List<CategoriaEgresoDTO> calcularEgresosPorCategoria(
            String tenantId,
            OffsetDateTime desde,
            OffsetDateTime hasta) {
        List<Object[]> rows = movimientoCajaRepository.sumPorCategoriaYTipoEnRango(
                tenantId, TipoMovimientoCaja.EGRESO, desde, hasta);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        BigDecimal total = rows.stream()
                .filter(r -> r != null && r.length >= 2 && r[1] instanceof BigDecimal)
                .map(r -> (BigDecimal) r[1])
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<CategoriaEgresoDTO> result = new ArrayList<>();
        for (Object[] row : rows) {
            if (row == null || row.length < 3) {
                continue;
            }
            String cat = row[0] != null ? row[0].toString() : "GENERAL";
            BigDecimal monto = row[1] instanceof BigDecimal b ? b : BigDecimal.ZERO;
            long count = row[2] instanceof Number n ? n.longValue() : 0L;
            BigDecimal pct = total.compareTo(BigDecimal.ZERO) > 0
                    ? monto.multiply(new BigDecimal("100")).divide(total, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            result.add(new CategoriaEgresoDTO(cat, monto, count, pct));
        }
        return result;
    }

    private Map<UUID, BigDecimal> cargarAdeudosBatch(
            String tenantId,
            List<UUID> casaIds,
            List<EstatusCargo> estatuses) {
        if (casaIds == null || casaIds.isEmpty()) {
            return Map.of();
        }
        List<Object[]> rows = cargoCasaRepository.calcularTotalAdeudoPorCasas(tenantId, casaIds, estatuses);
        if (rows == null || rows.isEmpty()) {
            return Map.of();
        }
        Map<UUID, BigDecimal> mapa = new HashMap<>();
        for (Object[] row : rows) {
            if (row != null && row.length >= 2 && row[0] instanceof UUID cid && row[1] instanceof BigDecimal monto) {
                mapa.put(cid, monto);
            }
        }
        return mapa;
    }

    private List<HistorialPagoMesDTO> calcularHistorialPagosAnual(UUID casaId, int anio, String tenantId) {
        List<PagoEntity> pagos = pagoRepository.findByTenantIdAndCasaIdAndEstatusPago(
                tenantId, casaId, EstatusPago.APROBADO);

        Map<Integer, List<PagoEntity>> pagosPorMes = (pagos == null ? List.<PagoEntity>of() : pagos).stream()
                .filter(p -> p.getFechaOperacion() != null
                        && p.getFechaOperacion().atZoneSameInstant(ZONA_HORARIA_CONDOMINIO).getYear() == anio)
                .collect(Collectors.groupingBy(
                        p -> p.getFechaOperacion().atZoneSameInstant(ZONA_HORARIA_CONDOMINIO).getMonthValue()));

        List<HistorialPagoMesDTO> result = new ArrayList<>(12);
        for (int m = 1; m <= 12; m++) {
            List<PagoEntity> pagosMes = pagosPorMes.getOrDefault(m, Collections.emptyList());
            BigDecimal suma = pagosMes.stream()
                    .map(PagoEntity::getMontoTotal)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            result.add(new HistorialPagoMesDTO(m, capitalizarMes(m), suma, pagosMes.size()));
        }
        return result;
    }

    private List<FlujoCajaMesDTO> calcularFlujoCajaAnual(int anio, String tenantId) {
        List<FlujoCajaMesDTO> list = new ArrayList<>(12);
        for (int m = 1; m <= 12; m++) {
            OffsetDateTime desde = inicioDelMes(anio, m);
            OffsetDateTime hasta = finDelMes(anio, m);

            BigDecimal ingresos = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                    tenantId, TipoMovimientoCaja.INGRESO, desde, hasta));
            BigDecimal egresos = nvl(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(
                    tenantId, TipoMovimientoCaja.EGRESO, desde, hasta));

            list.add(new FlujoCajaMesDTO(m, capitalizarMes(m), ingresos, egresos, ingresos.subtract(egresos)));
        }
        return list;
    }

    private OffsetDateTime inicioDelMes(int anio, int mes) {
        return LocalDate.of(anio, mes, 1).atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
    }

    private OffsetDateTime finDelMes(int anio, int mes) {
        return LocalDate.of(anio, mes, 1).plusMonths(1).atStartOfDay(ZONA_HORARIA_CONDOMINIO)
                .toOffsetDateTime().minusNanos(1);
    }

    private int validarAnio(Integer anio, int defaultAnio) {
        if (anio == null) {
            return defaultAnio;
        }
        if (anio < 2020 || anio > 2100) {
            throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                    "El año consultado debe estar entre 2020 y 2100.");
        }
        return anio;
    }

    private int validarMes(Integer mes, int defaultMes) {
        if (mes == null) {
            return defaultMes;
        }
        if (mes < 1 || mes > 12) {
            throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                    "El mes consultado debe estar entre 1 y 12.");
        }
        return mes;
    }

    private static String capitalizarMes(int mes) {
        String nombreMes = Month.of(mes).getDisplayName(TextStyle.FULL, LOCALE_MX);
        return nombreMes.substring(0, 1).toUpperCase(LOCALE_MX) + nombreMes.substring(1);
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static String formatearMoneda(BigDecimal monto) {
        NumberFormat fmt = NumberFormat.getCurrencyInstance(LOCALE_MX);
        return fmt.format(nvl(monto));
    }

    private static int compararNatural(String a, String b) {
        if (a == null && b == null) return 0;
        if (a == null) return -1;
        if (b == null) return 1;
        String numA = a.replaceAll("\\D+", "");
        String numB = b.replaceAll("\\D+", "");
        if (!numA.isEmpty() && !numB.isEmpty()) {
            try {
                int cmp = Integer.compare(Integer.parseInt(numA), Integer.parseInt(numB));
                if (cmp != 0) return cmp;
            } catch (NumberFormatException ignored) {
                // fallback lexicográfico
            }
        }
        return a.compareToIgnoreCase(b);
    }
}
