package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.MovimientoCajaRequestDTO;
import com.gotremi.modules.condominio.dto.MovimientoCajaResponseDTO;
import com.gotremi.modules.condominio.dto.ResumenFinancieroCajaDTO;
import com.gotremi.modules.condominio.dto.TraspasoCajaRequestDTO;
import com.gotremi.modules.condominio.entity.MovimientoCajaCondominioEntity;
import com.gotremi.modules.condominio.enums.FondoCaja;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.MovimientoCajaCondominioRepository;
import com.gotremi.modules.condominio.service.CajaCondominioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CajaCondominioServiceImpl implements CajaCondominioService {

    private final MovimientoCajaCondominioRepository cajaRepository;
    private final FileStorageService fileStorageService;

    @Override
    @Transactional
    public MovimientoCajaResponseDTO registrarMovimiento(MovimientoCajaRequestDTO request, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Validando registro de movimiento de caja. tenantId={}, tipo={}, monto={}",
                tenantId, request.getTipoMovimiento(), request.getMonto());

        if (request.getMonto() == null || request.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_CAJA_MONTO_INVALIDO);
        }

        OffsetDateTime fecha = request.getFechaMovimiento() != null ? request.getFechaMovimiento() : OffsetDateTime.now();

        FondoCaja fondo = request.getFondo() != null ? request.getFondo() : FondoCaja.BANCO;
        log.debug("Paso 2/3 - Creando entidad de movimiento de caja. fondo={}", fondo);
        MovimientoCajaCondominioEntity entity = MovimientoCajaCondominioEntity.builder()
                .tenantId(tenantId)
                .tipoMovimiento(request.getTipoMovimiento())
                .fondo(fondo)
                .esTraspaso(false)
                .categoria(request.getCategoria().trim())
                .concepto(request.getConcepto().trim())
                .monto(request.getMonto())
                .fechaMovimiento(fecha)
                .pagoId(request.getPagoId())
                .proveedorNombre(request.getProveedorNombre() != null ? request.getProveedorNombre().trim() : null)
                .facturaFolio(request.getFacturaFolio() != null ? request.getFacturaFolio().trim() : null)
                .facturaXmlUrl(request.getFacturaXmlUrl())
                .facturaPdfUrl(request.getFacturaPdfUrl())
                .usuarioRegistroId(usuarioId)
                .createdBy(usuarioId)
                .build();

        MovimientoCajaCondominioEntity saved = cajaRepository.save(entity);
        log.info("Paso 3/3 - Movimiento de caja registrado exitosamente. id={}, tenantId={}, monto={}", saved.getId(), tenantId, saved.getMonto());

        return toDTO(saved);
    }

    @Override
    @Transactional
    public List<MovimientoCajaResponseDTO> registrarTraspaso(TraspasoCajaRequestDTO request, String tenantId, UUID usuarioId) {
        if (request.getFondoOrigen() == null || request.getFondoDestino() == null
                || request.getFondoOrigen() == request.getFondoDestino()) {
            throw new CondominioException(CondominioErrorCode.ERR_CAJA_TRASPASO_INVALIDO);
        }
        if (request.getMonto() == null || request.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_CAJA_MONTO_INVALIDO);
        }

        BigDecimal saldoOrigen = calcularSaldoFondo(tenantId, request.getFondoOrigen());
        if (saldoOrigen.compareTo(request.getMonto()) < 0) {
            log.warn("Traspaso rechazado por saldo insuficiente en {}. saldoDisponible={}, montoSolicitado={}",
                    request.getFondoOrigen(), saldoOrigen, request.getMonto());
            throw new CondominioException(CondominioErrorCode.ERR_CAJA_SALDO_FONDO_INSUFICIENTE);
        }

        UUID grupoId = UUID.randomUUID();
        OffsetDateTime fecha = request.getFechaMovimiento() != null ? request.getFechaMovimiento() : OffsetDateTime.now();
        String concepto = request.getConcepto().trim();
        String pdfUrl = (request.getComprobantePdfUrl() != null && !request.getComprobantePdfUrl().isBlank())
                ? request.getComprobantePdfUrl().trim()
                : null;

        MovimientoCajaCondominioEntity salida = MovimientoCajaCondominioEntity.builder()
                .tenantId(tenantId)
                .tipoMovimiento(TipoMovimientoCaja.EGRESO)
                .fondo(request.getFondoOrigen())
                .esTraspaso(true)
                .traspasoGrupoId(grupoId)
                .categoria("TRASPASO_ENTRE_FONDOS")
                .concepto(concepto + " (Salida " + request.getFondoOrigen() + " → " + request.getFondoDestino() + ")")
                .monto(request.getMonto())
                .fechaMovimiento(fecha)
                .facturaPdfUrl(pdfUrl)
                .usuarioRegistroId(usuarioId)
                .createdBy(usuarioId)
                .build();

        MovimientoCajaCondominioEntity entrada = MovimientoCajaCondominioEntity.builder()
                .tenantId(tenantId)
                .tipoMovimiento(TipoMovimientoCaja.INGRESO)
                .fondo(request.getFondoDestino())
                .esTraspaso(true)
                .traspasoGrupoId(grupoId)
                .categoria("TRASPASO_ENTRE_FONDOS")
                .concepto(concepto + " (Entrada " + request.getFondoOrigen() + " → " + request.getFondoDestino() + ")")
                .monto(request.getMonto())
                .fechaMovimiento(fecha)
                .facturaPdfUrl(pdfUrl)
                .usuarioRegistroId(usuarioId)
                .createdBy(usuarioId)
                .build();

        MovimientoCajaCondominioEntity savedSalida = cajaRepository.save(salida);
        MovimientoCajaCondominioEntity savedEntrada = cajaRepository.save(entrada);

        log.info("Traspaso interno registrado exitosamente. grupoId={}, origen={}, destino={}, monto={}, tenantId={}",
                grupoId, request.getFondoOrigen(), request.getFondoDestino(), request.getMonto(), tenantId);
        return List.of(toDTO(savedSalida), toDTO(savedEntrada));
    }

    @Override
    @Transactional
    public MovimientoCajaResponseDTO actualizarMovimiento(UUID id, MovimientoCajaRequestDTO request, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Localizando movimiento de caja para actualización. id={}, tenantId={}", id, tenantId);

        MovimientoCajaCondominioEntity entity = cajaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CAJA_NOT_FOUND));

        log.debug("Paso 2/3 - Validando restricciones de integridad en movimiento de caja.");
        if (Boolean.TRUE.equals(entity.getEsTraspaso())) {
            throw new CondominioException(CondominioErrorCode.ERR_CAJA_TRASPASO_NO_EDITABLE);
        }
        if (entity.getPagoId() != null) {
            boolean cambioMonto = request.getMonto() != null && entity.getMonto().compareTo(request.getMonto()) != 0;
            boolean cambioTipo = request.getTipoMovimiento() != null && entity.getTipoMovimiento() != request.getTipoMovimiento();
            if (cambioMonto || cambioTipo) {
                log.warn("Fallo de negocio: No se puede modificar el monto o tipo de un movimiento generado por conciliación de pago. pagoId={}", entity.getPagoId());
                throw new CondominioException(CondominioErrorCode.ERR_CAJA_PAGO_VINCULADO);
            }
        }

        if (request.getMonto() != null && request.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_CAJA_MONTO_INVALIDO);
        }

        if (request.getTipoMovimiento() != null) {
            entity.setTipoMovimiento(request.getTipoMovimiento());
        }
        if (request.getFondo() != null && entity.getPagoId() == null) {
            entity.setFondo(request.getFondo());
        }
        if (request.getCategoria() != null && !request.getCategoria().isBlank()) {
            entity.setCategoria(request.getCategoria().trim());
        }
        if (request.getConcepto() != null && !request.getConcepto().isBlank()) {
            entity.setConcepto(request.getConcepto().trim());
        }
        if (request.getMonto() != null) {
            entity.setMonto(request.getMonto());
        }
        if (request.getFechaMovimiento() != null) {
            entity.setFechaMovimiento(request.getFechaMovimiento());
        }
        if (request.getProveedorNombre() != null) {
            entity.setProveedorNombre(request.getProveedorNombre().trim());
        }
        if (request.getFacturaFolio() != null) {
            entity.setFacturaFolio(request.getFacturaFolio().trim());
        }
        String prevXml = entity.getFacturaXmlUrl();
        String prevPdf = entity.getFacturaPdfUrl();
        String newXml = prevXml;
        String newPdf = prevPdf;

        if (request.getFacturaXmlUrl() != null) {
            newXml = request.getFacturaXmlUrl().isBlank() ? null : request.getFacturaXmlUrl().trim();
            entity.setFacturaXmlUrl(newXml);
        }
        if (request.getFacturaPdfUrl() != null) {
            newPdf = request.getFacturaPdfUrl().isBlank() ? null : request.getFacturaPdfUrl().trim();
            entity.setFacturaPdfUrl(newPdf);
        }
        entity.setUpdatedBy(usuarioId);

        log.debug("Paso 3/3 - Guardando cambios del movimiento de caja.");
        MovimientoCajaCondominioEntity saved = cajaRepository.save(entity);
        cajaRepository.flush();

        if (prevXml != null && !prevXml.isBlank() && !Objects.equals(prevXml, newXml)) {
            programarLimpiezaStoragePostCommit(prevXml, tenantId, usuarioId);
        }
        if (prevPdf != null && !prevPdf.isBlank() && !Objects.equals(prevPdf, newPdf)) {
            programarLimpiezaStoragePostCommit(prevPdf, tenantId, usuarioId);
        }

        log.info("Movimiento de caja actualizado exitosamente. id={}, concepto={}", saved.getId(), saved.getConcepto());

        return toDTO(saved);
    }

    @Override
    @Transactional
    public void eliminarMovimiento(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Localizando movimiento de caja para eliminación. id={}, tenantId={}", id, tenantId);

        MovimientoCajaCondominioEntity entity = cajaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CAJA_NOT_FOUND));

        log.debug("Paso 2/3 - Validando que el movimiento no provenga de una conciliación de pago.");
        if (entity.getPagoId() != null) {
            log.warn("Fallo de negocio: No se puede eliminar un movimiento generado por conciliación de pago. pagoId={}", entity.getPagoId());
            throw new CondominioException(CondominioErrorCode.ERR_CAJA_PAGO_VINCULADO);
        }

        if (entity.getTraspasoGrupoId() != null) {
            List<MovimientoCajaCondominioEntity> grupo = cajaRepository
                    .findByTenantIdAndTraspasoGrupoId(tenantId, entity.getTraspasoGrupoId());
            Set<String> urlsALimpiar = new LinkedHashSet<>();
            for (MovimientoCajaCondominioEntity m : grupo) {
                if (m.getFacturaXmlUrl() != null && !m.getFacturaXmlUrl().isBlank()) {
                    urlsALimpiar.add(m.getFacturaXmlUrl());
                }
                if (m.getFacturaPdfUrl() != null && !m.getFacturaPdfUrl().isBlank()) {
                    urlsALimpiar.add(m.getFacturaPdfUrl());
                }
            }
            cajaRepository.deleteAll(grupo);
            cajaRepository.flush();
            urlsALimpiar.forEach(url -> programarLimpiezaStoragePostCommit(url, tenantId, usuarioId));
            log.info("Traspaso interno eliminado completamente (ambos asientos). grupoId={}, tenantId={}, usuarioEjecutor={}",
                    entity.getTraspasoGrupoId(), tenantId, usuarioId);
            return;
        }

        String prevXml = entity.getFacturaXmlUrl();
        String prevPdf = entity.getFacturaPdfUrl();

        log.debug("Paso 3/3 - Eliminando movimiento de caja del ledger.");
        cajaRepository.delete(entity);
        cajaRepository.flush();

        if (prevXml != null && !prevXml.isBlank()) {
            programarLimpiezaStoragePostCommit(prevXml, tenantId, usuarioId);
        }
        if (prevPdf != null && !prevPdf.isBlank()) {
            programarLimpiezaStoragePostCommit(prevPdf, tenantId, usuarioId);
        }

        log.info("Movimiento de caja eliminado exitosamente. id={}, tenantId={}, usuarioEjecutor={}", id, tenantId, usuarioId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MovimientoCajaResponseDTO> listarMovimientos(
            TipoMovimientoCaja tipo,
            FondoCaja fondo,
            String categoria,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            String search,
            String tenantId,
            Pageable pageable) {
        log.debug("Listando movimientos de caja con filtros. tenantId={}, tipo={}, fondo={}, categoria={}, fechaInicio={}, fechaFin={}, search={}, page={}",
                tenantId, tipo, fondo, categoria, fechaInicio, fechaFin, search, pageable.getPageNumber());

        OffsetDateTime desde = (fechaInicio != null) ? fechaInicio.atStartOfDay().atOffset(ZoneOffset.UTC) : null;
        OffsetDateTime hasta = (fechaFin != null) ? fechaFin.atTime(LocalTime.MAX).atOffset(ZoneOffset.UTC) : null;

        String categoriaFilter = (categoria != null && !categoria.isBlank()) ? categoria.trim() : null;
        String searchFilter = (search != null && !search.isBlank()) ? search.trim() : null;

        Page<MovimientoCajaCondominioEntity> page = cajaRepository.findWithFilters(tenantId, tipo, fondo, categoriaFilter, desde, hasta, searchFilter, pageable);
        return page.map(this::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public MovimientoCajaResponseDTO obtenerMovimientoPorId(UUID id, String tenantId) {
        log.debug("Consultando movimiento de caja por id. id={}, tenantId={}", id, tenantId);
        MovimientoCajaCondominioEntity entity = cajaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CAJA_NOT_FOUND));
        return toDTO(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumenFinancieroCajaDTO obtenerResumenFinanciero(LocalDate fechaInicio, LocalDate fechaFin, String tenantId) {
        log.debug("Calculando resumen financiero de caja para tenant={}, fechaInicio={}, fechaFin={}", tenantId, fechaInicio, fechaFin);

        BigDecimal ingresos;
        BigDecimal egresos;
        long totalMovimientos;

        if (fechaInicio != null || fechaFin != null) {
            OffsetDateTime desde = (fechaInicio != null) ? fechaInicio.atStartOfDay().atOffset(ZoneOffset.UTC) : LocalDate.of(1970, 1, 1).atStartOfDay().atOffset(ZoneOffset.UTC);
            OffsetDateTime hasta = (fechaFin != null) ? fechaFin.atTime(LocalTime.MAX).atOffset(ZoneOffset.UTC) : LocalDate.now().plusYears(100).atTime(LocalTime.MAX).atOffset(ZoneOffset.UTC);

            ingresos = cajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(tenantId, TipoMovimientoCaja.INGRESO, desde, hasta);
            egresos = cajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(tenantId, TipoMovimientoCaja.EGRESO, desde, hasta);
            totalMovimientos = cajaRepository.countByTenantIdAndFechas(tenantId, desde, hasta);
        } else {
            ingresos = cajaRepository.sumMontoByTenantIdAndTipoMovimiento(tenantId, TipoMovimientoCaja.INGRESO);
            egresos = cajaRepository.sumMontoByTenantIdAndTipoMovimiento(tenantId, TipoMovimientoCaja.EGRESO);
            totalMovimientos = cajaRepository.countByTenantId(tenantId);
        }

        if (ingresos == null) ingresos = BigDecimal.ZERO;
        if (egresos == null) egresos = BigDecimal.ZERO;

        BigDecimal balance = ingresos.subtract(egresos);
        BigDecimal saldoBanco = calcularSaldoFondo(tenantId, FondoCaja.BANCO);
        BigDecimal saldoCajaChica = calcularSaldoFondo(tenantId, FondoCaja.CAJA_CHICA);

        return ResumenFinancieroCajaDTO.builder()
                .totalIngresos(ingresos)
                .totalEgresos(egresos)
                .balanceDisponible(balance)
                .saldoBanco(saldoBanco)
                .saldoCajaChica(saldoCajaChica)
                .totalMovimientos(totalMovimientos)
                .fechaInicio(fechaInicio)
                .fechaFin(fechaFin)
                .fechaCorte(OffsetDateTime.now())
                .build();
    }

    private BigDecimal calcularSaldoFondo(String tenantId, FondoCaja fondo) {
        BigDecimal ing = cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(
                tenantId, fondo, TipoMovimientoCaja.INGRESO);
        BigDecimal egr = cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(
                tenantId, fondo, TipoMovimientoCaja.EGRESO);
        if (ing == null) ing = BigDecimal.ZERO;
        if (egr == null) egr = BigDecimal.ZERO;
        return ing.subtract(egr);
    }

    private void programarLimpiezaStoragePostCommit(String archivoUrl, String tenantId, UUID usuarioId) {
        if (archivoUrl == null || archivoUrl.isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    limpiarArchivoStorage(archivoUrl, tenantId, usuarioId);
                }
            });
        } else {
            limpiarArchivoStorage(archivoUrl, tenantId, usuarioId);
        }
    }

    private void limpiarArchivoStorage(String archivoUrl, String tenantId, UUID usuarioId) {
        if (archivoUrl == null || archivoUrl.isBlank()) {
            return;
        }
        try {
            fileStorageService.deleteFileByUrl(
                    archivoUrl,
                    true,
                    tenantId,
                    usuarioId != null ? usuarioId.toString() : "SYSTEM",
                    "127.0.0.1");
        } catch (Exception e) {
            log.warn("No se pudo eliminar archivo de factura en storage ({}): {}", archivoUrl, e.getMessage());
        }
    }

    private MovimientoCajaResponseDTO toDTO(MovimientoCajaCondominioEntity entity) {
        return MovimientoCajaResponseDTO.builder()
                .id(entity.getId())
                .tipoMovimiento(entity.getTipoMovimiento())
                .fondo(entity.getFondo() != null ? entity.getFondo() : FondoCaja.BANCO)
                .esTraspaso(Boolean.TRUE.equals(entity.getEsTraspaso()))
                .traspasoGrupoId(entity.getTraspasoGrupoId())
                .categoria(entity.getCategoria())
                .concepto(entity.getConcepto())
                .monto(entity.getMonto())
                .fechaMovimiento(entity.getFechaMovimiento())
                .pagoId(entity.getPagoId())
                .proveedorNombre(entity.getProveedorNombre())
                .facturaFolio(entity.getFacturaFolio())
                .facturaXmlUrl(entity.getFacturaXmlUrl())
                .facturaPdfUrl(entity.getFacturaPdfUrl())
                .usuarioRegistroId(entity.getUsuarioRegistroId())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
