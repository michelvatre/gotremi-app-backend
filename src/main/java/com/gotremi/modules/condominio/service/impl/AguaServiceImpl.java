package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.BalanceFugaAguaDTO;
import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.LecturaAguaIndividualRequestDTO;
import com.gotremi.modules.condominio.dto.LecturaAguaResponseDTO;
import com.gotremi.modules.condominio.dto.MacroLecturaRequestDTO;
import com.gotremi.modules.condominio.dto.MacroLecturaResponseDTO;
import com.gotremi.modules.condominio.dto.PeriodoAguaResumenDTO;
import com.gotremi.modules.condominio.dto.TarifaAguaDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.LecturaAguaEntity;
import com.gotremi.modules.condominio.entity.MacroMedidorLecturaEntity;
import com.gotremi.modules.condominio.entity.TarifaAguaConfigEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.LecturaAguaRepository;
import com.gotremi.modules.condominio.repository.MacroMedidorLecturaRepository;
import com.gotremi.modules.condominio.repository.TarifaAguaConfigRepository;
import com.gotremi.modules.condominio.service.AguaService;
import com.gotremi.modules.condominio.service.CargoCasaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.gotremi.core.pdf.service.PdfGeneratorService;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.ConsumoHistoricoAguaDTO;
import org.springframework.data.domain.PageRequest;

@Slf4j
@Service
@RequiredArgsConstructor
public class AguaServiceImpl implements AguaService {

    private static final String[] MESES = { "Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov",
            "Dic" };
    private static final String[] MESES_COMPLETOS = { "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio",
            "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre" };

