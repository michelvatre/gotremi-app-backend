package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.BalanceFugaAguaDTO;
import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.HojaCapturaAguaItemDTO;
import com.gotremi.modules.condominio.dto.LecturaAguaIndividualRequestDTO;
import com.gotremi.modules.condominio.dto.LecturaAguaResponseDTO;
import com.gotremi.modules.condominio.dto.MacroLecturaAnteriorDTO;
import com.gotremi.modules.condominio.dto.MacroLecturaRequestDTO;
import com.gotremi.modules.condominio.dto.MacroLecturaResponseDTO;
import com.gotremi.modules.condominio.dto.PeriodoAguaResumenDTO;
import com.gotremi.modules.condominio.dto.RecalculoBorradoresAguaRequestDTO;
import com.gotremi.modules.condominio.dto.RecalculoBorradoresAguaResponseDTO;
import com.gotremi.modules.condominio.dto.TarifaAguaDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.LecturaAguaEntity;
import com.gotremi.modules.condominio.entity.MacroMedidorLecturaEntity;
import com.gotremi.modules.condominio.entity.TarifaAguaConfigEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusLecturaAgua;
import com.gotremi.modules.condominio.enums.ModoCalculoTarifaAgua;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.LecturaAguaRepository;
import com.gotremi.modules.condominio.repository.MacroMedidorLecturaRepository;
import com.gotremi.modules.condominio.repository.TarifaAguaConfigRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.AguaService;
import com.gotremi.modules.condominio.service.CargoCasaService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.gotremi.core.pdf.dto.TenantBrandingDTO;
import com.gotremi.core.pdf.service.PdfGeneratorService;
import com.gotremi.core.pdf.service.TenantBrandingService;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.core.storage.service.FileStorageService;
import org.springframework.data.domain.PageRequest;

@Slf4j
@Service
@RequiredArgsConstructor
public class AguaServiceImpl implements AguaService {

        private static final String[] MESES = { "Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct",
                        "Nov",
                        "Dic" };
        private static final String[] MESES_COMPLETOS = { "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
                        "Julio",
                        "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre" };

        private static final List<EstatusCargo> ESTATUS_PENDIENTES = List.of(
                        EstatusCargo.PENDIENTE,
                        EstatusCargo.PAGADO_PARCIAL,
                        EstatusCargo.VENCIDO);

