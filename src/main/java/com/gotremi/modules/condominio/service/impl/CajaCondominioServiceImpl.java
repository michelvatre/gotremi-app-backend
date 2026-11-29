package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.MovimientoCajaRequestDTO;
import com.gotremi.modules.condominio.dto.MovimientoCajaResponseDTO;
import com.gotremi.modules.condominio.dto.ResumenFinancieroCajaDTO;
import com.gotremi.modules.condominio.entity.MovimientoCajaCondominioEntity;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CajaCondominioServiceImpl implements CajaCondominioService {

    private final MovimientoCajaCondominioRepository cajaRepository;

    @Override
    @Transactional
    public MovimientoCajaResponseDTO registrarMovimiento(MovimientoCajaRequestDTO request, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Validando registro de movimiento de caja. tenantId={}, tipo={}, monto={}",
                tenantId, request.getTipoMovimiento(), request.getMonto());

        if (request.getMonto() == null || request.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_CAJA_MONTO_INVALIDO);
        }

        OffsetDateTime fecha = request.getFechaMovimiento() != null ? request.getFechaMovimiento() : OffsetDateTime.now();

        log.debug("Paso 2/3 - Creando entidad de movimiento de caja.");
        MovimientoCajaCondominioEntity entity = MovimientoCajaCondominioEntity.builder()
                .tenantId(tenantId)
                .tipoMovimiento(request.getTipoMovimiento())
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
    public MovimientoCajaResponseDTO actualizarMovimiento(UUID id, MovimientoCajaRequestDTO request, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Localizando movimiento de caja para actualización. id={}, tenantId={}", id, tenantId);

        MovimientoCajaCondominioEntity entity = cajaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CAJA_NOT_FOUND));

        log.debug("Paso 2/3 - Validando restricciones de integridad en movimiento de caja.");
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
        if (request.getFacturaXmlUrl() != null) {
            entity.setFacturaXmlUrl(request.getFacturaXmlUrl());
        }
        if (request.getFacturaPdfUrl() != null) {
            entity.setFacturaPdfUrl(request.getFacturaPdfUrl());
        }
        entity.setUpdatedBy(usuarioId);

        log.debug("Paso 3/3 - Guardando cambios del movimiento de caja.");
        MovimientoCajaCondominioEntity saved = cajaRepository.save(entity);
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

        log.debug("Paso 3/3 - Eliminando movimiento de caja del ledger.");
        cajaRepository.delete(entity);
        log.info("Movimiento de caja eliminado exitosamente. id={}, tenantId={}, usuarioEjecutor={}", id, tenantId, usuarioId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MovimientoCajaResponseDTO> listarMovimientos(TipoMovimientoCaja tipo, String categoria, LocalDate fechaInicio, LocalDate fechaFin, String tenantId, Pageable pageable) {
        log.debug("Listando movimientos de caja con filtros. tenantId={}, tipo={}, categoria={}, fechaInicio={}, fechaFin={}, page={}",
                tenantId, tipo, categoria, fechaInicio, fechaFin, pageable.getPageNumber());

        OffsetDateTime desde = (fechaInicio != null) ? fechaInicio.atStartOfDay().atOffset(ZoneOffset.UTC) : null;
        OffsetDateTime hasta = (fechaFin != null) ? fechaFin.atTime(LocalTime.MAX).atOffset(ZoneOffset.UTC) : null;

        String categoriaFilter = (categoria != null && !categoria.isBlank()) ? categoria.trim() : null;

        Page<MovimientoCajaCondominioEntity> page = cajaRepository.findWithFilters(tenantId, tipo, categoriaFilter, desde, hasta, pageable);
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

        return ResumenFinancieroCajaDTO.builder()
                .totalIngresos(ingresos)
                .totalEgresos(egresos)
                .balanceDisponible(balance)
                .totalMovimientos(totalMovimientos)
                .fechaInicio(fechaInicio)
                .fechaFin(fechaFin)
                .fechaCorte(OffsetDateTime.now())
                .build();
    }

    private MovimientoCajaResponseDTO toDTO(MovimientoCajaCondominioEntity entity) {
        return MovimientoCajaResponseDTO.builder()
                .id(entity.getId())
                .tipoMovimiento(entity.getTipoMovimiento())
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