    private static final List<EstatusCargo> ESTATUS_PENDIENTES = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO
    );

    private final TarifaAguaConfigRepository tarifaRepository;
    private final MacroMedidorLecturaRepository macroRepository;
    private final LecturaAguaRepository lecturaRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaService cargoCasaService;
    private final CargoCasaRepository cargoCasaRepository;
    private final PdfGeneratorService pdfGeneratorService;
    private final FileStorageService fileStorageService;

    // ========================================================================
    // TARIFAS DE AGUA
    // ========================================================================

    @Override
    @Transactional
    public TarifaAguaDTO crearTarifa(TarifaAguaDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Creando nueva tarifa de agua para tenant={}", tenantId);

        boolean esActiva = dto.getActivo() == null || Boolean.TRUE.equals(dto.getActivo());

        if (esActiva) {
            tarifaRepository.findByTenantIdAndActivoTrue(tenantId).ifPresent(tarifaPrevia -> {
                tarifaPrevia.setActivo(false);
                tarifaPrevia.setUpdatedBy(usuarioId);
                tarifaRepository.save(tarifaPrevia);
            });
        }

        TarifaAguaConfigEntity entity = TarifaAguaConfigEntity.builder()
                .tenantId(tenantId)
                .nombreTarifa(dto.getNombreTarifa().trim())
                .precioM3Base(dto.getPrecioM3Base())
                .cuotaFijaMantenimiento(
                        dto.getCuotaFijaMantenimiento() != null ? dto.getCuotaFijaMantenimiento() : BigDecimal.ZERO)
                .precioM3Excedente(dto.getPrecioM3Excedente() != null ? dto.getPrecioM3Excedente() : BigDecimal.ZERO)
                .limiteM3Base(dto.getLimiteM3Base() != null ? dto.getLimiteM3Base() : BigDecimal.valueOf(20.00))
                .activo(esActiva)
                .createdBy(usuarioId)
                .updatedBy(usuarioId)
                .build();

        TarifaAguaConfigEntity saved = tarifaRepository.save(entity);
        log.info("Tarifa de agua creada exitosamente. id={}, tenantId={}", saved.getId(), tenantId);

        return toTarifaDTO(saved);
    }

    @Override
    @Transactional
    public TarifaAguaDTO actualizarTarifa(UUID id, TarifaAguaDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Actualizando tarifa de agua. id={}, tenantId={}", id, tenantId);

        TarifaAguaConfigEntity entity = tarifaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_TARIFA_NOT_FOUND));

        boolean esActiva = dto.getActivo() == null || Boolean.TRUE.equals(dto.getActivo());
        if (esActiva && !Boolean.TRUE.equals(entity.getActivo())) {
            tarifaRepository.findByTenantIdAndActivoTrue(tenantId).filter(t -> !t.getId().equals(id)).ifPresent(t -> {
                t.setActivo(false);
                t.setUpdatedBy(usuarioId);
                tarifaRepository.save(t);
            });
        }

        entity.setNombreTarifa(dto.getNombreTarifa().trim());
        entity.setPrecioM3Base(dto.getPrecioM3Base());
        entity.setCuotaFijaMantenimiento(
                dto.getCuotaFijaMantenimiento() != null ? dto.getCuotaFijaMantenimiento() : BigDecimal.ZERO);
        entity.setPrecioM3Excedente(dto.getPrecioM3Excedente() != null ? dto.getPrecioM3Excedente() : BigDecimal.ZERO);
        entity.setLimiteM3Base(dto.getLimiteM3Base() != null ? dto.getLimiteM3Base() : BigDecimal.valueOf(20.00));
        entity.setActivo(esActiva);
        entity.setUpdatedBy(usuarioId);

        TarifaAguaConfigEntity saved = tarifaRepository.save(entity);
        log.info("Tarifa de agua actualizada exitosamente. id={}, tenantId={}", saved.getId(), tenantId);

        return toTarifaDTO(saved);
    }

    @Override
    @Transactional
    public void eliminarTarifa(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Eliminando/desactivando tarifa de agua. id={}, tenantId={}", id, tenantId);

        TarifaAguaConfigEntity entity = tarifaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_TARIFA_NOT_FOUND));

        entity.setActivo(false);
        entity.setUpdatedBy(usuarioId);
        tarifaRepository.save(entity);

        log.info("Tarifa de agua desactivada exitosamente. id={}, tenantId={}", id, tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public TarifaAguaDTO obtenerTarifaActiva(String tenantId) {
        log.debug("Consultando tarifa de agua activa para tenant={}", tenantId);
        TarifaAguaConfigEntity tarifa = tarifaRepository.findByTenantIdAndActivoTrue(tenantId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_TARIFA_NOT_FOUND));
        return toTarifaDTO(tarifa);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TarifaAguaDTO> listarTarifas(String tenantId) {
        log.debug("Listando todas las tarifas para tenant={}", tenantId);
        return tarifaRepository.findByTenantId(tenantId).stream()
                .map(this::toTarifaDTO)
                .toList();
    }

    // ========================================================================
    // MACRO-MEDIDOR CENTRAL
    // ========================================================================

    @Override
    @Transactional
    public MacroLecturaResponseDTO registrarMacroMedidor(MacroLecturaRequestDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Registrando macro-medidor para período {}/{} en tenant={}",
                dto.getPeriodoMes(), dto.getPeriodoAnio(), tenantId);

        if (macroRepository
                .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, dto.getPeriodoAnio(), dto.getPeriodoMes())
                .isPresent()) {
            throw new CondominioException(CondominioErrorCode.ERR_AGUA_MACRO_DUPLICADO);
        }

        if (dto.getLecturaActualM3().compareTo(dto.getLecturaAnteriorM3()) < 0) {
            throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_MENOR);
        }

        BigDecimal consumoTotal = dto.getLecturaActualM3().subtract(dto.getLecturaAnteriorM3());
        BigDecimal costoPromedio = (consumoTotal.compareTo(BigDecimal.ZERO) > 0)
                ? dto.getMontoReciboOficial().divide(consumoTotal, 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal sumaCasas = lecturaRepository.sumConsumoM3PorPeriodo(tenantId, dto.getPeriodoAnio(),
                dto.getPeriodoMes());
        if (sumaCasas == null)
            sumaCasas = BigDecimal.ZERO;
        BigDecimal diferenciaFuga = consumoTotal.subtract(sumaCasas).max(BigDecimal.ZERO);

        MacroMedidorLecturaEntity entity = MacroMedidorLecturaEntity.builder()
                .tenantId(tenantId)
                .periodoAnio(dto.getPeriodoAnio())
                .periodoMes(dto.getPeriodoMes())
                .fechaLectura(dto.getFechaLectura())
                .lecturaAnteriorM3(dto.getLecturaAnteriorM3())
                .lecturaActualM3(dto.getLecturaActualM3())
                .consumoTotalM3(consumoTotal)
                .montoReciboOficial(dto.getMontoReciboOficial())
                .costoPromedioM3(costoPromedio)
                .fotoMacroMedidorUrl(dto.getFotoMacroMedidorUrl())
                .fotoReciboOficialUrl(dto.getFotoReciboOficialUrl())
                .sumaConsumoCasasM3(sumaCasas)
                .diferenciaM3Fuga(diferenciaFuga)
                .createdBy(usuarioId)
                .updatedBy(usuarioId)
                .build();

        MacroMedidorLecturaEntity saved = macroRepository.save(entity);

        // Purgar imágenes de macro-medidor de períodos mayores a 4 meses de antigüedad
        purgarFotosMacroMedidorAntiguas(tenantId, dto.getPeriodoAnio(), dto.getPeriodoMes(), usuarioId);

        // Vincular a lecturas individuales existentes de este período si las hay
        Page<LecturaAguaEntity> lecturasExistentes = lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(
                tenantId, dto.getPeriodoAnio(), dto.getPeriodoMes(), Pageable.unpaged());
        if (lecturasExistentes != null) {
            lecturasExistentes.forEach(lectura -> {
                if (lectura.getMacroLectura() == null) {
                    lectura.setMacroLectura(saved);
                    lecturaRepository.save(lectura);
                }
            });
        }

        log.info("Macro-medidor registrado exitosamente. id={}, consumo={} m3, fuga={} m3",
                saved.getId(), consumoTotal, diferenciaFuga);

        return toMacroDTO(saved);
    }

    @Override
    @Transactional
    public MacroLecturaResponseDTO actualizarMacroMedidor(UUID id, MacroLecturaRequestDTO dto, String tenantId,
            UUID usuarioId) {
        log.debug("Actualizando macro-medidor. id={}, tenantId={}", id, tenantId);

        MacroMedidorLecturaEntity entity = macroRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));

        if (dto.getLecturaActualM3().compareTo(dto.getLecturaAnteriorM3()) < 0) {
            throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_MENOR);
        }

        BigDecimal consumoTotal = dto.getLecturaActualM3().subtract(dto.getLecturaAnteriorM3());
        BigDecimal costoPromedio = (consumoTotal.compareTo(BigDecimal.ZERO) > 0)
                ? dto.getMontoReciboOficial().divide(consumoTotal, 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal sumaCasas = lecturaRepository.sumConsumoM3PorPeriodo(tenantId, entity.getPeriodoAnio(),
                entity.getPeriodoMes());
        if (sumaCasas == null)
            sumaCasas = BigDecimal.ZERO;
        BigDecimal diferenciaFuga = consumoTotal.subtract(sumaCasas).max(BigDecimal.ZERO);

        String userIdStr = usuarioId != null ? usuarioId.toString() : "SYSTEM";

        // Limpiar foto anterior en Storage si fue reemplazada
        if (entity.getFotoMacroMedidorUrl() != null
                && !entity.getFotoMacroMedidorUrl().equals(dto.getFotoMacroMedidorUrl())) {
            log.debug("Eliminando foto previa de macro-medidor de Storage R2 al actualizar.");
            fileStorageService.deleteFileByUrl(entity.getFotoMacroMedidorUrl(), true, tenantId, userIdStr, null);
        }
        if (entity.getFotoReciboOficialUrl() != null && dto.getFotoReciboOficialUrl() != null
                && !entity.getFotoReciboOficialUrl().equals(dto.getFotoReciboOficialUrl())) {
            log.debug("Eliminando foto previa de recibo oficial de Storage R2 al actualizar.");
            fileStorageService.deleteFileByUrl(entity.getFotoReciboOficialUrl(), true, tenantId, userIdStr, null);
        }

        entity.setFechaLectura(dto.getFechaLectura());
        entity.setLecturaAnteriorM3(dto.getLecturaAnteriorM3());
        entity.setLecturaActualM3(dto.getLecturaActualM3());
        entity.setConsumoTotalM3(consumoTotal);
        entity.setMontoReciboOficial(dto.getMontoReciboOficial());
        entity.setCostoPromedioM3(costoPromedio);
        entity.setFotoMacroMedidorUrl(dto.getFotoMacroMedidorUrl());
        entity.setFotoReciboOficialUrl(dto.getFotoReciboOficialUrl());
        entity.setSumaConsumoCasasM3(sumaCasas);
        entity.setDiferenciaM3Fuga(diferenciaFuga);
        entity.setUpdatedBy(usuarioId);

        MacroMedidorLecturaEntity saved = macroRepository.save(entity);
        log.info("Macro-medidor actualizado exitosamente. id={}, consumo={} m3", saved.getId(), consumoTotal);

        return toMacroDTO(saved);
    }

    @Override
    @Transactional
    public void eliminarMacroMedidor(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Buscando macro-medidor a eliminar id={}, tenantId={}", id, tenantId);

        MacroMedidorLecturaEntity entity = macroRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));

        String userIdStr = usuarioId != null ? usuarioId.toString() : "SYSTEM";

        log.debug("Paso 2/3 - Eliminando evidencia fotográfica de Storage R2 para macro-medidor id={}", id);
        if (entity.getFotoMacroMedidorUrl() != null && !entity.getFotoMacroMedidorUrl().isBlank()) {
            fileStorageService.deleteFileByUrl(entity.getFotoMacroMedidorUrl(), true, tenantId, userIdStr, null);
        }
        if (entity.getFotoReciboOficialUrl() != null && !entity.getFotoReciboOficialUrl().isBlank()) {
            fileStorageService.deleteFileByUrl(entity.getFotoReciboOficialUrl(), true, tenantId, userIdStr, null);
        }

        Page<LecturaAguaEntity> lecturas = lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId,
                entity.getPeriodoAnio(), entity.getPeriodoMes(), Pageable.unpaged());
        if (lecturas != null) {
            lecturas.forEach(lectura -> {
                lectura.setMacroLectura(null);
                lecturaRepository.save(lectura);
            });
        }

        macroRepository.delete(entity);
        log.info("Paso 3/3 - Macro-medidor y sus archivos de storage eliminados exitosamente. id={}, tenantId={}", id,
                tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public MacroLecturaResponseDTO obtenerMacroLecturaPeriodo(Integer anio, Integer mes, String tenantId) {
        log.debug("Consultando macro-medidor para período {}/{} en tenant={}", mes, anio, tenantId);
        MacroMedidorLecturaEntity macro = macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));
        return toMacroDTO(macro);
    }

    @Override
    @Transactional(readOnly = true)
    public MacroLecturaResponseDTO obtenerMacroLecturaPorId(UUID id, String tenantId) {
        log.debug("Consultando macro-medidor por id={}", id);
        MacroMedidorLecturaEntity macro = macroRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));
        return toMacroDTO(macro);
    }

    // ========================================================================
    // LECTURAS INDIVIDUALES POR CASA
    // ========================================================================

    @Override
    @Transactional
    public LecturaAguaResponseDTO registrarLecturaIndividual(LecturaAguaIndividualRequestDTO dto, String tenantId,
            UUID usuarioId) {
        log.debug("Paso 1/6 - Validando existencia de casa y duplicidad de lectura. casaId={}, período={}/{}",
                dto.getCasaId(), dto.getPeriodoMes(), dto.getPeriodoAnio());

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (lecturaRepository.findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(
                tenantId, dto.getCasaId(), dto.getPeriodoAnio(), dto.getPeriodoMes()).isPresent()) {
            throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_DUPLICADA);
        }

        if (dto.getLecturaActualM3().compareTo(dto.getLecturaAnteriorM3()) < 0) {
            throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_MENOR);
        }

        BigDecimal consumo = dto.getLecturaActualM3().subtract(dto.getLecturaAnteriorM3());

        log.debug("Paso 2/6 - Obteniendo tarifa activa y calculando monto facturable para {} m3", consumo);
        TarifaAguaConfigEntity tarifa = tarifaRepository.findByTenantIdAndActivoTrue(tenantId)
                .orElseGet(() -> TarifaAguaConfigEntity.builder()
                        .tenantId(tenantId)
                        .nombreTarifa("Tarifa Estándar Default")
                        .precioM3Base(BigDecimal.valueOf(15.00))
                        .cuotaFijaMantenimiento(BigDecimal.ZERO)
                        .precioM3Excedente(BigDecimal.valueOf(25.00))
                        .limiteM3Base(BigDecimal.valueOf(20.00))
                        .activo(true)
                        .build());

        BigDecimal subtotal = calcularSubtotalTarifa(consumo, tarifa);
        BigDecimal cuotaFija = tarifa.getCuotaFijaMantenimiento() != null ? tarifa.getCuotaFijaMantenimiento()
                : BigDecimal.ZERO;
        BigDecimal montoTotal = subtotal.add(cuotaFija).setScale(2, RoundingMode.HALF_UP);

        log.debug("Paso 3/6 - Vinculando macro-medidor si existe para el período.");
        Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(
                tenantId, dto.getPeriodoAnio(), dto.getPeriodoMes());

        LecturaAguaEntity lectura = LecturaAguaEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .macroLectura(macroOpt.orElse(null))
                .tarifa(tarifa.getId() != null ? tarifa : null)
                .periodoAnio(dto.getPeriodoAnio())
                .periodoMes(dto.getPeriodoMes())
                .fechaLectura(dto.getFechaLectura())
                .lecturaAnteriorM3(dto.getLecturaAnteriorM3())
                .lecturaActualM3(dto.getLecturaActualM3())
                .consumoM3(consumo)
                .subtotalConsumo(subtotal.setScale(2, RoundingMode.HALF_UP))
                .cuotaFija(cuotaFija)
                .montoTotal(montoTotal)
                .fotoMedidorUrl(dto.getFotoMedidorUrl())
                .estatus(com.gotremi.modules.condominio.enums.EstatusLecturaAgua.BORRADOR)
                .createdBy(usuarioId)
                .updatedBy(usuarioId)
                .build();

        LecturaAguaEntity savedLectura = lecturaRepository.save(lectura);

        // Purgar fotos de lecturas individuales del tenant anteriores a 4 meses
        purgarFotosLecturasIndividualesAntiguas(tenantId, dto.getPeriodoAnio(), dto.getPeriodoMes(), usuarioId);

        log.debug("Paso 4/5 - Actualizando balance de fugas en macro-medidor si está registrado.");
        actualizarBalanceMacroMedidor(macroOpt, tenantId, dto.getPeriodoAnio(), dto.getPeriodoMes());

        log.info("Paso 5/5 - Lectura de agua capturada en BORRADOR exitosamente. lecturaId={}, montoEstimado={}",
                savedLectura.getId(), montoTotal);

        return toLecturaDTO(savedLectura, null);
    }

    @Override
    @Transactional
    public LecturaAguaResponseDTO actualizarLecturaIndividual(UUID id, LecturaAguaIndividualRequestDTO dto,
            String tenantId, UUID usuarioId) {
        log.debug("Actualizando lectura individual de agua id={}, tenantId={}", id, tenantId);

        LecturaAguaEntity lectura = lecturaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

        if (dto.getLecturaActualM3().compareTo(dto.getLecturaAnteriorM3()) < 0) {
            throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_MENOR);
        }

        Optional<CargoCasaEntity> cargoOpt = cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(
                tenantId, TipoCargo.AGUA, id);

        if (cargoOpt.isPresent()) {
            CargoCasaEntity cargo = cargoOpt.get();
            if (cargo.getMontoPagado() != null && cargo.getMontoPagado().compareTo(BigDecimal.ZERO) > 0) {
                throw new CondominioException(CondominioErrorCode.ERR_AGUA_CARGO_YA_PAGADO);
            }
        }

        BigDecimal consumo = dto.getLecturaActualM3().subtract(dto.getLecturaAnteriorM3());

        TarifaAguaConfigEntity tarifa = lectura.getTarifa() != null
                ? lectura.getTarifa()
                : tarifaRepository.findByTenantIdAndActivoTrue(tenantId).orElse(null);

        BigDecimal subtotal = (tarifa != null)
                ? calcularSubtotalTarifa(consumo, tarifa)
                : consumo.multiply(BigDecimal.valueOf(15.00));
        BigDecimal cuotaFija = (tarifa != null && tarifa.getCuotaFijaMantenimiento() != null)
                ? tarifa.getCuotaFijaMantenimiento()
                : BigDecimal.ZERO;
        BigDecimal montoTotal = subtotal.add(cuotaFija).setScale(2, RoundingMode.HALF_UP);

        String userIdStr = usuarioId != null ? usuarioId.toString() : "SYSTEM";

        // Limpiar foto previa de Storage si se reemplaza
        if (lectura.getFotoMedidorUrl() != null && !lectura.getFotoMedidorUrl().equals(dto.getFotoMedidorUrl())) {
            log.debug("Eliminando foto previa de medidor de Storage R2 al actualizar.");
            fileStorageService.deleteFileByUrl(lectura.getFotoMedidorUrl(), true, tenantId, userIdStr, null);
        }

        lectura.setFechaLectura(dto.getFechaLectura());
        lectura.setLecturaAnteriorM3(dto.getLecturaAnteriorM3());
        lectura.setLecturaActualM3(dto.getLecturaActualM3());
        lectura.setConsumoM3(consumo);
        lectura.setSubtotalConsumo(subtotal.setScale(2, RoundingMode.HALF_UP));
        lectura.setCuotaFija(cuotaFija);
        lectura.setMontoTotal(montoTotal);
        lectura.setFotoMedidorUrl(dto.getFotoMedidorUrl());
        lectura.setUpdatedBy(usuarioId);

        LecturaAguaEntity saved = lecturaRepository.save(lectura);

        UUID cargoId = null;
        if (cargoOpt.isPresent()) {
            CargoCasaEntity cargo = cargoOpt.get();
            String concepto = String.format("Consumo de Agua %02d/%d (%.2f m3)", saved.getPeriodoMes(),
                    saved.getPeriodoAnio(), consumo);
            BigDecimal recargo = cargo.getMontoRecargo() != null ? cargo.getMontoRecargo() : BigDecimal.ZERO;
            BigDecimal descuento = cargo.getMontoDescuento() != null ? cargo.getMontoDescuento() : BigDecimal.ZERO;
            BigDecimal pagado = cargo.getMontoPagado() != null ? cargo.getMontoPagado() : BigDecimal.ZERO;
            BigDecimal nuevoMontoTotal = montoTotal.add(recargo).subtract(descuento).max(BigDecimal.ZERO);
            BigDecimal nuevoPendiente = nuevoMontoTotal.subtract(pagado).max(BigDecimal.ZERO);

            cargo.setConcepto(concepto);
            cargo.setMontoOriginal(montoTotal);
            cargo.setMontoTotal(nuevoMontoTotal);
            cargo.setMontoPendiente(nuevoPendiente);
            cargo.setUpdatedBy(usuarioId);
            cargoCasaRepository.save(cargo);
            cargoCasaRepository.flush();
            actualizarTotalAdeudoCasa(lectura.getCasa());
            cargoId = cargo.getId();
        }

        Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(
                tenantId, saved.getPeriodoAnio(), saved.getPeriodoMes());
        actualizarBalanceMacroMedidor(macroOpt, tenantId, saved.getPeriodoAnio(), saved.getPeriodoMes());

        log.info("Lectura de agua actualizada exitosamente. id={}, nuevoMonto={}", saved.getId(), montoTotal);
        return toLecturaDTO(saved, cargoId);
    }

    @Override
    @Transactional
    public void eliminarLecturaIndividual(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Buscando lectura individual de agua id={}, tenantId={}", id, tenantId);

        LecturaAguaEntity lectura = lecturaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

        Optional<CargoCasaEntity> cargoOpt = cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(
                tenantId, TipoCargo.AGUA, id);

        if (cargoOpt.isPresent()) {
            CargoCasaEntity cargo = cargoOpt.get();
            if (cargo.getMontoPagado() != null && cargo.getMontoPagado().compareTo(BigDecimal.ZERO) > 0) {
                throw new CondominioException(CondominioErrorCode.ERR_AGUA_CARGO_YA_PAGADO);
            }
            cargoCasaRepository.delete(cargo);
            cargoCasaRepository.flush();
            actualizarTotalAdeudoCasa(lectura.getCasa());
        }

        String userIdStr = usuarioId != null ? usuarioId.toString() : "SYSTEM";

        log.debug("Paso 2/3 - Eliminando imagen de medidor en Storage R2 para lectura id={}", id);
        if (lectura.getFotoMedidorUrl() != null && !lectura.getFotoMedidorUrl().isBlank()) {
            fileStorageService.deleteFileByUrl(lectura.getFotoMedidorUrl(), true, tenantId, userIdStr, null);
        }

        Integer anio = lectura.getPeriodoAnio();
        Integer mes = lectura.getPeriodoMes();

        lecturaRepository.delete(lectura);

        Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(
                tenantId, anio, mes);
        actualizarBalanceMacroMedidor(macroOpt, tenantId, anio, mes);

        log.info("Paso 3/3 - Lectura de agua eliminada y foto borrada de Storage exitosamente. id={}, tenantId={}", id,
                tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public LecturaAguaResponseDTO obtenerLecturaPorId(UUID id, String tenantId) {
        log.debug("Consultando lectura individual por id={}", id);
        LecturaAguaEntity lectura = lecturaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

        UUID cargoId = cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(tenantId, TipoCargo.AGUA, id)
                .map(CargoCasaEntity::getId)
                .orElse(null);

        return toLecturaDTO(lectura, cargoId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LecturaAguaResponseDTO> listarLecturasPorCasa(UUID casaId, String tenantId, Pageable pageable) {
        log.debug("Listando lecturas de agua por casa. casaId={}, tenantId={}, page={}",
                casaId, tenantId, pageable.getPageNumber());
        return lecturaRepository.findByTenantIdAndCasaId(tenantId, casaId, pageable)
                .map(l -> toLecturaDTO(l, null));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LecturaAguaResponseDTO> listarLecturasPeriodo(Integer anio, Integer mes, String tenantId,
            Pageable pageable) {
        log.debug("Listando lecturas de agua del período {}/{}. tenantId={}, page={}",
                mes, anio, tenantId, pageable.getPageNumber());
        return lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes, pageable)
                .map(l -> toLecturaDTO(l, null));
    }

    // ========================================================================
    // WORKFLOW DE RESUMEN Y APROBACIÓN POR LOTES
    // ========================================================================

    @Override
    @Transactional(readOnly = true)
    public PeriodoAguaResumenDTO obtenerResumenPeriodo(Integer anio, Integer mes, String tenantId) {
        log.debug("Paso 1/3 - Consultando resumen de lecturas de agua para período {}/{}, tenantId={}", mes, anio,
                tenantId);

        long totalCasas = casaRepository.countByTenantIdAndEstatus(tenantId,
                com.gotremi.modules.condominio.enums.EstatusCasa.ACTIVA);
        long totalCapturadas = lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes);
        long lecturasBorrador = lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                tenantId, anio, mes, com.gotremi.modules.condominio.enums.EstatusLecturaAgua.BORRADOR);
        long lecturasAprobadas = lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                tenantId, anio, mes, com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA);

        long pendientesCaptura = Math.max(0, totalCasas - totalCapturadas);
        BigDecimal porcentajeAvance = totalCasas > 0
                ? BigDecimal.valueOf(totalCapturadas).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(totalCasas), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal consumoTotalCasas = lecturaRepository.sumConsumoM3PorPeriodo(tenantId, anio, mes);
        if (consumoTotalCasas == null)
            consumoTotalCasas = BigDecimal.ZERO;

        BigDecimal montoFacturacionEstimado = lecturaRepository.sumMontoTotalPorPeriodo(tenantId, anio, mes);
        if (montoFacturacionEstimado == null)
            montoFacturacionEstimado = BigDecimal.ZERO;

        log.debug("Paso 2/3 - Consultando macro-medidor central para balance de fugas.");
        Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository
                .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes);
        BigDecimal consumoMacro = macroOpt.map(MacroMedidorLecturaEntity::getConsumoTotalM3).orElse(BigDecimal.ZERO);
        BigDecimal diferenciaFuga = consumoMacro.subtract(consumoTotalCasas).max(BigDecimal.ZERO);
        BigDecimal porcentajeFuga = (consumoMacro.compareTo(BigDecimal.ZERO) > 0)
                ? diferenciaFuga.multiply(BigDecimal.valueOf(100)).divide(consumoMacro, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        String estatusPeriodo;
        if (totalCapturadas == 0) {
            estatusPeriodo = "SIN_CAPTURA";
        } else if (lecturasAprobadas > 0 && lecturasBorrador == 0) {
            estatusPeriodo = "APROBADO_Y_FACTURADO";
        } else if (pendientesCaptura == 0 && lecturasBorrador > 0) {
            estatusPeriodo = "COMPLETO_LISTO_PARA_APROBAR";
        } else {
            estatusPeriodo = "EN_CAPTURA";
        }

        OffsetDateTime fechaAprobacion = null;
        UUID aprobadoPor = null;
        List<LecturaAguaEntity> aprobadas = lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                tenantId, anio, mes, com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA);
        if (!aprobadas.isEmpty()) {
            fechaAprobacion = aprobadas.getFirst().getFechaAprobacion();
            aprobadoPor = aprobadas.getFirst().getAprobadoPor();
        }

        log.info("Paso 3/3 - Resumen de agua {}/{} obtenido. Estatus={}, Capturadas={}/{}, Fuga={}%",
                mes, anio, estatusPeriodo, totalCapturadas, totalCasas, porcentajeFuga);

        return PeriodoAguaResumenDTO.builder()
                .periodoAnio(anio)
                .periodoMes(mes)
                .totalCasasCondominio(totalCasas)
                .totalLecturasCapturadas(totalCapturadas)
                .lecturasEnBorrador(lecturasBorrador)
                .lecturasAprobadas(lecturasAprobadas)
                .casasPendientesCaptura(pendientesCaptura)
                .porcentajeAvanceCaptura(porcentajeAvance)
                .consumoTotalCasasM3(consumoTotalCasas)
                .consumoMacroMedidorM3(consumoMacro)
                .diferenciaFugaM3(diferenciaFuga)
                .porcentajeFuga(porcentajeFuga)
                .montoTotalFacturacionEstimado(montoFacturacionEstimado)
                .estatusPeriodo(estatusPeriodo)
                .fechaAprobacion(fechaAprobacion)
                .aprobadoPor(aprobadoPor)
                .build();
    }

    @Override
    @Transactional
    public com.gotremi.modules.condominio.dto.AprobacionLecturasPeriodoResponseDTO aprobarPeriodoLecturas(
            com.gotremi.modules.condominio.dto.AprobacionLecturasPeriodoRequestDTO dto, String tenantId,
            UUID adminUserId) {

        int anio = dto.periodoAnio();
        int mes = dto.periodoMes();
        log.info("Paso 1/4 - Iniciando proceso de aprobación y facturación masiva de agua. Período={}/{}, Tenant={}",
                mes, anio, tenantId);

        List<LecturaAguaEntity> lecturasBorrador = lecturaRepository
                .findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                        tenantId, anio, mes, com.gotremi.modules.condominio.enums.EstatusLecturaAgua.BORRADOR);

        if (lecturasBorrador.isEmpty()) {
            long aprobadasPrevias = lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                    tenantId, anio, mes, com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA);
            if (aprobadasPrevias > 0) {
                throw new CondominioException(CondominioErrorCode.ERR_AGUA_PERIODO_YA_APROBADO);
            }
            throw new CondominioException(CondominioErrorCode.ERR_AGUA_SIN_LECTURAS);
        }

        if (!Boolean.TRUE.equals(dto.permitirAprobacionParcial())) {
            long totalCasas = casaRepository.countByTenantIdAndEstatus(tenantId,
                    com.gotremi.modules.condominio.enums.EstatusCasa.ACTIVA);
            long totalCapturadas = lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes);
            if (totalCapturadas < totalCasas) {
                log.warn(
                        "Rechazando aprobación: El período tiene {}/{} casas capturadas y no se habilitó aprobación parcial.",
                        totalCapturadas, totalCasas);
                throw new CondominioException(CondominioErrorCode.ERR_AGUA_PERIODO_INCOMPLETO);
            }
        }

        log.debug("Paso 2/4 - Aprobando {} lecturas y generando cuentas por cobrar masivas.", lecturasBorrador.size());
        LocalDate fechaEmision = dto.fechaEmision() != null ? dto.fechaEmision() : LocalDate.now();
        int diasVenc = dto.getDiasParaVencimiento() != null ? dto.getDiasParaVencimiento() : 15;
        LocalDate fechaVencimiento = fechaEmision.plusDays(diasVenc);
        OffsetDateTime now = OffsetDateTime.now();

        BigDecimal montoTotalGlobal = BigDecimal.ZERO;
        BigDecimal m3TotalGlobal = BigDecimal.ZERO;
        int cargosGenerados = 0;

        for (LecturaAguaEntity lectura : lecturasBorrador) {
            lectura.setEstatus(com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA);
            lectura.setFechaAprobacion(now);
            lectura.setAprobadoPor(adminUserId);
            lectura.setUpdatedBy(adminUserId);
            lecturaRepository.save(lectura);

            String concepto = String.format("Consumo de Agua %02d/%d (%.2f m3)", mes, anio, lectura.getConsumoM3());
            CargoCasaRequestDTO cargoDTO = new CargoCasaRequestDTO(
                    lectura.getCasa().getId(),
                    TipoCargo.AGUA,
                    lectura.getId(),
                    concepto,
                    anio,
                    mes,
                    lectura.getMontoTotal(),
                    BigDecimal.ZERO,
                    fechaEmision,
                    fechaVencimiento);

            cargoCasaService.emitirCargoIndividual(cargoDTO, tenantId, adminUserId);
            cargosGenerados++;

            montoTotalGlobal = montoTotalGlobal.add(lectura.getMontoTotal());
            m3TotalGlobal = m3TotalGlobal.add(lectura.getConsumoM3());
        }

        log.debug("Paso 3/4 - Sincronizando balance final con macro-medidor central.");
        Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository
                .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes);
        actualizarBalanceMacroMedidor(macroOpt, tenantId, anio, mes);

        log.info(
                "Paso 4/4 - Período de agua {}/{} aprobado y facturado exitosamente. Lecturas={}, Cargos={}, MontoTotal={}",
                mes, anio, lecturasBorrador.size(), cargosGenerados, montoTotalGlobal);

        return com.gotremi.modules.condominio.dto.AprobacionLecturasPeriodoResponseDTO.builder()
                .periodoAnio(anio)
                .periodoMes(mes)
                .totalLecturasAprobadas(lecturasBorrador.size())
                .totalCargosGenerados(cargosGenerados)
                .montoTotalFacturado(montoTotalGlobal)
                .totalM3Facturados(m3TotalGlobal)
                .fechaAprobacion(now)
                .build();
    }

    // ========================================================================
    // BALANCE DE FUGAS
    // ========================================================================

    @Override
    @Transactional(readOnly = true)
    public BalanceFugaAguaDTO calcularBalanceFugas(Integer anio, Integer mes, String tenantId) {
        log.debug("Calculando balance de fugas de agua. período={}/{}, tenantId={}", mes, anio, tenantId);

        MacroMedidorLecturaEntity macro = macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));

        BigDecimal sumaCasas = lecturaRepository.sumConsumoM3PorPeriodo(tenantId, anio, mes);
        if (sumaCasas == null)
            sumaCasas = BigDecimal.ZERO;

        BigDecimal consumoMacro = macro.getConsumoTotalM3();
        BigDecimal diferenciaFuga = consumoMacro.subtract(sumaCasas).max(BigDecimal.ZERO);

        BigDecimal porcentajeFuga = (consumoMacro.compareTo(BigDecimal.ZERO) > 0)
                ? diferenciaFuga.multiply(BigDecimal.valueOf(100)).divide(consumoMacro, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal costoFuga = diferenciaFuga.multiply(macro.getCostoPromedioM3()).setScale(2, RoundingMode.HALF_UP);

        return BalanceFugaAguaDTO.builder()
                .periodoAnio(anio)
                .periodoMes(mes)
                .consumoMacroM3(consumoMacro)
                .montoReciboOficial(macro.getMontoReciboOficial())
                .sumaConsumoCasasM3(sumaCasas)
                .diferenciaFugaM3(diferenciaFuga)
                .porcentajeFuga(porcentajeFuga)
                .costoEstimadoFuga(costoFuga)
                .build();
    }

    // ========================================================================
    // HELPERS & MAPPERS
    // ========================================================================

    private BigDecimal calcularSubtotalTarifa(BigDecimal consumo, TarifaAguaConfigEntity tarifa) {
        BigDecimal limiteBase = tarifa.getLimiteM3Base() != null ? tarifa.getLimiteM3Base() : BigDecimal.valueOf(20.00);
        BigDecimal precioBase = tarifa.getPrecioM3Base() != null ? tarifa.getPrecioM3Base() : BigDecimal.valueOf(15.00);
        BigDecimal precioExcedente = (tarifa.getPrecioM3Excedente() != null
                && tarifa.getPrecioM3Excedente().compareTo(BigDecimal.ZERO) > 0)
                        ? tarifa.getPrecioM3Excedente()
                        : precioBase;

        if (consumo.compareTo(limiteBase) <= 0) {
            return consumo.multiply(precioBase);
        } else {
            BigDecimal baseMonto = limiteBase.multiply(precioBase);
            BigDecimal excedenteM3 = consumo.subtract(limiteBase);
            BigDecimal excedenteMonto = excedenteM3.multiply(precioExcedente);
            return baseMonto.add(excedenteMonto);
        }
    }

    private void actualizarBalanceMacroMedidor(Optional<MacroMedidorLecturaEntity> macroOpt, String tenantId,
            Integer anio, Integer mes) {
        macroOpt.ifPresent(macro -> {
            BigDecimal nuevaSuma = lecturaRepository.sumConsumoM3PorPeriodo(tenantId, anio, mes);
            if (nuevaSuma != null) {
                macro.setSumaConsumoCasasM3(nuevaSuma);
                macro.setDiferenciaM3Fuga(macro.getConsumoTotalM3().subtract(nuevaSuma).max(BigDecimal.ZERO));
                macroRepository.save(macro);
            }
        });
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

    private TarifaAguaDTO toTarifaDTO(TarifaAguaConfigEntity entity) {
        return TarifaAguaDTO.builder()
                .id(entity.getId())
                .nombreTarifa(entity.getNombreTarifa())
                .precioM3Base(entity.getPrecioM3Base())
                .cuotaFijaMantenimiento(entity.getCuotaFijaMantenimiento())
                .precioM3Excedente(entity.getPrecioM3Excedente())
                .limiteM3Base(entity.getLimiteM3Base())
                .activo(entity.getActivo())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private MacroLecturaResponseDTO toMacroDTO(MacroMedidorLecturaEntity entity) {
        return MacroLecturaResponseDTO.builder()
                .id(entity.getId())
                .periodoAnio(entity.getPeriodoAnio())
                .periodoMes(entity.getPeriodoMes())
                .fechaLectura(entity.getFechaLectura())
                .lecturaAnteriorM3(entity.getLecturaAnteriorM3())
                .lecturaActualM3(entity.getLecturaActualM3())
                .consumoTotalM3(entity.getConsumoTotalM3())
                .montoReciboOficial(entity.getMontoReciboOficial())
                .costoPromedioM3(entity.getCostoPromedioM3())
                .fotoMacroMedidorUrl(entity.getFotoMacroMedidorUrl())
                .fotoReciboOficialUrl(entity.getFotoReciboOficialUrl())
                .sumaConsumoCasasM3(entity.getSumaConsumoCasasM3())
                .diferenciaM3Fuga(entity.getDiferenciaM3Fuga())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private LecturaAguaResponseDTO toLecturaDTO(LecturaAguaEntity entity, UUID cargoId) {
        return LecturaAguaResponseDTO.builder()
                .id(entity.getId())
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroIdentificadorCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .macroLecturaId(entity.getMacroLectura() != null ? entity.getMacroLectura().getId() : null)
                .tarifaId(entity.getTarifa() != null ? entity.getTarifa().getId() : null)
                .periodoAnio(entity.getPeriodoAnio())
                .periodoMes(entity.getPeriodoMes())
                .fechaLectura(entity.getFechaLectura())
                .lecturaAnteriorM3(entity.getLecturaAnteriorM3())
                .lecturaActualM3(entity.getLecturaActualM3())
                .consumoM3(entity.getConsumoM3())
                .subtotalConsumo(entity.getSubtotalConsumo())
                .cuotaFija(entity.getCuotaFija())
                .montoTotal(entity.getMontoTotal())
                .fotoMedidorUrl(entity.getFotoMedidorUrl())
                .estatus(entity.getEstatus())
                .fechaAprobacion(entity.getFechaAprobacion())
                .aprobadoPor(entity.getAprobadoPor())
                .cargoCasaId(cargoId)
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private void purgarFotosMacroMedidorAntiguas(String tenantId, Integer anio, Integer mes, UUID usuarioId) {
        java.time.YearMonth periodoActual = java.time.YearMonth.of(anio, mes);
        java.time.YearMonth periodoLimite = periodoActual.minusMonths(4);
        log.debug(
                "Ejecutando política de retención de 4 meses para macro-medidores. Periodo actual={}/{}, límite={}/{}",
                mes, anio, periodoLimite.getMonthValue(), periodoLimite.getYear());

        List<MacroMedidorLecturaEntity> antiguos = macroRepository.findLecturasAntiguasConFotos(
                tenantId, periodoLimite.getYear(), periodoLimite.getMonthValue());

        if (antiguos.isEmpty()) {
            log.debug("No hay imágenes de macro-medidor pendientes de purgar anteriores a {}/{}",
                    periodoLimite.getMonthValue(), periodoLimite.getYear());
            return;
        }

        String userIdStr = usuarioId != null ? usuarioId.toString() : "SYSTEM";
        for (MacroMedidorLecturaEntity m : antiguos) {
            log.info("Purgando imágenes de macro-medidor de período antiguo {}/{} para tenant={}",
                    m.getPeriodoMes(), m.getPeriodoAnio(), tenantId);

            if (m.getFotoMacroMedidorUrl() != null && !m.getFotoMacroMedidorUrl().isBlank()) {
                fileStorageService.deleteFileByUrl(m.getFotoMacroMedidorUrl(), true, tenantId, userIdStr, null);
                m.setFotoMacroMedidorUrl(null);
            }
            if (m.getFotoReciboOficialUrl() != null && !m.getFotoReciboOficialUrl().isBlank()) {
                fileStorageService.deleteFileByUrl(m.getFotoReciboOficialUrl(), true, tenantId, userIdStr, null);
                m.setFotoReciboOficialUrl(null);
            }
            macroRepository.save(m);
        }
    }

    private void purgarFotosLecturasIndividualesAntiguas(String tenantId, Integer anio, Integer mes, UUID usuarioId) {
        java.time.YearMonth periodoActual = java.time.YearMonth.of(anio, mes);
        java.time.YearMonth periodoLimite = periodoActual.minusMonths(4);
        log.debug(
                "Ejecutando política de retención de 4 meses para lecturas individuales. Periodo actual={}/{}, límite={}/{}",
                mes, anio, periodoLimite.getMonthValue(), periodoLimite.getYear());

        List<LecturaAguaEntity> antiguos = lecturaRepository.findLecturasAntiguasConFotos(
                tenantId, periodoLimite.getYear(), periodoLimite.getMonthValue());

        if (antiguos.isEmpty()) {
            log.debug("No hay fotos de lecturas individuales pendientes de purgar anteriores a {}/{}",
                    periodoLimite.getMonthValue(), periodoLimite.getYear());
            return;
        }

        String userIdStr = usuarioId != null ? usuarioId.toString() : "SYSTEM";
        for (LecturaAguaEntity l : antiguos) {
            log.info("Purgando foto de lectura individual de período antiguo {}/{} casaId={} para tenant={}",
                    l.getPeriodoMes(), l.getPeriodoAnio(), l.getCasa() != null ? l.getCasa().getId() : "N/A", tenantId);

            if (l.getFotoMedidorUrl() != null && !l.getFotoMedidorUrl().isBlank()) {
                fileStorageService.deleteFileByUrl(l.getFotoMedidorUrl(), true, tenantId, userIdStr, null);
                l.setFotoMedidorUrl(null);
            }
            lecturaRepository.save(l);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generarPdfReciboAgua(UUID lecturaId, String tenantId) {
        log.debug("Generando PDF de recibo de agua estilo CEA. lecturaId={}, tenantId={}", lecturaId, tenantId);

        LecturaAguaEntity lectura = lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

        CasaEntity casa = lectura.getCasa();
        TarifaAguaConfigEntity tarifa = lectura.getTarifa() != null
                ? lectura.getTarifa()
                : tarifaRepository.findByTenantIdAndActivoTrue(tenantId).orElse(null);

        Optional<CargoCasaEntity> cargoOpt = cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(
                tenantId, TipoCargo.AGUA, lecturaId);

        java.time.format.DateTimeFormatter dtf = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        String fechaLecturaStr = lectura.getFechaLectura() != null ? lectura.getFechaLectura().format(dtf)
                : LocalDate.now().format(dtf);
        String fechaEmisionStr = lectura.getCreatedAt() != null ? lectura.getCreatedAt().toLocalDate().format(dtf)
                : LocalDate.now().format(dtf);
        String fechaVencimientoStr = cargoOpt.map(c -> c.getFechaVencimiento().format(dtf))
                .orElseGet(() -> lectura.getFechaLectura() != null ? lectura.getFechaLectura().plusDays(15).format(dtf)
                        : LocalDate.now().plusDays(15).format(dtf));

        int mesIdx = Math.max(1, Math.min(12, lectura.getPeriodoMes())) - 1;
        String periodoFacturado = MESES_COMPLETOS[mesIdx] + " " + lectura.getPeriodoAnio();
        String folioRecibo = String.format("AGUA-%d%02d-%s", lectura.getPeriodoAnio(), lectura.getPeriodoMes(),
                casa.getNumeroIdentificador());

        // Tarifas y bloques
        BigDecimal limiteBase = tarifa != null && tarifa.getLimiteM3Base() != null ? tarifa.getLimiteM3Base()
                : BigDecimal.valueOf(20.00);
        BigDecimal precioBase = tarifa != null && tarifa.getPrecioM3Base() != null ? tarifa.getPrecioM3Base()
                : BigDecimal.valueOf(15.00);
        BigDecimal precioExcedente = tarifa != null && tarifa.getPrecioM3Excedente() != null
                && tarifa.getPrecioM3Excedente().compareTo(BigDecimal.ZERO) > 0
                        ? tarifa.getPrecioM3Excedente()
                        : precioBase;
        BigDecimal cuotaFija = lectura.getCuotaFija() != null ? lectura.getCuotaFija() : BigDecimal.ZERO;

        BigDecimal consumoTotal = lectura.getConsumoM3() != null ? lectura.getConsumoM3() : BigDecimal.ZERO;
        BigDecimal consumoBaseM3 = consumoTotal.min(limiteBase);
        BigDecimal importeBase = consumoBaseM3.multiply(precioBase).setScale(2, RoundingMode.HALF_UP);

        BigDecimal consumoExcedenteM3 = consumoTotal.subtract(limiteBase).max(BigDecimal.ZERO);
        BigDecimal importeExcedente = consumoExcedenteM3.multiply(precioExcedente).setScale(2, RoundingMode.HALF_UP);

        // Historial últimos 6 meses para gráfica de barras CEA
        List<LecturaAguaEntity> ultimasLecturas = lecturaRepository
                .findByTenantIdAndCasaIdOrderByPeriodoAnioDescPeriodoMesDesc(
                        tenantId, casa.getId(), PageRequest.of(0, 6));

        List<LecturaAguaEntity> lecturasOrdenadas = new java.util.ArrayList<>(ultimasLecturas);
        java.util.Collections.reverse(lecturasOrdenadas);

        BigDecimal maxConsumo = lecturasOrdenadas.stream()
                .map(LecturaAguaEntity::getConsumoM3)
                .filter(java.util.Objects::nonNull)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.valueOf(1.0));

        if (maxConsumo.compareTo(BigDecimal.ZERO) <= 0) {
            maxConsumo = BigDecimal.valueOf(1.0);
        }

        BigDecimal sumaConsumo = BigDecimal.ZERO;
        List<ConsumoHistoricoAguaDTO> historialBarras = new java.util.ArrayList<>();
        for (LecturaAguaEntity l : lecturasOrdenadas) {
            BigDecimal cM3 = l.getConsumoM3() != null ? l.getConsumoM3() : BigDecimal.ZERO;
            sumaConsumo = sumaConsumo.add(cM3);

            int mIdx = Math.max(1, Math.min(12, l.getPeriodoMes())) - 1;
            int pct = cM3.multiply(BigDecimal.valueOf(100)).divide(maxConsumo, 0, RoundingMode.HALF_UP).intValue();
            int alturaFinal = Math.max(15, Math.min(100, pct));

            historialBarras.add(ConsumoHistoricoAguaDTO.builder()
                    .mesNombre(MESES[mIdx])
                    .periodoAnio(l.getPeriodoAnio())
                    .periodoMes(l.getPeriodoMes())
                    .consumoM3(cM3)
                    .alturaPorcentaje(alturaFinal)
                    .build());
        }

        BigDecimal consumoPromedio = lecturasOrdenadas.isEmpty() ? BigDecimal.ZERO
                : sumaConsumo.divide(BigDecimal.valueOf(lecturasOrdenadas.size()), 1, RoundingMode.HALF_UP);

        String cargoEstatus = cargoOpt.map(c -> c.getEstatus().name()).orElse("PENDIENTE");

        java.util.Map<String, Object> vars = new java.util.HashMap<>();
        vars.put("condominioNombre", "Condominio Residencial");
        vars.put("folioRecibo", folioRecibo);
        vars.put("casaNumero", "Casa " + casa.getNumeroIdentificador());
        vars.put("calle", casa.getCalleManzana() != null ? casa.getCalleManzana() : "Principal");
        vars.put("numeroMedidor", casa.getNumeroMedidorAgua() != null ? casa.getNumeroMedidorAgua()
                : "MED-" + casa.getNumeroIdentificador());
        vars.put("periodoFacturado", periodoFacturado);
        vars.put("fechaLectura", fechaLecturaStr);
        vars.put("fechaEmision", fechaEmisionStr);
        vars.put("fechaVencimiento", fechaVencimientoStr);
        vars.put("diasPeriodo", 30);
        vars.put("lecturaAnterior", lectura.getLecturaAnteriorM3());
        vars.put("lecturaActual", lectura.getLecturaActualM3());
        vars.put("consumoM3", consumoTotal);
        vars.put("consumoPromedio", consumoPromedio);
        vars.put("historialConsumo", historialBarras);
        vars.put("limiteBase", limiteBase);
        vars.put("precioBase", precioBase);
        vars.put("consumoBaseM3", consumoBaseM3);
        vars.put("importeBase", importeBase);
        vars.put("precioExcedente", precioExcedente);
        vars.put("consumoExcedenteM3", consumoExcedenteM3);
        vars.put("importeExcedente", importeExcedente);
        vars.put("cuotaFija", cuotaFija);
        vars.put("subtotalConsumo", lectura.getSubtotalConsumo());
        vars.put("montoTotal", lectura.getMontoTotal());
        vars.put("cargoEstatus", cargoEstatus);
        vars.put("codigoBarras", "*" + folioRecibo.replace(" ", "") + "*");

        return pdfGeneratorService.generatePdfFromTemplate("pdf/recibo_agua_cea", vars);
    }
}