        private final TarifaAguaConfigRepository tarifaRepository;
        private final MacroMedidorLecturaRepository macroRepository;
        private final LecturaAguaRepository lecturaRepository;
        private final CasaRepository casaRepository;
        private final CargoCasaService cargoCasaService;
        private final CargoCasaRepository cargoCasaRepository;
        private final UsuarioCasaRepository usuarioCasaRepository;
        private final PdfGeneratorService pdfGeneratorService;
        private final TenantBrandingService tenantBrandingService;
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
                                                dto.getCuotaFijaMantenimiento() != null
                                                                ? dto.getCuotaFijaMantenimiento()
                                                                : BigDecimal.ZERO)
                                .cuotaAlcantarillado(
                                                dto.getCuotaAlcantarillado() != null ? dto.getCuotaAlcantarillado()
                                                                : BigDecimal.ZERO)
                                .cuotaSaneamiento(
                                                dto.getCuotaSaneamiento() != null ? dto.getCuotaSaneamiento()
                                                                : BigDecimal.ZERO)
                                .modoCalculo(
                                                dto.getModoCalculo() != null ? dto.getModoCalculo()
                                                                : ModoCalculoTarifaAgua.ESCALONADO)
                                .precioM3Excedente(dto.getPrecioM3Excedente() != null ? dto.getPrecioM3Excedente()
                                                : BigDecimal.ZERO)
                                .limiteM3Base(dto.getLimiteM3Base() != null ? dto.getLimiteM3Base()
                                                : BigDecimal.valueOf(20.00))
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
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_TARIFA_NOT_FOUND));

                boolean esActiva = dto.getActivo() == null || Boolean.TRUE.equals(dto.getActivo());
                if (esActiva && !Boolean.TRUE.equals(entity.getActivo())) {
                        tarifaRepository.findByTenantIdAndActivoTrue(tenantId).filter(t -> !t.getId().equals(id))
                                        .ifPresent(t -> {
                                                t.setActivo(false);
                                                t.setUpdatedBy(usuarioId);
                                                tarifaRepository.save(t);
                                        });
                }

                entity.setNombreTarifa(dto.getNombreTarifa().trim());
                entity.setPrecioM3Base(dto.getPrecioM3Base());
                entity.setCuotaFijaMantenimiento(
                                dto.getCuotaFijaMantenimiento() != null ? dto.getCuotaFijaMantenimiento()
                                                : BigDecimal.ZERO);
                entity.setCuotaAlcantarillado(
                                dto.getCuotaAlcantarillado() != null ? dto.getCuotaAlcantarillado() : BigDecimal.ZERO);
                entity.setCuotaSaneamiento(
                                dto.getCuotaSaneamiento() != null ? dto.getCuotaSaneamiento() : BigDecimal.ZERO);
                entity.setModoCalculo(
                                dto.getModoCalculo() != null ? dto.getModoCalculo() : ModoCalculoTarifaAgua.ESCALONADO);
                entity.setPrecioM3Excedente(
                                dto.getPrecioM3Excedente() != null ? dto.getPrecioM3Excedente() : BigDecimal.ZERO);
                entity.setLimiteM3Base(
                                dto.getLimiteM3Base() != null ? dto.getLimiteM3Base() : BigDecimal.valueOf(20.00));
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
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_TARIFA_NOT_FOUND));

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
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_TARIFA_NOT_FOUND));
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
        public MacroLecturaResponseDTO registrarMacroMedidor(MacroLecturaRequestDTO dto, String tenantId,
                        UUID usuarioId) {
                log.debug("Registrando macro-medidor para período {}/{} en tenant={}",
                                dto.getPeriodoMes(), dto.getPeriodoAnio(), tenantId);

                if (macroRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, dto.getPeriodoAnio(),
                                                dto.getPeriodoMes())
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

                // Vincular a lecturas individuales existentes de este período si las hay
                Page<LecturaAguaEntity> lecturasExistentes = lecturaRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(
                                                tenantId, dto.getPeriodoAnio(), dto.getPeriodoMes(),
                                                Pageable.unpaged());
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
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));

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
                        fileStorageService.deleteFileByUrl(entity.getFotoMacroMedidorUrl(), true, tenantId, userIdStr,
                                        null);
                }
                if (entity.getFotoReciboOficialUrl() != null && dto.getFotoReciboOficialUrl() != null
                                && !entity.getFotoReciboOficialUrl().equals(dto.getFotoReciboOficialUrl())) {
                        log.debug("Eliminando foto previa de recibo oficial de Storage R2 al actualizar.");
                        fileStorageService.deleteFileByUrl(entity.getFotoReciboOficialUrl(), true, tenantId, userIdStr,
                                        null);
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
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));

                String userIdStr = usuarioId != null ? usuarioId.toString() : "SYSTEM";

                log.debug("Paso 2/3 - Eliminando evidencia fotográfica de Storage R2 para macro-medidor id={}", id);
                if (entity.getFotoMacroMedidorUrl() != null && !entity.getFotoMacroMedidorUrl().isBlank()) {
                        fileStorageService.deleteFileByUrl(entity.getFotoMacroMedidorUrl(), true, tenantId, userIdStr,
                                        null);
                }
                if (entity.getFotoReciboOficialUrl() != null && !entity.getFotoReciboOficialUrl().isBlank()) {
                        fileStorageService.deleteFileByUrl(entity.getFotoReciboOficialUrl(), true, tenantId, userIdStr,
                                        null);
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
                log.info("Paso 3/3 - Macro-medidor y sus archivos de storage eliminados exitosamente. id={}, tenantId={}",
                                id,
                                tenantId);
        }

        @Override
        @Transactional(readOnly = true)
        public MacroLecturaResponseDTO obtenerMacroLecturaPeriodo(Integer anio, Integer mes, String tenantId) {
                log.debug("Consultando macro-medidor para período {}/{} en tenant={}", mes, anio, tenantId);
                MacroMedidorLecturaEntity macro = macroRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes)
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));
                return toMacroDTO(macro);
        }

        @Override
        @Transactional(readOnly = true)
        public MacroLecturaResponseDTO obtenerMacroLecturaPorId(UUID id, String tenantId) {
                log.debug("Consultando macro-medidor por id={}", id);
                MacroMedidorLecturaEntity macro = macroRepository.findByTenantIdAndId(tenantId, id)
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));
                return toMacroDTO(macro);
        }

        @Override
        @Transactional(readOnly = true)
        public MacroLecturaAnteriorDTO obtenerMacroLecturaAnterior(Integer anio, Integer mes, String tenantId) {
                log.debug("Paso 1/2 - Consultando última lectura de macro-medidor anterior a {}/{} en tenant={}",
                                mes, anio, tenantId);
                List<MacroMedidorLecturaEntity> anteriores = macroRepository.findAnterioresAlPeriodo(
                                tenantId, anio, mes, PageRequest.of(0, 1));

                if (anteriores == null || anteriores.isEmpty()) {
                        log.info("Paso 2/2 - No existe lectura previa de macro-medidor anterior a {}/{}", mes, anio);
                        return MacroLecturaAnteriorDTO.builder()
                                        .existeAnterior(false)
                                        .build();
                }

                MacroMedidorLecturaEntity previa = anteriores.getFirst();
                String periodo = String.format("%d-%02d", previa.getPeriodoAnio(), previa.getPeriodoMes());
                log.info("Paso 2/2 - Lectura previa de macro-medidor localizada. periodo={}, lecturaActual={}",
                                periodo, previa.getLecturaActualM3());

                return MacroLecturaAnteriorDTO.builder()
                                .existeAnterior(true)
                                .lecturaAnteriorSugeridaM3(previa.getLecturaActualM3())
                                .periodoAnterior(periodo)
                                .fechaLecturaAnterior(previa.getFechaLectura())
                                .build();
        }

        // ========================================================================
        // LECTURAS INDIVIDUALES POR CASA
        // ========================================================================

        @Override
        @Transactional(readOnly = true)
        public List<HojaCapturaAguaItemDTO> obtenerHojaCapturaPeriodo(Integer anio, Integer mes, String tenantId) {
                log.debug("Paso 1/3 - Cargando unidades activas (incluyendo áreas comunes) para hoja de captura {}/{}, tenant={}",
                                mes, anio, tenantId);

                List<CasaEntity> casasActivas = casaRepository
                                .findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA, Pageable.unpaged())
                                .getContent()
                                .stream()
                                .sorted(Comparator.comparing(CasaEntity::getNumeroIdentificador,
                                                String.CASE_INSENSITIVE_ORDER))
                                .toList();

                log.debug("Paso 2/3 - Consultando lecturas del período y lecturas históricas previas en batch.");
                Map<UUID, LecturaAguaEntity> actualesPorCasa = new HashMap<>();
                List<LecturaAguaEntity> lecturasActuales = lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(
                                tenantId, anio, mes);
                if (lecturasActuales != null) {
                        for (LecturaAguaEntity l : lecturasActuales) {
                                if (l.getCasa() != null && l.getCasa().getId() != null) {
                                        actualesPorCasa.putIfAbsent(l.getCasa().getId(), l);
                                }
                        }
                }

                Map<UUID, LecturaAguaEntity> ultimaAnteriorPorCasa = new HashMap<>();
                List<LecturaAguaEntity> lecturasPrevias = lecturaRepository.findLecturasAnterioresAlPeriodo(
                                tenantId, anio, mes);
                if (lecturasPrevias != null) {
                        for (LecturaAguaEntity l : lecturasPrevias) {
                                if (l.getCasa() != null && l.getCasa().getId() != null) {
                                        ultimaAnteriorPorCasa.putIfAbsent(l.getCasa().getId(), l);
                                }
                        }
                }

                List<HojaCapturaAguaItemDTO> hoja = new ArrayList<>(casasActivas.size());
                for (CasaEntity casa : casasActivas) {
                        LecturaAguaEntity actual = actualesPorCasa.get(casa.getId());
                        LecturaAguaEntity previa = ultimaAnteriorPorCasa.get(casa.getId());

                        hoja.add(HojaCapturaAguaItemDTO.builder()
                                        .casaId(casa.getId())
                                        .numeroIdentificador(casa.getNumeroIdentificador())
                                        .calleManzana(casa.getCalleManzana())
                                        .numeroMedidorAgua(casa.getNumeroMedidorAgua())
                                        .esAreaComun(Boolean.TRUE.equals(casa.getEsAreaComun()))
                                        .lecturaAnteriorSugeridaM3(previa != null ? previa.getLecturaActualM3() : null)
                                        .periodoLecturaAnterior(previa != null
                                                        ? String.format("%d-%02d", previa.getPeriodoAnio(),
                                                                        previa.getPeriodoMes())
                                                        : null)
                                        .esPrimeraLectura(previa == null)
                                        .yaCapturadaEnPeriodo(actual != null)
                                        .lecturaId(actual != null ? actual.getId() : null)
                                        .fechaLectura(actual != null ? actual.getFechaLectura() : null)
                                        .lecturaAnteriorM3(actual != null ? actual.getLecturaAnteriorM3() : null)
                                        .lecturaActualM3(actual != null ? actual.getLecturaActualM3() : null)
                                        .consumoM3(actual != null ? actual.getConsumoM3() : null)
                                        .montoTotal(actual != null ? actual.getMontoTotal() : null)
                                        .estatus(actual != null ? actual.getEstatus() : null)
                                        .fotoMedidorUrl(actual != null ? actual.getFotoMedidorUrl() : null)
                                        .build());
                }

                log.info("Paso 3/3 - Hoja de captura {}/{} construida exitosamente. unidades={}, yaCapturadas={}",
                                mes, anio, hoja.size(), actualesPorCasa.size());
                return hoja;
        }

        @Override
        @Transactional
        public LecturaAguaResponseDTO registrarLecturaIndividual(LecturaAguaIndividualRequestDTO dto, String tenantId,
                        UUID usuarioId) {
                log.debug("Paso 1/6 - Validando existencia de casa, duplicidad y lectura anterior. casaId={}, período={}/{}",
                                dto.getCasaId(), dto.getPeriodoMes(), dto.getPeriodoAnio());

                CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

                if (lecturaRepository.findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(
                                tenantId, dto.getCasaId(), dto.getPeriodoAnio(), dto.getPeriodoMes()).isPresent()) {
                        throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_DUPLICADA);
                }

                BigDecimal lecturaAnteriorEfectiva = dto.getLecturaAnteriorM3();
                if (lecturaAnteriorEfectiva == null) {
                        List<LecturaAguaEntity> previas = lecturaRepository.findLecturasAnterioresDeCasa(
                                        tenantId, dto.getCasaId(), dto.getPeriodoAnio(), dto.getPeriodoMes(),
                                        PageRequest.of(0, 1));
                        if (previas == null || previas.isEmpty()) {
                                log.warn("Falta lecturaAnteriorM3 en primera captura de vivienda casaId={}",
                                                dto.getCasaId());
                                throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                                                "Es la primera lectura de la unidad: debe capturar la lectura anterior en m3.");
                        }
                        lecturaAnteriorEfectiva = previas.getFirst().getLecturaActualM3();
                        log.debug("Lectura anterior resuelta automáticamente desde historial previo: {}",
                                        lecturaAnteriorEfectiva);
                }

                if (dto.getLecturaActualM3().compareTo(lecturaAnteriorEfectiva) < 0) {
                        throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_MENOR);
                }

                BigDecimal consumo = dto.getLecturaActualM3().subtract(lecturaAnteriorEfectiva);

                log.debug("Paso 2/6 - Obteniendo tarifa activa y calculando monto facturable para {} m3", consumo);
                TarifaAguaConfigEntity tarifa = tarifaRepository.findByTenantIdAndActivoTrue(tenantId)
                                .orElseGet(this::crearTarifaFallbackDefault);

                log.debug("Paso 3/6 - Vinculando macro-medidor si existe para el período.");
                Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(
                                                tenantId, dto.getPeriodoAnio(), dto.getPeriodoMes());

                LecturaAguaEntity lectura = LecturaAguaEntity.builder()
                                .tenantId(tenantId)
                                .casa(casa)
                                .macroLectura(macroOpt.orElse(null))
                                .tarifa(tarifa.getId() != null ? tarifa : null)
                                .periodoAnio(dto.getPeriodoAnio())
                                .periodoMes(dto.getPeriodoMes())
                                .fechaLectura(dto.getFechaLectura())
                                .lecturaAnteriorM3(lecturaAnteriorEfectiva)
                                .lecturaActualM3(dto.getLecturaActualM3())
                                .consumoM3(consumo)
                                .fotoMedidorUrl(dto.getFotoMedidorUrl())
                                .estatus(EstatusLecturaAgua.BORRADOR)
                                .createdBy(usuarioId)
                                .updatedBy(usuarioId)
                                .build();

                aplicarCalculoTarifaALectura(lectura, consumo, tarifa);
                BigDecimal montoTotal = lectura.getMontoTotal();

                LecturaAguaEntity savedLectura = lecturaRepository.save(lectura);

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
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

                if (lectura.getCasa() != null
                                && Boolean.TRUE.equals(lectura.getCasa().getEsAreaComun())
                                && lectura.getEstatus() == EstatusLecturaAgua.APROBADA) {
                        throw new CondominioException(CondominioErrorCode.ERR_AGUA_CARGO_YA_PAGADO,
                                        "No se puede modificar una lectura aprobada de área común (consumo ya absorbido por el condominio).");
                }
                if (Boolean.TRUE.equals(lectura.getEsHistorico())
                                && lectura.getEstatus() == EstatusLecturaAgua.APROBADA) {
                        throw new CondominioException(CondominioErrorCode.ERR_AGUA_CARGO_YA_PAGADO,
                                        "No se puede modificar una lectura histórica aprobada.");
                }

                BigDecimal lecturaAnteriorEfectiva = dto.getLecturaAnteriorM3() != null
                                ? dto.getLecturaAnteriorM3()
                                : lectura.getLecturaAnteriorM3();

                if (dto.getLecturaActualM3().compareTo(lecturaAnteriorEfectiva) < 0) {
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

                BigDecimal consumo = dto.getLecturaActualM3().subtract(lecturaAnteriorEfectiva);

                TarifaAguaConfigEntity tarifa = lectura.getTarifa() != null
                                ? lectura.getTarifa()
                                : tarifaRepository.findByTenantIdAndActivoTrue(tenantId)
                                                .orElseGet(this::crearTarifaFallbackDefault);

                String userIdStr = usuarioId != null ? usuarioId.toString() : "SYSTEM";

                // Limpiar foto previa de Storage si se reemplaza
                if (lectura.getFotoMedidorUrl() != null
                                && !lectura.getFotoMedidorUrl().equals(dto.getFotoMedidorUrl())) {
                        log.debug("Eliminando foto previa de medidor de Storage R2 al actualizar.");
                        fileStorageService.deleteFileByUrl(lectura.getFotoMedidorUrl(), true, tenantId, userIdStr,
                                        null);
                }

                lectura.setFechaLectura(dto.getFechaLectura());
                lectura.setLecturaAnteriorM3(lecturaAnteriorEfectiva);
                lectura.setLecturaActualM3(dto.getLecturaActualM3());
                lectura.setConsumoM3(consumo);
                lectura.setFotoMedidorUrl(dto.getFotoMedidorUrl());
                lectura.setUpdatedBy(usuarioId);
                aplicarCalculoTarifaALectura(lectura, consumo, tarifa);
                BigDecimal montoTotal = lectura.getMontoTotal();

                LecturaAguaEntity saved = lecturaRepository.save(lectura);

                if (cargoOpt.isPresent()) {
                        CargoCasaEntity cargo = cargoOpt.get();
                        String concepto = String.format("Consumo de Agua %02d/%d (%.2f m3)", saved.getPeriodoMes(),
                                        saved.getPeriodoAnio(), consumo);
                        BigDecimal recargo = cargo.getMontoRecargo() != null ? cargo.getMontoRecargo()
                                        : BigDecimal.ZERO;
                        BigDecimal descuento = cargo.getMontoDescuento() != null ? cargo.getMontoDescuento()
                                        : BigDecimal.ZERO;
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
                }

                Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(
                                                tenantId, saved.getPeriodoAnio(), saved.getPeriodoMes());
                actualizarBalanceMacroMedidor(macroOpt, tenantId, saved.getPeriodoAnio(), saved.getPeriodoMes());

                log.info("Lectura de agua actualizada exitosamente. id={}, nuevoMonto={}", saved.getId(), montoTotal);
                return toLecturaDTOConCargo(saved, cargoOpt.orElse(null));
        }

        @Override
        @Transactional
        public void eliminarLecturaIndividual(UUID id, String tenantId, UUID usuarioId) {
                log.debug("Paso 1/3 - Buscando lectura individual de agua id={}, tenantId={}", id, tenantId);

                LecturaAguaEntity lectura = lecturaRepository.findByTenantIdAndId(tenantId, id)
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

                if (lectura.getEstatus() == EstatusLecturaAgua.APROBADA) {
                        throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_APROBADA_NO_ELIMINABLE);
                }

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
                        fileStorageService.deleteFileByUrl(lectura.getFotoMedidorUrl(), true, tenantId, userIdStr,
                                        null);
                }

                Integer anio = lectura.getPeriodoAnio();
                Integer mes = lectura.getPeriodoMes();

                lecturaRepository.delete(lectura);

                Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(
                                                tenantId, anio, mes);
                actualizarBalanceMacroMedidor(macroOpt, tenantId, anio, mes);

                log.info("Paso 3/3 - Lectura de agua eliminada y foto borrada de Storage exitosamente. id={}, tenantId={}",
                                id,
                                tenantId);
        }

        @Override
        @Transactional(readOnly = true)
        public LecturaAguaResponseDTO obtenerLecturaPorId(UUID id, String tenantId) {
                log.debug("Consultando lectura individual por id={}", id);
                LecturaAguaEntity lectura = lecturaRepository.findByTenantIdAndId(tenantId, id)
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

                CargoCasaEntity cargo = cargoCasaRepository
                                .findByTenantIdAndTipoCargoAndIdReferencia(tenantId, TipoCargo.AGUA, id)
                                .orElse(null);
                MacroMedidorLecturaEntity macro = resolverMacroLecturaIndividual(lectura, tenantId);

                return toLecturaDTOConCargo(lectura, cargo, macro);
        }

        @Override
        @Transactional(readOnly = true)
        public Page<LecturaAguaResponseDTO> listarLecturasPorCasa(UUID casaId, String tenantId, Pageable pageable) {
                log.debug("Listando lecturas de agua por casa. casaId={}, tenantId={}, page={}",
                                casaId, tenantId, pageable.getPageNumber());
                Page<LecturaAguaEntity> page = lecturaRepository.findByTenantIdAndCasaId(tenantId, casaId, pageable);
                if (page == null || page.isEmpty()) {
                        return Page.empty(pageable);
                }
                Map<YearMonth, MacroMedidorLecturaEntity> macrosPorPeriodo = cargarMacrosPorPeriodos(tenantId,
                                page.getContent());
                return page.map(l -> toLecturaDTO(l, null, resolverMacroDesdeMapa(l, macrosPorPeriodo)));
        }

        @Override
        @Transactional(readOnly = true)
        public Page<LecturaAguaResponseDTO> listarLecturasResidente(UUID casaId, Integer anio, Integer mes,
                        String tenantId, UUID usuarioId, boolean esAdmin, Pageable pageable) {
                log.debug("Paso 1/3 - Validando pertenencia de vivienda y parámetros de consulta. casaId={}, anio={}, mes={}, esAdmin={}",
                                casaId, anio, mes, esAdmin);

                if (!esAdmin) {
                        validarPertenenciaCasaResidente(tenantId, usuarioId, casaId);
                }

                if (anio != null && (anio < 2020 || anio > 2100)) {
                        throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS);
                }
                if (mes != null && (mes < 1 || mes > 12)) {
                        throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS);
                }

                log.debug("Paso 2/3 - Consultando lecturas APROBADAS de la casa con resolución en lote de recibo general CEA y foto macromedidor.");
                Specification<LecturaAguaEntity> spec = (root, query, cb) -> {
                        List<Predicate> predicates = new ArrayList<>();
                        predicates.add(cb.equal(root.get("tenantId"), tenantId));
                        predicates.add(cb.equal(root.get("casa").get("id"), casaId));
                        predicates.add(cb.equal(root.get("estatus"), EstatusLecturaAgua.APROBADA));
                        if (anio != null) {
                                predicates.add(cb.equal(root.get("periodoAnio"), anio));
                        }
                        if (mes != null) {
                                predicates.add(cb.equal(root.get("periodoMes"), mes));
                        }
                        return cb.and(predicates.toArray(new Predicate[0]));
                };

                Page<LecturaAguaEntity> pageResult = lecturaRepository.findAll(spec, pageable);
                if (pageResult == null || pageResult.isEmpty()) {
                        log.info("Paso 3/3 - Lecturas aprobadas del residente recuperadas exitosamente. casaId={}, total=0",
                                        casaId);
                        return Page.empty(pageable);
                }

                Map<YearMonth, MacroMedidorLecturaEntity> macrosPorPeriodo = cargarMacrosPorPeriodos(tenantId,
                                pageResult.getContent());
                Page<LecturaAguaResponseDTO> result = pageResult.map(
                                l -> toLecturaDTO(l, null, resolverMacroDesdeMapa(l, macrosPorPeriodo)));
                log.info("Paso 3/3 - Lecturas aprobadas del residente recuperadas exitosamente. casaId={}, total={}",
                                casaId, result.getTotalElements());
                return result;
        }

        @Override
        @Transactional(readOnly = true)
        public Page<LecturaAguaResponseDTO> listarLecturasPeriodo(Integer anio, Integer mes, String tenantId,
                        Pageable pageable) {
                return listarLecturasPeriodo(anio, mes, null, null, null, null, null, null, null, tenantId, pageable);
        }

        @Override
        @Transactional(readOnly = true)
        public Page<LecturaAguaResponseDTO> listarLecturasPeriodo(
                        Integer anio,
                        Integer mes,
                        String search,
                        EstatusLecturaAgua estatus,
                        Boolean esAreaComun,
                        BigDecimal consumoMin,
                        BigDecimal consumoMax,
                        BigDecimal montoMin,
                        BigDecimal montoMax,
                        String tenantId,
                        Pageable pageable) {
                log.debug("Listando lecturas de agua del período {}/{} con filtros avanzados. tenantId={}, search={}, estatus={}, esAreaComun={}, page={}",
                                mes, anio, tenantId, search, estatus, esAreaComun, pageable.getPageNumber());

                Specification<LecturaAguaEntity> spec = (root, query, cb) -> {
                        List<Predicate> predicates = new ArrayList<>();
                        predicates.add(cb.equal(root.get("tenantId"), tenantId));
                        predicates.add(cb.equal(root.get("periodoAnio"), anio));
                        predicates.add(cb.equal(root.get("periodoMes"), mes));

                        if (search != null && !search.isBlank()) {
                                String patron = "%" + search.trim().toLowerCase() + "%";
                                predicates.add(cb.or(
                                                cb.like(cb.lower(root.get("casa").get("numeroIdentificador")), patron),
                                                cb.like(cb.lower(cb.coalesce(root.get("casa").get("numeroMedidorAgua"),
                                                                "")), patron)));
                        }
                        if (estatus != null) {
                                predicates.add(cb.equal(root.get("estatus"), estatus));
                        }
                        if (esAreaComun != null) {
                                predicates.add(cb.equal(root.get("casa").get("esAreaComun"), esAreaComun));
                        }
                        if (consumoMin != null) {
                                predicates.add(cb.greaterThanOrEqualTo(root.get("consumoM3"), consumoMin));
                        }
                        if (consumoMax != null) {
                                predicates.add(cb.lessThanOrEqualTo(root.get("consumoM3"), consumoMax));
                        }
                        if (montoMin != null) {
                                predicates.add(cb.greaterThanOrEqualTo(root.get("montoTotal"), montoMin));
                        }
                        if (montoMax != null) {
                                predicates.add(cb.lessThanOrEqualTo(root.get("montoTotal"), montoMax));
                        }

                        return cb.and(predicates.toArray(new Predicate[0]));
                };

                Page<LecturaAguaEntity> pageResult = lecturaRepository.findAll(spec, pageable);
                if (pageResult == null || pageResult.isEmpty()) {
                        return Page.empty(pageable);
                }

                List<UUID> lecturaIds = pageResult.getContent().stream()
                                .map(LecturaAguaEntity::getId)
                                .toList();

                Map<UUID, CargoCasaEntity> cargosPorLectura = new HashMap<>();
                List<CargoCasaEntity> cargos = cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferenciaIn(
                                tenantId, TipoCargo.AGUA, lecturaIds);
                if (cargos != null) {
                        for (CargoCasaEntity cargo : cargos) {
                                if (cargo.getIdReferencia() != null) {
                                        cargosPorLectura.putIfAbsent(cargo.getIdReferencia(), cargo);
                                }
                        }
                }

                Map<YearMonth, MacroMedidorLecturaEntity> macrosPorPeriodo = cargarMacrosPorPeriodos(tenantId,
                                pageResult.getContent());
                return pageResult.map(l -> toLecturaDTOConCargo(
                                l,
                                cargosPorLectura.get(l.getId()),
                                resolverMacroDesdeMapa(l, macrosPorPeriodo)));
        }

        // ========================================================================
        // WORKFLOW DE RESUMEN Y APROBACIÓN POR LOTES
        // ========================================================================

        @Override
        @Transactional(readOnly = true)
        public PeriodoAguaResumenDTO obtenerResumenPeriodo(Integer anio, Integer mes, String tenantId) {
                log.debug("Paso 1/3 - Consultando resumen de lecturas de agua para período {}/{}, tenantId={}", mes,
                                anio,
                                tenantId);

                long totalCasas = casaRepository.countByTenantIdAndEstatus(tenantId,
                                com.gotremi.modules.condominio.enums.EstatusCasa.ACTIVA);
                long totalCapturadas = lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio,
                                mes);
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

                BigDecimal consumoAreasComunes = lecturaRepository.sumConsumoAreasComunesPorPeriodo(tenantId, anio,
                                mes);
                if (consumoAreasComunes == null)
                        consumoAreasComunes = BigDecimal.ZERO;

                BigDecimal montoFacturacionEstimado = lecturaRepository.sumMontoTotalPorPeriodo(tenantId, anio, mes);
                if (montoFacturacionEstimado == null)
                        montoFacturacionEstimado = BigDecimal.ZERO;

                log.debug("Paso 2/3 - Consultando macro-medidor central para balance de fugas.");
                Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes);
                BigDecimal consumoMacro = macroOpt.map(MacroMedidorLecturaEntity::getConsumoTotalM3)
                                .orElse(BigDecimal.ZERO);
                BigDecimal diferenciaFuga = consumoMacro.subtract(consumoTotalCasas).max(BigDecimal.ZERO);
                BigDecimal porcentajeFuga = (consumoMacro.compareTo(BigDecimal.ZERO) > 0)
                                ? diferenciaFuga.multiply(BigDecimal.valueOf(100)).divide(consumoMacro, 2,
                                                RoundingMode.HALF_UP)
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
                List<LecturaAguaEntity> aprobadas = lecturaRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                                                tenantId, anio, mes,
                                                com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA);
                if (!aprobadas.isEmpty()) {
                        fechaAprobacion = aprobadas.getFirst().getFechaAprobacion();
                        aprobadoPor = aprobadas.getFirst().getAprobadoPor();
                }

                LocalDate fechaLectura = totalCapturadas > 0
                                ? lecturaRepository.findMaxFechaLecturaPorPeriodo(tenantId, anio, mes)
                                : null;
                LocalDate fechaPrimeraLectura = totalCapturadas > 0
                                ? lecturaRepository.findMinFechaLecturaPorPeriodo(tenantId, anio, mes)
                                : null;

                log.info("Paso 3/3 - Resumen de agua {}/{} obtenido. Estatus={}, Capturadas={}/{}, Fuga={}%",
                                mes, anio, estatusPeriodo, totalCapturadas, totalCasas, porcentajeFuga);

                EquilibrioFinancieroAgua equilibrio = calcularEquilibrioFinanciero(
                                tenantId, anio, mes, consumoTotalCasas, montoFacturacionEstimado, macroOpt);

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
                                .consumoAreasComunesM3(consumoAreasComunes)
                                .consumoMacroMedidorM3(consumoMacro)
                                .diferenciaFugaM3(diferenciaFuga)
                                .porcentajeFuga(porcentajeFuga)
                                .montoTotalFacturacionEstimado(montoFacturacionEstimado)
                                .montoReciboOficial(equilibrio.montoReciboOficial())
                                .diferenciaRecaudacionVsRecibo(equilibrio.diferenciaRecaudacionVsRecibo())
                                .precioSugeridoEquilibrioM3(equilibrio.precioSugeridoEquilibrioM3())
                                .estatusPeriodo(estatusPeriodo)
                                .fechaLectura(fechaLectura)
                                .fechaPrimeraLectura(fechaPrimeraLectura)
                                .fechaAprobacion(fechaAprobacion)
                                .aprobadoPor(aprobadoPor)
                                .build();
        }

        @Override
        @Transactional
        public RecalculoBorradoresAguaResponseDTO recalcularBorradoresPeriodo(
                        RecalculoBorradoresAguaRequestDTO dto, String tenantId, UUID usuarioId) {
                int anio = dto.periodoAnio();
                int mes = dto.periodoMes();
                log.debug("Paso 1/4 - Obteniendo tarifa activa y lecturas en BORRADOR para recálculo. período={}/{}, tenantId={}",
                                mes, anio, tenantId);

                TarifaAguaConfigEntity tarifaActiva = tarifaRepository.findByTenantIdAndActivoTrue(tenantId)
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_TARIFA_NOT_FOUND));

                List<LecturaAguaEntity> borradores = lecturaRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                                                tenantId, anio, mes, EstatusLecturaAgua.BORRADOR);

                if (borradores.isEmpty()) {
                        long aprobadasPrevias = lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                                        tenantId, anio, mes, EstatusLecturaAgua.APROBADA);
                        if (aprobadasPrevias > 0) {
                                throw new CondominioException(CondominioErrorCode.ERR_AGUA_PERIODO_YA_APROBADO);
                        }
                        throw new CondominioException(CondominioErrorCode.ERR_AGUA_SIN_LECTURAS);
                }

                log.debug("Paso 2/4 - Recalculando {} lecturas en BORRADOR con tarifa '{}'.",
                                borradores.size(), tarifaActiva.getNombreTarifa());
                for (LecturaAguaEntity lectura : borradores) {
                        BigDecimal consumo = lectura.getConsumoM3() != null
                                        ? lectura.getConsumoM3()
                                        : lectura.getLecturaActualM3().subtract(lectura.getLecturaAnteriorM3());
                        lectura.setTarifa(tarifaActiva);
                        lectura.setUpdatedBy(usuarioId);
                        aplicarCalculoTarifaALectura(lectura, consumo, tarifaActiva);
                        lecturaRepository.save(lectura);
                }

                log.debug("Paso 3/4 - Calculando nuevo balance estimado contra recibo oficial de macro-medidor.");
                BigDecimal nuevoTotalEstimado = lecturaRepository.sumMontoTotalPorPeriodo(tenantId, anio, mes);
                if (nuevoTotalEstimado == null) {
                        nuevoTotalEstimado = BigDecimal.ZERO;
                }
                Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(
                                                tenantId, anio, mes);
                BigDecimal montoReciboOficial = macroOpt.map(MacroMedidorLecturaEntity::getMontoReciboOficial)
                                .orElse(null);
                BigDecimal diferencia = montoReciboOficial != null
                                ? nuevoTotalEstimado.subtract(montoReciboOficial).setScale(2, RoundingMode.HALF_UP)
                                : null;

                log.info("Paso 4/4 - Recálculo masivo de borradores completado. período={}/{}, recalculadas={}, nuevoTotal={}",
                                mes, anio, borradores.size(), nuevoTotalEstimado);

                return RecalculoBorradoresAguaResponseDTO.builder()
                                .periodoAnio(anio)
                                .periodoMes(mes)
                                .totalLecturasRecalculadas(borradores.size())
                                .tarifaAplicadaId(tarifaActiva.getId())
                                .tarifaAplicadaNombre(tarifaActiva.getNombreTarifa())
                                .modoCalculoAplicado(tarifaActiva.getModoCalculo() != null
                                                ? tarifaActiva.getModoCalculo()
                                                : ModoCalculoTarifaAgua.ESCALONADO)
                                .nuevoMontoTotalEstimado(nuevoTotalEstimado)
                                .montoReciboOficial(montoReciboOficial)
                                .diferenciaRecaudacionVsRecibo(diferencia)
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
                                .findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatusWithCasa(
                                                tenantId, anio, mes,
                                                com.gotremi.modules.condominio.enums.EstatusLecturaAgua.BORRADOR);

                if (lecturasBorrador.isEmpty()) {
                        long aprobadasPrevias = lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                                        tenantId, anio, mes,
                                        com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA);
                        if (aprobadasPrevias > 0) {
                                throw new CondominioException(CondominioErrorCode.ERR_AGUA_PERIODO_YA_APROBADO);
                        }
                        throw new CondominioException(CondominioErrorCode.ERR_AGUA_SIN_LECTURAS);
                }

                if (!Boolean.TRUE.equals(dto.permitirAprobacionParcial())) {
                        long totalCasas = casaRepository.countByTenantIdAndEstatus(tenantId,
                                        com.gotremi.modules.condominio.enums.EstatusCasa.ACTIVA);
                        long totalCapturadas = lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId,
                                        anio, mes);
                        if (totalCapturadas < totalCasas) {
                                log.warn(
                                                "Rechazando aprobación: El período tiene {}/{} casas capturadas y no se habilitó aprobación parcial.",
                                                totalCapturadas, totalCasas);
                                throw new CondominioException(CondominioErrorCode.ERR_AGUA_PERIODO_INCOMPLETO);
                        }
                }

                log.debug("Paso 2/4 - Aprobando {} lecturas y generando cuentas por cobrar masivas.",
                                lecturasBorrador.size());
                LocalDate fechaEmision = dto.fechaEmision() != null ? dto.fechaEmision() : LocalDate.now();
                int diasVenc = dto.getDiasParaVencimiento() != null ? dto.getDiasParaVencimiento() : 15;
                LocalDate fechaVencimiento = fechaEmision.plusDays(diasVenc);
                OffsetDateTime now = OffsetDateTime.now();

                BigDecimal montoTotalGlobal = BigDecimal.ZERO;
                BigDecimal m3TotalGlobal = BigDecimal.ZERO;
                int cargosGenerados = 0;
                boolean soloHistorico = Boolean.TRUE.equals(dto.soloRegistroHistorico());

                for (LecturaAguaEntity lectura : lecturasBorrador) {
                        lectura.setEstatus(com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA);
                        lectura.setEsHistorico(soloHistorico);
                        lectura.setFechaAprobacion(now);
                        lectura.setAprobadoPor(adminUserId);
                        lectura.setUpdatedBy(adminUserId);
                        lecturaRepository.save(lectura);

                        boolean esAreaComun = lectura.getCasa() != null
                                        && Boolean.TRUE.equals(lectura.getCasa().getEsAreaComun());
                        if (!esAreaComun && !soloHistorico) {
                                String concepto = String.format("Consumo de Agua %02d/%d (%.2f m3)", mes, anio,
                                                lectura.getConsumoM3());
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
                        } else if (soloHistorico) {
                                log.debug("Lectura histórica aprobada para '{}' sin generar cargo financiero (registro histórico).",
                                                lectura.getCasa() != null ? lectura.getCasa().getNumeroIdentificador()
                                                                : "N/A");
                        } else {
                                log.debug("Lectura aprobada para unidad de área común '{}' sin generar cargo financiero (absorbido por condominio).",
                                                lectura.getCasa().getNumeroIdentificador());
                        }

                        m3TotalGlobal = m3TotalGlobal.add(lectura.getConsumoM3());
                }

                log.debug("Paso 3/4 - Sincronizando balance final con macro-medidor central.");
                Optional<MacroMedidorLecturaEntity> macroOpt = macroRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes);
                actualizarBalanceMacroMedidor(macroOpt, tenantId, anio, mes);

                log.info(
                                "Paso 4/4 - Período de agua {}/{} aprobado exitosamente. soloHistorico={}, Lecturas={}, Cargos={}, MontoTotal={}",
                                mes, anio, soloHistorico, lecturasBorrador.size(), cargosGenerados, montoTotalGlobal);

                return com.gotremi.modules.condominio.dto.AprobacionLecturasPeriodoResponseDTO.builder()
                                .periodoAnio(anio)
                                .periodoMes(mes)
                                .totalLecturasAprobadas(lecturasBorrador.size())
                                .totalCargosGenerados(cargosGenerados)
                                .montoTotalFacturado(montoTotalGlobal)
                                .totalM3Facturados(m3TotalGlobal)
                                .soloRegistroHistorico(soloHistorico)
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

                MacroMedidorLecturaEntity macro = macroRepository
                                .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, anio, mes)
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND));

                BigDecimal sumaCasas = lecturaRepository.sumConsumoM3PorPeriodo(tenantId, anio, mes);
                if (sumaCasas == null)
                        sumaCasas = BigDecimal.ZERO;

                BigDecimal consumoMacro = macro.getConsumoTotalM3();
                BigDecimal diferenciaFuga = consumoMacro.subtract(sumaCasas).max(BigDecimal.ZERO);

                BigDecimal porcentajeFuga = (consumoMacro.compareTo(BigDecimal.ZERO) > 0)
                                ? diferenciaFuga.multiply(BigDecimal.valueOf(100)).divide(consumoMacro, 2,
                                                RoundingMode.HALF_UP)
                                : BigDecimal.ZERO;

                BigDecimal costoFuga = diferenciaFuga.multiply(macro.getCostoPromedioM3()).setScale(2,
                                RoundingMode.HALF_UP);
                BigDecimal montoFacturacionEstimado = lecturaRepository.sumMontoTotalPorPeriodo(tenantId, anio, mes);
                if (montoFacturacionEstimado == null) {
                        montoFacturacionEstimado = BigDecimal.ZERO;
                }
                EquilibrioFinancieroAgua equilibrio = calcularEquilibrioFinanciero(
                                tenantId, anio, mes, sumaCasas, montoFacturacionEstimado, Optional.of(macro));

                return BalanceFugaAguaDTO.builder()
                                .periodoAnio(anio)
                                .periodoMes(mes)
                                .consumoMacroM3(consumoMacro)
                                .montoReciboOficial(macro.getMontoReciboOficial())
                                .sumaConsumoCasasM3(sumaCasas)
                                .diferenciaFugaM3(diferenciaFuga)
                                .porcentajeFuga(porcentajeFuga)
                                .costoEstimadoFuga(costoFuga)
                                .montoTotalFacturacionEstimado(montoFacturacionEstimado)
                                .diferenciaRecaudacionVsRecibo(equilibrio.diferenciaRecaudacionVsRecibo())
                                .precioSugeridoEquilibrioM3(equilibrio.precioSugeridoEquilibrioM3())
                                .build();
        }

        // ========================================================================
        // HELPERS & MAPPERS
        // ========================================================================

        private record EquilibrioFinancieroAgua(
                        BigDecimal montoReciboOficial,
                        BigDecimal diferenciaRecaudacionVsRecibo,
                        BigDecimal precioSugeridoEquilibrioM3) {
        }

        private EquilibrioFinancieroAgua calcularEquilibrioFinanciero(
                        String tenantId,
                        Integer anio,
                        Integer mes,
                        BigDecimal consumoTotalCasas,
                        BigDecimal montoFacturacionEstimado,
                        Optional<MacroMedidorLecturaEntity> macroOpt) {
                if (macroOpt.isEmpty() || macroOpt.get().getMontoReciboOficial() == null) {
                        return new EquilibrioFinancieroAgua(null, null, null);
                }

                BigDecimal montoReciboOficial = macroOpt.get().getMontoReciboOficial();
                BigDecimal diferencia = montoFacturacionEstimado.subtract(montoReciboOficial).setScale(2,
                                RoundingMode.HALF_UP);

                BigDecimal precioSugerido = null;
                if (consumoTotalCasas != null && consumoTotalCasas.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal totalCuotasFijas = lecturaRepository.sumCuotaFijaPorPeriodo(tenantId, anio, mes);
                        if (totalCuotasFijas == null) {
                                totalCuotasFijas = BigDecimal.ZERO;
                        }
                        precioSugerido = montoReciboOficial.subtract(totalCuotasFijas)
                                        .max(BigDecimal.ZERO)
                                        .divide(consumoTotalCasas, 2, RoundingMode.HALF_UP);
                }

                return new EquilibrioFinancieroAgua(montoReciboOficial, diferencia, precioSugerido);
        }

        private TarifaAguaConfigEntity crearTarifaFallbackDefault() {
                return TarifaAguaConfigEntity.builder()
                                .nombreTarifa("Tarifa Estándar Default")
                                .precioM3Base(BigDecimal.valueOf(15.00))
                                .cuotaFijaMantenimiento(BigDecimal.ZERO)
                                .cuotaAlcantarillado(BigDecimal.ZERO)
                                .cuotaSaneamiento(BigDecimal.ZERO)
                                .modoCalculo(ModoCalculoTarifaAgua.ESCALONADO)
                                .precioM3Excedente(BigDecimal.valueOf(25.00))
                                .limiteM3Base(BigDecimal.valueOf(20.00))
                                .activo(true)
                                .build();
        }

        private void aplicarCalculoTarifaALectura(
                        LecturaAguaEntity lectura, BigDecimal consumo, TarifaAguaConfigEntity tarifa) {
                BigDecimal subtotal = calcularSubtotalTarifa(consumo, tarifa).setScale(2, RoundingMode.HALF_UP);
                BigDecimal cuotaAlcantarillado = nvl(tarifa.getCuotaAlcantarillado());
                BigDecimal cuotaSaneamiento = nvl(tarifa.getCuotaSaneamiento());
                BigDecimal cuotaMttoRed = nvl(tarifa.getCuotaFijaMantenimiento());
                BigDecimal cuotaFijaTotal = (cuotaAlcantarillado.compareTo(BigDecimal.ZERO) == 0
                                && cuotaSaneamiento.compareTo(BigDecimal.ZERO) == 0)
                                                ? cuotaMttoRed
                                                : cuotaAlcantarillado.add(cuotaSaneamiento).add(cuotaMttoRed)
                                                                .setScale(2, RoundingMode.HALF_UP);
                BigDecimal montoTotal = subtotal.add(cuotaFijaTotal).setScale(2, RoundingMode.HALF_UP);
                ModoCalculoTarifaAgua modo = tarifa.getModoCalculo() != null
                                ? tarifa.getModoCalculo()
                                : ModoCalculoTarifaAgua.ESCALONADO;

                lectura.setSubtotalConsumo(subtotal);
                lectura.setCuotaAlcantarillado(cuotaAlcantarillado.setScale(2, RoundingMode.HALF_UP));
                lectura.setCuotaSaneamiento(cuotaSaneamiento.setScale(2, RoundingMode.HALF_UP));
                lectura.setCuotaMantenimientoRed(cuotaMttoRed.setScale(2, RoundingMode.HALF_UP));
                lectura.setCuotaFija(cuotaFijaTotal);
                lectura.setMontoTotal(montoTotal);
                lectura.setModoCalculoAplicado(modo);
        }

        private BigDecimal nvl(BigDecimal value) {
                return value != null ? value : BigDecimal.ZERO;
        }

        private BigDecimal calcularSubtotalTarifa(BigDecimal consumo, TarifaAguaConfigEntity tarifa) {
                BigDecimal limiteBase = tarifa.getLimiteM3Base() != null ? tarifa.getLimiteM3Base()
                                : BigDecimal.valueOf(20.00);
                BigDecimal precioBase = tarifa.getPrecioM3Base() != null ? tarifa.getPrecioM3Base()
                                : BigDecimal.valueOf(15.00);
                BigDecimal precioExcedente = (tarifa.getPrecioM3Excedente() != null
                                && tarifa.getPrecioM3Excedente().compareTo(BigDecimal.ZERO) > 0)
                                                ? tarifa.getPrecioM3Excedente()
                                                : precioBase;

                ModoCalculoTarifaAgua modo = tarifa.getModoCalculo() != null
                                ? tarifa.getModoCalculo()
                                : ModoCalculoTarifaAgua.ESCALONADO;

                if (modo == ModoCalculoTarifaAgua.PERDIDA_SUBSIDIO) {
                        return (consumo.compareTo(limiteBase) <= 0)
                                        ? consumo.multiply(precioBase)
                                        : consumo.multiply(precioExcedente);
                }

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
                                macro.setDiferenciaM3Fuga(
                                                macro.getConsumoTotalM3().subtract(nuevaSuma).max(BigDecimal.ZERO));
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
                                ESTATUS_PENDIENTES);
                casa.setTotalAdeudo(totalAdeudo != null ? totalAdeudo : BigDecimal.ZERO);
                casaRepository.save(casa);
        }

        private TarifaAguaDTO toTarifaDTO(TarifaAguaConfigEntity entity) {
                return TarifaAguaDTO.builder()
                                .id(entity.getId())
                                .nombreTarifa(entity.getNombreTarifa())
                                .precioM3Base(entity.getPrecioM3Base())
                                .cuotaFijaMantenimiento(nvl(entity.getCuotaFijaMantenimiento()))
                                .cuotaAlcantarillado(nvl(entity.getCuotaAlcantarillado()))
                                .cuotaSaneamiento(nvl(entity.getCuotaSaneamiento()))
                                .modoCalculo(entity.getModoCalculo() != null
                                                ? entity.getModoCalculo()
                                                : ModoCalculoTarifaAgua.ESCALONADO)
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
                return buildLecturaDTO(entity, cargoId, false, null);
        }

        private LecturaAguaResponseDTO toLecturaDTO(
                        LecturaAguaEntity entity,
                        UUID cargoId,
                        MacroMedidorLecturaEntity macroResuelta) {
                return buildLecturaDTO(entity, cargoId, false, macroResuelta);
        }

        private LecturaAguaResponseDTO toLecturaDTOConCargo(LecturaAguaEntity entity, CargoCasaEntity cargo) {
                return toLecturaDTOConCargo(entity, cargo, null);
        }

        private LecturaAguaResponseDTO toLecturaDTOConCargo(
                        LecturaAguaEntity entity,
                        CargoCasaEntity cargo,
                        MacroMedidorLecturaEntity macroResuelta) {
                UUID cargoId = cargo != null ? cargo.getId() : null;
                boolean cargoPagado = cargo != null
                                && cargo.getMontoPagado() != null
                                && cargo.getMontoPagado().compareTo(BigDecimal.ZERO) > 0;
                return buildLecturaDTO(entity, cargoId, cargoPagado, macroResuelta);
        }

        private LecturaAguaResponseDTO buildLecturaDTO(
                        LecturaAguaEntity entity,
                        UUID cargoId,
                        boolean cargoPagado,
                        MacroMedidorLecturaEntity macroResuelta) {
                boolean esAreaComun = entity.getCasa() != null
                                && Boolean.TRUE.equals(entity.getCasa().getEsAreaComun());
                boolean esHistorico = Boolean.TRUE.equals(entity.getEsHistorico());
                boolean esBorrador = entity.getEstatus() == EstatusLecturaAgua.BORRADOR;
                boolean pagadoEfectivo = cargoPagado || ((esAreaComun || esHistorico) && !esBorrador);
                boolean puedeEditar = esBorrador || !pagadoEfectivo;
                boolean puedeEliminar = esBorrador;

                return LecturaAguaResponseDTO.builder()
                                .id(entity.getId())
                                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                                .numeroIdentificadorCasa(
                                                entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador()
                                                                : null)
                                .macroLecturaId(entity.getMacroLectura() != null
                                                ? entity.getMacroLectura().getId()
                                                : (macroResuelta != null ? macroResuelta.getId() : null))
                                .tarifaId(entity.getTarifa() != null ? entity.getTarifa().getId() : null)
                                .periodoAnio(entity.getPeriodoAnio())
                                .periodoMes(entity.getPeriodoMes())
                                .fechaLectura(entity.getFechaLectura())
                                .lecturaAnteriorM3(entity.getLecturaAnteriorM3())
                                .lecturaActualM3(entity.getLecturaActualM3())
                                .consumoM3(entity.getConsumoM3())
                                .subtotalConsumo(entity.getSubtotalConsumo())
                                .cuotaFija(entity.getCuotaFija())
                                .cuotaAlcantarillado(nvl(entity.getCuotaAlcantarillado()))
                                .cuotaSaneamiento(nvl(entity.getCuotaSaneamiento()))
                                .cuotaMantenimientoRed(nvl(entity.getCuotaMantenimientoRed()))
                                .montoTotal(entity.getMontoTotal())
                                .modoCalculoAplicado(entity.getModoCalculoAplicado() != null
                                                ? entity.getModoCalculoAplicado()
                                                : ModoCalculoTarifaAgua.ESCALONADO)
                                .fotoMedidorUrl(entity.getFotoMedidorUrl())
                                .fotoReciboOficialUrl(
                                                macroResuelta != null ? macroResuelta.getFotoReciboOficialUrl() : null)
                                .fotoMacroMedidorUrl(
                                                macroResuelta != null ? macroResuelta.getFotoMacroMedidorUrl() : null)
                                .estatus(entity.getEstatus())
                                .fechaAprobacion(entity.getFechaAprobacion())
                                .aprobadoPor(entity.getAprobadoPor())
                                .cargoCasaId(cargoId)
                                .esAreaComun(esAreaComun)
                                .esHistorico(esHistorico)
                                .cargoPagado(pagadoEfectivo)
                                .puedeEditar(puedeEditar)
                                .puedeEliminar(puedeEliminar)
                                .createdAt(entity.getCreatedAt())
                                .build();
        }

        private Map<YearMonth, MacroMedidorLecturaEntity> cargarMacrosPorPeriodos(
                        String tenantId,
                        List<LecturaAguaEntity> lecturas) {
                if (macroRepository == null || lecturas == null || lecturas.isEmpty()) {
                        return Map.of();
                }
                Set<Integer> anios = lecturas.stream()
                                .map(LecturaAguaEntity::getPeriodoAnio)
                                .filter(java.util.Objects::nonNull)
                                .collect(Collectors.toSet());
                if (anios.isEmpty()) {
                        return Map.of();
                }
                List<MacroMedidorLecturaEntity> macros = macroRepository.findByTenantIdAndPeriodoAnioIn(tenantId,
                                anios);
                if (macros == null || macros.isEmpty()) {
                        return Map.of();
                }
                Map<YearMonth, MacroMedidorLecturaEntity> mapa = new HashMap<>();
                for (MacroMedidorLecturaEntity m : macros) {
                        if (m.getPeriodoAnio() != null && m.getPeriodoMes() != null) {
                                mapa.putIfAbsent(YearMonth.of(m.getPeriodoAnio(), m.getPeriodoMes()), m);
                        }
                }
                return mapa;
        }

        private MacroMedidorLecturaEntity resolverMacroDesdeMapa(
                        LecturaAguaEntity lectura,
                        Map<YearMonth, MacroMedidorLecturaEntity> mapa) {
                if (lectura == null || lectura.getPeriodoAnio() == null || lectura.getPeriodoMes() == null) {
                        return null;
                }
                MacroMedidorLecturaEntity porPeriodo = mapa
                                .get(YearMonth.of(lectura.getPeriodoAnio(), lectura.getPeriodoMes()));
                return porPeriodo != null ? porPeriodo : lectura.getMacroLectura();
        }

        private MacroMedidorLecturaEntity resolverMacroLecturaIndividual(LecturaAguaEntity lectura, String tenantId) {
                if (lectura == null) {
                        return null;
                }
                if (macroRepository != null && lectura.getPeriodoAnio() != null && lectura.getPeriodoMes() != null) {
                        Optional<MacroMedidorLecturaEntity> macroPeriodo = macroRepository
                                        .findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, lectura.getPeriodoAnio(),
                                                        lectura.getPeriodoMes());
                        if (macroPeriodo.isPresent()) {
                                return macroPeriodo.get();
                        }
                }
                return lectura.getMacroLectura();
        }

        @Override
        @Transactional(readOnly = true)
        public byte[] generarPdfReciboAgua(UUID lecturaId, String tenantId) {
                log.debug("Generando PDF de recibo de agua estilo CEA. lecturaId={}, tenantId={}", lecturaId, tenantId);

                LecturaAguaEntity lectura = lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

                CasaEntity casa = lectura.getCasa();
                TarifaAguaConfigEntity tarifa = lectura.getTarifa() != null
                                ? lectura.getTarifa()
                                : tarifaRepository.findByTenantIdAndActivoTrue(tenantId).orElse(null);

                Optional<CargoCasaEntity> cargoOpt = cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(
                                tenantId, TipoCargo.AGUA, lecturaId);

                java.time.format.DateTimeFormatter dtf = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
                String fechaLecturaStr = lectura.getFechaLectura() != null ? lectura.getFechaLectura().format(dtf)
                                : LocalDate.now().format(dtf);
                String fechaEmisionStr = lectura.getCreatedAt() != null
                                ? lectura.getCreatedAt().toLocalDate().format(dtf)
                                : LocalDate.now().format(dtf);
                String fechaVencimientoStr = cargoOpt.map(c -> c.getFechaVencimiento().format(dtf))
                                .orElseGet(() -> lectura.getFechaLectura() != null
                                                ? lectura.getFechaLectura().plusDays(15).format(dtf)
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
                BigDecimal cuotaFija = nvl(lectura.getCuotaFija());
                BigDecimal cuotaAlcantarillado = nvl(lectura.getCuotaAlcantarillado());
                BigDecimal cuotaSaneamiento = nvl(lectura.getCuotaSaneamiento());
                BigDecimal cuotaMantenimientoRed = nvl(lectura.getCuotaMantenimientoRed());
                if (cuotaFija.compareTo(BigDecimal.ZERO) > 0
                                && cuotaAlcantarillado.compareTo(BigDecimal.ZERO) == 0
                                && cuotaSaneamiento.compareTo(BigDecimal.ZERO) == 0
                                && cuotaMantenimientoRed.compareTo(BigDecimal.ZERO) == 0) {
                        cuotaMantenimientoRed = cuotaFija;
                }

                ModoCalculoTarifaAgua modo = lectura.getModoCalculoAplicado() != null
                                ? lectura.getModoCalculoAplicado()
                                : (tarifa != null && tarifa.getModoCalculo() != null
                                                ? tarifa.getModoCalculo()
                                                : ModoCalculoTarifaAgua.ESCALONADO);
                boolean esPerdidaSubsidio = modo == ModoCalculoTarifaAgua.PERDIDA_SUBSIDIO;

                BigDecimal consumoTotal = nvl(lectura.getConsumoM3());
                BigDecimal consumoBaseM3;
                BigDecimal importeBase;
                BigDecimal consumoExcedenteM3;
                BigDecimal importeExcedente;

                if (esPerdidaSubsidio) {
                        if (consumoTotal.compareTo(limiteBase) <= 0) {
                                consumoBaseM3 = consumoTotal;
                                importeBase = consumoTotal.multiply(precioBase).setScale(2, RoundingMode.HALF_UP);
                                consumoExcedenteM3 = BigDecimal.ZERO;
                                importeExcedente = BigDecimal.ZERO;
                        } else {
                                consumoBaseM3 = BigDecimal.ZERO;
                                importeBase = BigDecimal.ZERO;
                                consumoExcedenteM3 = consumoTotal;
                                importeExcedente = consumoTotal.multiply(precioExcedente).setScale(2,
                                                RoundingMode.HALF_UP);
                        }
                } else {
                        consumoBaseM3 = consumoTotal.min(limiteBase);
                        importeBase = consumoBaseM3.multiply(precioBase).setScale(2, RoundingMode.HALF_UP);
                        consumoExcedenteM3 = consumoTotal.subtract(limiteBase).max(BigDecimal.ZERO);
                        importeExcedente = consumoExcedenteM3.multiply(precioExcedente).setScale(2,
                                        RoundingMode.HALF_UP);
                }

                // Historial comparativo año anterior vs año actual acotado <= (periodoAnio,
                // periodoMes)
                int anioActual = lectura.getPeriodoAnio();
                int anioAnterior = anioActual - 1;
                int mesActual = lectura.getPeriodoMes();

                List<LecturaAguaEntity> historialLecturas = lecturaRepository
                                .findHistorialComparativoAnualHastaPeriodo(
                                                tenantId, casa.getId(), anioAnterior, anioActual, mesActual);

                Map<Integer, BigDecimal> consumoAnioAnterior = new HashMap<>();
                Map<Integer, BigDecimal> consumoAnioActual = new HashMap<>();
                BigDecimal sumaConsumo = BigDecimal.ZERO;
                int conteoLecturas = 0;

                if (historialLecturas != null) {
                        for (LecturaAguaEntity l : historialLecturas) {
                                if (l.getPeriodoAnio() == null || l.getPeriodoMes() == null) {
                                        continue;
                                }
                                if (l.getPeriodoAnio() == anioActual && l.getPeriodoMes() > mesActual) {
                                        continue;
                                }
                                BigDecimal cM3 = l.getConsumoM3() != null ? l.getConsumoM3() : BigDecimal.ZERO;
                                if (l.getPeriodoAnio() == anioAnterior) {
                                        consumoAnioAnterior.put(l.getPeriodoMes(), cM3);
                                } else if (l.getPeriodoAnio() == anioActual) {
                                        consumoAnioActual.put(l.getPeriodoMes(), cM3);
                                }
                                sumaConsumo = sumaConsumo.add(cM3);
                                conteoLecturas++;
                        }
                }

                BigDecimal consumoPromedio = conteoLecturas == 0 ? BigDecimal.ZERO
                                : sumaConsumo.divide(BigDecimal.valueOf(conteoLecturas), 1, RoundingMode.HALF_UP);

                String graficaComparativaSvg = construirSvgGraficaComparativaCea(
                                anioAnterior, anioActual, mesActual, consumoAnioAnterior, consumoAnioActual);

                String rawId = casa.getNumeroIdentificador() != null ? casa.getNumeroIdentificador().trim() : "";
                String rawIdLower = rawId.toLowerCase(java.util.Locale.ROOT);
                boolean esAreaComun = Boolean.TRUE.equals(casa.getEsAreaComun());
                String casaNumero = (esAreaComun || rawIdLower.startsWith("casa")
                                || rawIdLower.startsWith("depto")
                                || rawIdLower.startsWith("lote"))
                                                ? rawId
                                                : "Casa " + rawId;

                String cargoEstatus;
                String cargoEstatusCss;
                if (cargoOpt.isPresent()) {
                        cargoEstatus = cargoOpt.get().getEstatus().name();
                        cargoEstatusCss = cargoEstatus;
                } else if (Boolean.TRUE.equals(lectura.getEsHistorico())) {
                        cargoEstatus = "HISTÓRICO";
                        cargoEstatusCss = "HISTORICO";
                } else if (esAreaComun) {
                        cargoEstatus = "ÁREA COMÚN";
                        cargoEstatusCss = "AREA_COMUN";
                } else {
                        cargoEstatus = "PENDIENTE";
                        cargoEstatusCss = "PENDIENTE";
                }

                TenantBrandingDTO branding = tenantBrandingService != null
                                ? tenantBrandingService.obtenerBranding(tenantId)
                                : TenantBrandingDTO.DEFAULT;

                java.util.Map<String, Object> vars = new java.util.HashMap<>();
                vars.put("condominioNombre", branding.condominioNombre());
                vars.put("logoBase64", branding.logoBase64());
                vars.put("folioRecibo", folioRecibo);
                vars.put("casaNumero", casaNumero);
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
                vars.put("anioAnterior", anioAnterior);
                vars.put("anioActual", anioActual);
                vars.put("graficaComparativaSvg", graficaComparativaSvg);
                vars.put("limiteBase", limiteBase);
                vars.put("precioBase", precioBase);
                vars.put("consumoBaseM3", consumoBaseM3);
                vars.put("importeBase", importeBase);
                vars.put("precioExcedente", precioExcedente);
                vars.put("consumoExcedenteM3", consumoExcedenteM3);
                vars.put("importeExcedente", importeExcedente);
                vars.put("esPerdidaSubsidio", esPerdidaSubsidio);
                vars.put("modoCalculo", modo.name());
                vars.put("cuotaFija", cuotaFija);
                vars.put("cuotaAlcantarillado", cuotaAlcantarillado);
                vars.put("cuotaSaneamiento", cuotaSaneamiento);
                vars.put("cuotaMantenimientoRed", cuotaMantenimientoRed);
                vars.put("subtotalConsumo", lectura.getSubtotalConsumo());
                vars.put("montoTotal", lectura.getMontoTotal());
                vars.put("cargoEstatus", cargoEstatus);
                vars.put("cargoEstatusCss", cargoEstatusCss);
                vars.put("codigoBarras", "*" + folioRecibo.replace(" ", "") + "*");

                return pdfGeneratorService.generatePdfFromTemplate("pdf/recibo_agua_cea", vars);
        }

        private String construirSvgGraficaComparativaCea(
                        int anioAnterior,
                        int anioActual,
                        int mesActual,
                        Map<Integer, BigDecimal> prevYearMap,
                        Map<Integer, BigDecimal> currYearMap) {

                BigDecimal maxVal = BigDecimal.ZERO;
                for (BigDecimal v : prevYearMap.values()) {
                        if (v != null && v.compareTo(maxVal) > 0) {
                                maxVal = v;
                        }
                }
                for (Map.Entry<Integer, BigDecimal> e : currYearMap.entrySet()) {
                        if (e.getKey() <= mesActual && e.getValue() != null && e.getValue().compareTo(maxVal) > 0) {
                                maxVal = e.getValue();
                        }
                }

                int ceiling = (int) Math.ceil(maxVal.doubleValue() / 10.0) * 10;
                if (ceiling < 10) {
                        ceiling = 10;
                }
                int midScale = ceiling / 2;

                final double plotLeft = 28.0;
                final double plotRight = 650.0;
                final double plotTop = 14.0;
                final double plotBottom = 96.0;
                final double plotHeight = plotBottom - plotTop;
                final double slotWidth = (plotRight - plotLeft) / 12.0;
                final double barWidth = 16.0;
                final double barGap = 4.0;
                final double groupPadding = (slotWidth - (barWidth * 2.0 + barGap)) / 2.0;

                StringBuilder svg = new StringBuilder(2048);
                svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"660\" height=\"118\" viewBox=\"0 0 660 118\">");

                double midY = plotTop + (plotHeight / 2.0);
                svg.append(String.format(java.util.Locale.US,
                                "<line x1=\"%.1f\" y1=\"%.1f\" x2=\"%.1f\" y2=\"%.1f\" stroke=\"#cbd5e1\" stroke-width=\"1\" stroke-dasharray=\"3,3\"/>",
                                plotLeft, plotTop, plotRight, plotTop));
                svg.append(String.format(java.util.Locale.US,
                                "<line x1=\"%.1f\" y1=\"%.1f\" x2=\"%.1f\" y2=\"%.1f\" stroke=\"#cbd5e1\" stroke-width=\"1\" stroke-dasharray=\"3,3\"/>",
                                plotLeft, midY, plotRight, midY));
                svg.append(String.format(java.util.Locale.US,
                                "<line x1=\"%.1f\" y1=\"%.1f\" x2=\"%.1f\" y2=\"%.1f\" stroke=\"#475569\" stroke-width=\"1.2\"/>",
                                plotLeft, plotBottom, plotRight, plotBottom));
                svg.append(String.format(java.util.Locale.US,
                                "<line x1=\"%.1f\" y1=\"12.0\" x2=\"%.1f\" y2=\"%.1f\" stroke=\"#475569\" stroke-width=\"1.2\"/>",
                                plotLeft, plotLeft, plotBottom));

                svg.append(String.format(java.util.Locale.US,
                                "<text x=\"24\" y=\"%.1f\" text-anchor=\"end\" font-family=\"Helvetica, Arial, sans-serif\" font-size=\"7.5\" font-weight=\"600\" fill=\"#475569\">%d</text>",
                                plotTop + 3.0, ceiling));
                svg.append(String.format(java.util.Locale.US,
                                "<text x=\"24\" y=\"%.1f\" text-anchor=\"end\" font-family=\"Helvetica, Arial, sans-serif\" font-size=\"7.5\" font-weight=\"600\" fill=\"#475569\">%d</text>",
                                midY + 3.0, midScale));
                svg.append(String.format(java.util.Locale.US,
                                "<text x=\"24\" y=\"%.1f\" text-anchor=\"end\" font-family=\"Helvetica, Arial, sans-serif\" font-size=\"7.5\" font-weight=\"600\" fill=\"#475569\">0</text>",
                                plotBottom + 2.0));

                for (int mes = 1; mes <= 12; mes++) {
                        double slotX = plotLeft + ((mes - 1) * slotWidth);
                        double prevBarX = slotX + groupPadding;
                        double currBarX = prevBarX + barWidth + barGap;
                        double monthLabelX = slotX + (slotWidth / 2.0);

                        BigDecimal prevVal = prevYearMap.get(mes);
                        if (prevVal != null) {
                                appendSvgBar(svg, prevBarX, barWidth, plotBottom, plotHeight, ceiling, prevVal,
                                                "#94a3b8", "#64748b");
                        }

                        if (mes <= mesActual) {
                                BigDecimal currVal = currYearMap.get(mes);
                                if (currVal != null) {
                                        String fill = (mes == mesActual) ? "#055d85" : "#077fb3";
                                        String labelColor = (mes == mesActual) ? "#044a6b" : "#077fb3";
                                        appendSvgBar(svg, currBarX, barWidth, plotBottom, plotHeight, ceiling, currVal,
                                                        fill, labelColor);
                                }
                        }

                        svg.append(String.format(java.util.Locale.US,
                                        "<text x=\"%.2f\" y=\"110\" text-anchor=\"middle\" font-family=\"Helvetica, Arial, sans-serif\" font-size=\"8\" font-weight=\"%s\" fill=\"%s\">%s</text>",
                                        monthLabelX,
                                        (mes == mesActual) ? "700" : "600",
                                        (mes == mesActual) ? "#077fb3" : "#475569",
                                        MESES[mes - 1]));
                }

                svg.append("</svg>");
                return svg.toString();
        }

        private void appendSvgBar(
                        StringBuilder svg,
                        double x,
                        double width,
                        double plotBottom,
                        double plotHeight,
                        int ceiling,
                        BigDecimal val,
                        String fillColor,
                        String labelColor) {
                double v = Math.max(0.0, val.doubleValue());
                double barHeight = v > 0.0 ? Math.max(2.5, (v / ceiling) * plotHeight) : 1.5;
                double y = plotBottom - barHeight;
                svg.append(String.format(java.util.Locale.US,
                                "<rect x=\"%.2f\" y=\"%.2f\" width=\"%.1f\" height=\"%.2f\" fill=\"%s\"/>",
                                x, y, width, barHeight, fillColor));

                double labelY = Math.max(8.0, y - 2.0);
                String labelText = (val.stripTrailingZeros().scale() <= 0)
                                ? String.valueOf(val.intValue())
                                : val.setScale(1, RoundingMode.HALF_UP).toPlainString();
                svg.append(String.format(java.util.Locale.US,
                                "<text x=\"%.2f\" y=\"%.2f\" text-anchor=\"middle\" font-family=\"Helvetica, Arial, sans-serif\" font-size=\"6.2\" font-weight=\"700\" fill=\"%s\">%s</text>",
                                x + (width / 2.0), labelY, labelColor, labelText));
        }

        @Override
        @Transactional(readOnly = true)
        public byte[] generarPdfReciboAguaResidente(UUID lecturaId, String tenantId, UUID usuarioId, boolean esAdmin) {
                log.debug("Paso 1/2 - Validando acceso anti-BOLA y estatus aprobado para recibo PDF de residente. lecturaId={}, usuarioId={}",
                                lecturaId, usuarioId);

                LecturaAguaEntity lectura = lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

                if (!esAdmin) {
                        UUID casaId = lectura.getCasa() != null ? lectura.getCasa().getId() : null;
                        validarPertenenciaCasaResidente(tenantId, usuarioId, casaId);

                        if (lectura.getEstatus() != EstatusLecturaAgua.APROBADA) {
                                log.warn("Acceso denegado a recibo en estatus {} para residente usuarioId={}, lecturaId={}",
                                                lectura.getEstatus(), usuarioId, lecturaId);
                                throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND);
                        }
                }

                log.info("Paso 2/2 - Acceso autorizado para generación de recibo PDF de residente. lecturaId={}",
                                lecturaId);
                return generarPdfReciboAgua(lecturaId, tenantId);
        }

        @Override
        @Transactional(readOnly = true)
        public FileDownloadDTO descargarReciboGeneralResidente(
                        UUID lecturaId,
                        String tenantId,
                        UUID usuarioId,
                        boolean esAdmin,
                        String clientIp) {
                return descargarEvidenciaMacroResidente(lecturaId, true, tenantId, usuarioId, esAdmin, clientIp);
        }

        @Override
        @Transactional(readOnly = true)
        public FileDownloadDTO descargarFotoMacroResidente(
                        UUID lecturaId,
                        String tenantId,
                        UUID usuarioId,
                        boolean esAdmin,
                        String clientIp) {
                return descargarEvidenciaMacroResidente(lecturaId, false, tenantId, usuarioId, esAdmin, clientIp);
        }

        private FileDownloadDTO descargarEvidenciaMacroResidente(
                        UUID lecturaId,
                        boolean esReciboOficial,
                        String tenantId,
                        UUID usuarioId,
                        boolean esAdmin,
                        String clientIp) {
                String tipoEvidencia = esReciboOficial ? "recibo oficial CEA" : "foto del macro-medidor";
                log.debug("Paso 1/3 - Validando acceso anti-BOLA para {} de lecturaId={}, usuarioId={}",
                                tipoEvidencia, lecturaId, usuarioId);

                LecturaAguaEntity lectura = lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)
                                .orElseThrow(() -> new CondominioException(
                                                CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND));

                if (!esAdmin) {
                        UUID casaId = lectura.getCasa() != null ? lectura.getCasa().getId() : null;
                        validarPertenenciaCasaResidente(tenantId, usuarioId, casaId);

                        if (lectura.getEstatus() != EstatusLecturaAgua.APROBADA) {
                                log.warn("Acceso denegado a {} en estatus {} para residente usuarioId={}, lecturaId={}",
                                                tipoEvidencia, lectura.getEstatus(), usuarioId, lecturaId);
                                throw new CondominioException(CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND);
                        }
                }

                log.debug("Paso 2/3 - Resolviendo macro-medidor para período {}/{}",
                                lectura.getPeriodoMes(), lectura.getPeriodoAnio());
                MacroMedidorLecturaEntity macro = resolverMacroLecturaIndividual(lectura, tenantId);
                if (macro == null) {
                        throw new CondominioException(CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND);
                }

                String archivoUrl = esReciboOficial ? macro.getFotoReciboOficialUrl() : macro.getFotoMacroMedidorUrl();
                if (archivoUrl == null || archivoUrl.isBlank()) {
                        throw new CondominioException(CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND,
                                        "El período seleccionado aún no cuenta con " + tipoEvidencia + " adjunto.");
                }

                log.debug("Paso 3/3 - Descargando {} desde Storage. lecturaId={}, macroId={}",
                                tipoEvidencia, lecturaId, macro.getId());
                String usuarioRef = usuarioId != null ? usuarioId.toString() : "SYSTEM";
                String ipEfectiva = (clientIp != null && !clientIp.isBlank()) ? clientIp.trim() : "127.0.0.1";
                return fileStorageService.downloadFileByReference(archivoUrl, tenantId, usuarioRef, ipEfectiva);
        }

        private void validarPertenenciaCasaResidente(String tenantId, UUID usuarioId, UUID casaId) {
                if (casaId == null || usuarioId == null) {
                        throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
                }
                boolean autorizado = usuarioCasaRepository
                                .findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged())
                                .getContent()
                                .stream()
                                .filter(uc -> uc.getEstatusAprobacion() == EstatusAprobacion.APROBADO_ADMIN
                                                || uc.getEstatusAprobacion() == EstatusAprobacion.APROBADO_DUENO)
                                .anyMatch(uc -> uc.getCasa() != null && casaId.equals(uc.getCasa().getId()));

                if (!autorizado) {
                        log.warn("Bloqueo anti-IDOR/BOLA en Agua Residente: usuarioId={} intentó acceder a casaId={} en tenant={}",
                                        usuarioId, casaId, tenantId);
                        throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
                }
        }
}
