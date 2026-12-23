package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.DisponibilidadDispositivoDTO;
import com.gotremi.modules.condominio.dto.InventarioDispositivoConfigRequestDTO;
import com.gotremi.modules.condominio.dto.InventarioDispositivoResponseDTO;
import com.gotremi.modules.condominio.dto.InventarioMovimientoRequestDTO;
import com.gotremi.modules.condominio.dto.InventarioMovimientoResponseDTO;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.entity.InventarioDispositivoEntity;
import com.gotremi.modules.condominio.entity.InventarioDispositivoMovimientoEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.TipoMovimientoInventarioDispositivo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.repository.InventarioDispositivoMovimientoRepository;
import com.gotremi.modules.condominio.repository.InventarioDispositivoRepository;
import com.gotremi.modules.condominio.service.InventarioDispositivoService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventarioDispositivoServiceImpl implements InventarioDispositivoService {

    private static final int DEFAULT_STOCK_MINIMO_ALERTA = 3;
    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");
    private static final Set<TipoMovimientoInventarioDispositivo> MOVIMIENTOS_MANUALES_PERMITIDOS = Set.of(
            TipoMovimientoInventarioDispositivo.ENTRADA_COMPRA,
            TipoMovimientoInventarioDispositivo.AJUSTE_POSITIVO,
            TipoMovimientoInventarioDispositivo.AJUSTE_NEGATIVO,
            TipoMovimientoInventarioDispositivo.DEVOLUCION_STOCK
    );

    private final InventarioDispositivoRepository inventarioRepository;
    private final InventarioDispositivoMovimientoRepository movimientoRepository;
    private final CatalogoConceptoRepository conceptoRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional(readOnly = true)
    public List<InventarioDispositivoResponseDTO> listarInventario(String tenantId) {
        log.debug("Paso 1/1 - Consultando inventario dinámico por conceptos con requiereInventario=true en tenant={}", tenantId);
        List<CatalogoConceptoEntity> conceptos = conceptoRepository
                .findByTenantIdAndRequiereInventarioTrueAndActivoTrueOrderByNombreAsc(tenantId);
        Map<UUID, InventarioDispositivoEntity> mapaPorConcepto = mapearInventarioPorConcepto(tenantId);

        return conceptos.stream()
                .map(concepto -> toInventarioResponseDTO(
                        concepto,
                        mapaPorConcepto.getOrDefault(concepto.getId(), crearVistaDefault(concepto.getId()))))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DisponibilidadDispositivoDTO> consultarDisponibilidad(String tenantId) {
        log.debug("Paso 1/1 - Consultando disponibilidad dinámica por conceptos en tenant={}", tenantId);
        List<CatalogoConceptoEntity> conceptos = conceptoRepository
                .findByTenantIdAndRequiereInventarioTrueAndActivoTrueOrderByNombreAsc(tenantId);
        Map<UUID, InventarioDispositivoEntity> mapaPorConcepto = mapearInventarioPorConcepto(tenantId);

        return conceptos.stream()
                .map(concepto -> construirDisponibilidadDTO(concepto, mapaPorConcepto.get(concepto.getId())))
                .toList();
    }

    @Override
    @Transactional
    public InventarioDispositivoResponseDTO configurarInventario(
            UUID conceptoId,
            InventarioDispositivoConfigRequestDTO dto,
            String tenantId,
            UUID usuarioId) {
        log.debug("Paso 1/2 - Validando concepto y configurando inventario. tenant={}, conceptoId={}, minimoAlerta={}, controlarStock={}",
                tenantId, conceptoId, dto.stockMinimoAlerta(), dto.controlarStock());

        CatalogoConceptoEntity concepto = obtenerConceptoInventariable(tenantId, conceptoId);

        InventarioDispositivoEntity entity = inventarioRepository
                .findByTenantIdAndConceptoIdForUpdate(tenantId, conceptoId)
                .orElseGet(() -> InventarioDispositivoEntity.builder()
                        .tenantId(tenantId)
                        .conceptoId(conceptoId)
                        .stockFisico(0)
                        .stockReservado(0)
                        .createdBy(usuarioId)
                        .build());

        entity.setStockMinimoAlerta(dto.stockMinimoAlerta());
        entity.setControlarStock(dto.controlarStock());
        if (dto.activo() != null) {
            entity.setActivo(dto.activo());
        }
        entity.setNotas(dto.notas() != null ? dto.notas().trim() : null);
        entity.setUpdatedBy(usuarioId);

        InventarioDispositivoEntity saved = inventarioRepository.save(entity);
        log.info("Paso 2/2 - Configuración de inventario guardada. id={}, concepto={}, stockDisponible={}",
                saved.getId(), concepto.getNombre(), saved.getStockDisponible());
        return toInventarioResponseDTO(concepto, saved);
    }

    @Override
    @Transactional
    public InventarioDispositivoResponseDTO registrarMovimientoManual(
            UUID conceptoId,
            InventarioMovimientoRequestDTO dto,
            String tenantId,
            UUID usuarioId) {
        log.debug("Paso 1/3 - Validando movimiento manual de inventario. tenant={}, conceptoId={}, movimiento={}, cantidad={}",
                tenantId, conceptoId, dto.tipoMovimiento(), dto.cantidad());

        if (!MOVIMIENTOS_MANUALES_PERMITIDOS.contains(dto.tipoMovimiento())) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_INVENTARIO_INVALIDO,
                    "El tipo de movimiento '" + dto.tipoMovimiento() + "' es exclusivo de operaciones automáticas del sistema.");
        }

        CatalogoConceptoEntity concepto = obtenerConceptoInventariable(tenantId, conceptoId);

        boolean esSalida = dto.tipoMovimiento() == TipoMovimientoInventarioDispositivo.AJUSTE_NEGATIVO;
        InventarioDispositivoEntity inv = inventarioRepository
                .findByTenantIdAndConceptoIdForUpdate(tenantId, conceptoId)
                .orElseGet(() -> {
                    if (esSalida) {
                        throw new CondominioException(CondominioErrorCode.ERR_DISP_INVENTARIO_INVALIDO,
                                "No existe stock registrado para realizar un ajuste negativo de " + concepto.getNombre() + ".");
                    }
                    return InventarioDispositivoEntity.builder()
                            .tenantId(tenantId)
                            .conceptoId(conceptoId)
                            .stockFisico(0)
                            .stockReservado(0)
                            .stockMinimoAlerta(DEFAULT_STOCK_MINIMO_ALERTA)
                            .controlarStock(true)
                            .activo(true)
                            .createdBy(usuarioId)
                            .build();
                });

        int fisicoAnterior = inv.getStockFisico();
        int reservadoAnterior = inv.getStockReservado();
        int cantidad = dto.cantidad();
        int fisicoNuevo = esSalida ? fisicoAnterior - cantidad : fisicoAnterior + cantidad;

        if (fisicoNuevo < reservadoAnterior) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_INVENTARIO_INVALIDO,
                    String.format("No se puede reducir el stock físico a %d porque existen %d unidades reservadas en solicitudes activas.",
                            fisicoNuevo, reservadoAnterior));
        }

        log.debug("Paso 2/3 - Actualizando stock físico {} -> {} para concepto={}",
                fisicoAnterior, fisicoNuevo, concepto.getNombre());
        inv.setStockFisico(fisicoNuevo);
        inv.setUpdatedBy(usuarioId);
        InventarioDispositivoEntity saved = inventarioRepository.save(inv);

        registrarKardex(saved, dto.tipoMovimiento(), cantidad,
                fisicoAnterior, fisicoNuevo, reservadoAnterior, reservadoAnterior,
                null, null, dto.motivo().trim(), usuarioId);

        if (esSalida) {
            evaluarYNotificarStockBajo(saved, concepto, tenantId);
        }

        log.info("Paso 3/3 - Movimiento manual registrado en kardex. concepto={}, nuevoFisico={}, disponible={}",
                concepto.getNombre(), saved.getStockFisico(), saved.getStockDisponible());
        return toInventarioResponseDTO(concepto, saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InventarioMovimientoResponseDTO> listarMovimientos(
            UUID conceptoId,
            TipoMovimientoInventarioDispositivo tipoMovimiento,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            Pageable pageable) {
        log.debug("Consultando kardex de inventario. tenant={}, conceptoId={}, mov={}", tenantId, conceptoId, tipoMovimiento);

        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                    "La fechaDesde no puede ser posterior a fechaHasta.");
        }

        Specification<InventarioDispositivoMovimientoEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));

            if (conceptoId != null) {
                predicates.add(cb.equal(root.get("conceptoId"), conceptoId));
            }
            if (tipoMovimiento != null) {
                predicates.add(cb.equal(root.get("tipoMovimiento"), tipoMovimiento));
            }
            if (fechaDesde != null) {
                OffsetDateTime desde = fechaDesde.atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), desde));
            }
            if (fechaHasta != null) {
                OffsetDateTime hastaExclusivo = fechaHasta.plusDays(1).atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
                predicates.add(cb.lessThan(root.get("createdAt"), hastaExclusivo));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Map<UUID, CatalogoConceptoEntity> conceptosPorId = new HashMap<>();
        for (CatalogoConceptoEntity c : conceptoRepository.findByTenantIdAndActivoTrueOrderByNombreAsc(tenantId)) {
            conceptosPorId.put(c.getId(), c);
        }

        return movimientoRepository.findAll(spec, pageable).map(mov -> {
            CatalogoConceptoEntity c = conceptosPorId.get(mov.getConceptoId());
            if (c == null && mov.getConceptoId() != null) {
                c = conceptoRepository.findByTenantIdAndId(tenantId, mov.getConceptoId()).orElse(null);
                if (c != null) {
                    conceptosPorId.put(c.getId(), c);
                }
            }
            return toMovimientoResponseDTO(mov, c);
        });
    }

    @Override
    @Transactional
    public void reservarStockPorSolicitud(
            String tenantId,
            UUID conceptoId,
            int cantidad,
            UUID solicitudId,
            UUID usuarioId) {
        if (cantidad <= 0 || conceptoId == null) {
            return;
        }
        CatalogoConceptoEntity concepto = conceptoRepository.findByTenantIdAndId(tenantId, conceptoId).orElse(null);
        if (concepto != null && !Boolean.TRUE.equals(concepto.getRequiereInventario())) {
            log.debug("El concepto '{}' tiene requiereInventario=false; se omite reserva.", concepto.getNombre());
            return;
        }
        String nombreConcepto = concepto != null ? concepto.getNombre() : "Dispositivo";

        log.debug("Paso 1/2 - Validando y reservando stock para solicitud. tenant={}, conceptoId={}, cantidad={}",
                tenantId, conceptoId, cantidad);

        InventarioDispositivoEntity inv = inventarioRepository
                .findByTenantIdAndConceptoIdForUpdate(tenantId, conceptoId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_SIN_STOCK,
                        construirMensajeSinStock(nombreConcepto, 0)));

        if (!Boolean.TRUE.equals(inv.getActivo())) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_SIN_STOCK,
                    "El dispositivo '" + nombreConcepto
                            + "' se encuentra deshabilitado temporalmente. Comunícate con la Administración.");
        }

        if (!Boolean.TRUE.equals(inv.getControlarStock())) {
            log.debug("Control de stock desactivado para '{}' en tenant={}; se permite solicitud sin reserva.",
                    nombreConcepto, tenantId);
            return;
        }

        int disponible = inv.getStockDisponible();
        if (disponible < cantidad) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_SIN_STOCK,
                    construirMensajeSinStock(nombreConcepto, disponible));
        }

        int fisico = inv.getStockFisico();
        int reservadoAnterior = inv.getStockReservado();
        int reservadoNuevo = reservadoAnterior + cantidad;

        inv.setStockReservado(reservadoNuevo);
        inv.setUpdatedBy(usuarioId);
        InventarioDispositivoEntity saved = inventarioRepository.save(inv);

        registrarKardex(saved, TipoMovimientoInventarioDispositivo.RESERVA_SOLICITUD, cantidad,
                fisico, fisico, reservadoAnterior, reservadoNuevo,
                solicitudId, null, "Reserva automática al registrar solicitud", usuarioId);

        evaluarYNotificarStockBajo(saved, concepto, tenantId);
        log.info("Paso 2/2 - Stock reservado exitosamente. concepto={}, reservado={}->{}, disponible={}",
                nombreConcepto, reservadoAnterior, reservadoNuevo, saved.getStockDisponible());
    }

    @Override
    @Transactional
    public void consumirReservaPorEntrega(
            String tenantId,
            UUID conceptoId,
            int cantidad,
            UUID solicitudId,
            UUID usuarioId) {
        if (cantidad <= 0 || conceptoId == null) {
            return;
        }
        inventarioRepository.findByTenantIdAndConceptoIdForUpdate(tenantId, conceptoId)
                .ifPresent(inv -> {
                    if (!Boolean.TRUE.equals(inv.getControlarStock())) {
                        return;
                    }
                    int fisicoAnterior = inv.getStockFisico();
                    int reservadoAnterior = inv.getStockReservado();

                    int aLiberarReserva = Math.min(reservadoAnterior, cantidad);
                    int reservadoNuevo = reservadoAnterior - aLiberarReserva;
                    int salidaFisica = Math.min(fisicoAnterior, cantidad);
                    int fisicoNuevo = Math.max(reservadoNuevo, fisicoAnterior - salidaFisica);

                    if (fisicoNuevo == fisicoAnterior && reservadoNuevo == reservadoAnterior) {
                        return;
                    }

                    inv.setStockFisico(fisicoNuevo);
                    inv.setStockReservado(reservadoNuevo);
                    inv.setUpdatedBy(usuarioId);
                    InventarioDispositivoEntity saved = inventarioRepository.save(inv);

                    registrarKardex(saved, TipoMovimientoInventarioDispositivo.SALIDA_ENTREGA, cantidad,
                            fisicoAnterior, fisicoNuevo, reservadoAnterior, reservadoNuevo,
                            solicitudId, null, "Salida física por entrega de solicitud", usuarioId);
                    log.info("Salida de inventario por entrega. conceptoId={}, fisico={}->{}, reservado={}->{}",
                            conceptoId, fisicoAnterior, fisicoNuevo, reservadoAnterior, reservadoNuevo);
                });
    }

    @Override
    @Transactional
    public void liberarReservaPorCancelacion(
            String tenantId,
            UUID conceptoId,
            int cantidad,
            UUID solicitudId,
            UUID usuarioId,
            String motivo) {
        if (cantidad <= 0 || conceptoId == null) {
            return;
        }
        inventarioRepository.findByTenantIdAndConceptoIdForUpdate(tenantId, conceptoId)
                .ifPresent(inv -> {
                    if (!Boolean.TRUE.equals(inv.getControlarStock())) {
                        return;
                    }
                    int reservadoAnterior = inv.getStockReservado();
                    int aLiberar = Math.min(reservadoAnterior, cantidad);
                    if (aLiberar <= 0) {
                        return;
                    }
                    int fisico = inv.getStockFisico();
                    int reservadoNuevo = reservadoAnterior - aLiberar;

                    inv.setStockReservado(reservadoNuevo);
                    inv.setUpdatedBy(usuarioId);
                    InventarioDispositivoEntity saved = inventarioRepository.save(inv);

                    String motivoKardex = (motivo != null && !motivo.isBlank())
                            ? "Liberación de reserva: " + motivo.trim()
                            : "Liberación de reserva por rechazo o cancelación de solicitud";
                    registrarKardex(saved, TipoMovimientoInventarioDispositivo.LIBERACION_RESERVA, aLiberar,
                            fisico, fisico, reservadoAnterior, reservadoNuevo,
                            solicitudId, null, motivoKardex, usuarioId);
                    log.info("Reserva liberada en inventario. conceptoId={}, reservado={}->{}, disponible={}",
                            conceptoId, reservadoAnterior, reservadoNuevo, saved.getStockDisponible());
                });
    }

    @Override
    @Transactional
    public void descontarPorAsignacionDirecta(
            String tenantId,
            UUID conceptoId,
            UUID dispositivoId,
            UUID usuarioId) {
        if (conceptoId == null) {
            return;
        }
        CatalogoConceptoEntity concepto = conceptoRepository.findByTenantIdAndId(tenantId, conceptoId).orElse(null);
        if (concepto != null && !Boolean.TRUE.equals(concepto.getRequiereInventario())) {
            return;
        }
        String nombreConcepto = concepto != null ? concepto.getNombre() : "Dispositivo";

        InventarioDispositivoEntity inv = inventarioRepository
                .findByTenantIdAndConceptoIdForUpdate(tenantId, conceptoId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_SIN_STOCK,
                        "No hay existencias suficientes de " + nombreConcepto
                                + " (disponibles: 0). Registra una entrada de stock antes de asignar o desmarca el descuento de inventario."));

        if (!Boolean.TRUE.equals(inv.getControlarStock())) {
            return;
        }

        int disponible = inv.getStockDisponible();
        if (disponible < 1) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_SIN_STOCK,
                    "No hay existencias disponibles de " + nombreConcepto
                            + " para asignación directa (físico: " + inv.getStockFisico()
                            + ", reservado: " + inv.getStockReservado() + ").");
        }

        int fisicoAnterior = inv.getStockFisico();
        int fisicoNuevo = fisicoAnterior - 1;
        int reservado = inv.getStockReservado();

        inv.setStockFisico(fisicoNuevo);
        inv.setUpdatedBy(usuarioId);
        InventarioDispositivoEntity saved = inventarioRepository.save(inv);

        registrarKardex(saved, TipoMovimientoInventarioDispositivo.SALIDA_ASIGNACION_DIRECTA, 1,
                fisicoAnterior, fisicoNuevo, reservado, reservado,
                null, dispositivoId, "Asignación directa de dispositivo físico a vivienda", usuarioId);

        evaluarYNotificarStockBajo(saved, concepto, tenantId);
        log.info("Stock descontado por asignación directa. concepto={}, fisico={}->{}, disponible={}",
                nombreConcepto, fisicoAnterior, fisicoNuevo, saved.getStockDisponible());
    }

    private CatalogoConceptoEntity obtenerConceptoInventariable(String tenantId, UUID conceptoId) {
        CatalogoConceptoEntity concepto = conceptoRepository.findByTenantIdAndId(tenantId, conceptoId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));
        if (!Boolean.TRUE.equals(concepto.getRequiereInventario())) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_INVENTARIO_INVALIDO,
                    "El concepto '" + concepto.getNombre() + "' no tiene habilitado el control de inventario (requiereInventario=false).");
        }
        return concepto;
    }

    private void registrarKardex(
            InventarioDispositivoEntity inv,
            TipoMovimientoInventarioDispositivo tipoMovimiento,
            int cantidad,
            int fisicoAnterior,
            int fisicoNuevo,
            int reservadoAnterior,
            int reservadoNuevo,
            UUID solicitudId,
            UUID dispositivoId,
            String motivo,
            UUID usuarioId) {
        InventarioDispositivoMovimientoEntity mov = InventarioDispositivoMovimientoEntity.builder()
                .tenantId(inv.getTenantId())
                .inventarioId(inv.getId())
                .conceptoId(inv.getConceptoId())
                .tipoMovimiento(tipoMovimiento)
                .cantidad(cantidad)
                .stockFisicoAnterior(fisicoAnterior)
                .stockFisicoNuevo(fisicoNuevo)
                .stockReservadoAnterior(reservadoAnterior)
                .stockReservadoNuevo(reservadoNuevo)
                .solicitudId(solicitudId)
                .dispositivoId(dispositivoId)
                .motivo(motivo)
                .createdBy(usuarioId)
                .build();
        movimientoRepository.save(mov);
    }

    private void evaluarYNotificarStockBajo(
            InventarioDispositivoEntity inv,
            CatalogoConceptoEntity concepto,
            String tenantId) {
        if (notificationService == null || inv == null || !Boolean.TRUE.equals(inv.getControlarStock())) {
            return;
        }
        int disponible = inv.getStockDisponible();
        int minimo = inv.getStockMinimoAlerta() != null ? inv.getStockMinimoAlerta() : DEFAULT_STOCK_MINIMO_ALERTA;
        if (disponible > minimo) {
            return;
        }

        try {
            boolean agotado = disponible == 0;
            String nombreConcepto = concepto != null ? concepto.getNombre() : "Dispositivo";
            String claveConcepto = concepto != null ? concepto.getClave() : "";
            String titulo = agotado
                    ? "¡Stock agotado: " + nombreConcepto + "!"
                    : "Stock bajo: " + nombreConcepto;
            String contenido = agotado
                    ? String.format(
                            "Se agotaron las existencias disponibles de %s (0 disponibles, %d en almacén / %d reservadas). Los residentes no podrán solicitar este concepto hasta reabastecer.",
                            nombreConcepto, inv.getStockFisico(), inv.getStockReservado())
                    : String.format(
                            "Quedan solo %d unidad(es) disponible(s) de %s (umbral mínimo configurado: %d). Considera realizar compra.",
                            disponible, nombreConcepto, minimo);

            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.INVENTARIO_DISPOSITIVO_STOCK_BAJO.name());
            metadatos.put("inventarioId", inv.getId() != null ? inv.getId().toString() : "");
            metadatos.put("conceptoId", inv.getConceptoId() != null ? inv.getConceptoId().toString() : "");
            metadatos.put("claveConcepto", claveConcepto);
            metadatos.put("nombreConcepto", nombreConcepto);
            metadatos.put("stockFisico", inv.getStockFisico());
            metadatos.put("stockReservado", inv.getStockReservado());
            metadatos.put("stockDisponible", disponible);
            metadatos.put("stockMinimoAlerta", minimo);
            metadatos.put("agotado", agotado);
            metadatos.put("accionUrl", "/accesos/gestion?tab=inventario");
            metadatos.put("accionTexto", "Gestionar Inventario");
            metadatos.put("accionTipo", "NAVIGATE");

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo(titulo)
                    .contenido(contenido)
                    .tipo(agotado ? TipoNotificacion.ERROR.name() : TipoNotificacion.WARNING.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(null)
                    .rolDestino("ADMIN")
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            notificationService.sendNotification(notif, tenantId, "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo despachar alerta de stock bajo para conceptoId={} en tenant={}: {}",
                    inv.getConceptoId(), tenantId, e.getMessage());
        }
    }

    private Map<UUID, InventarioDispositivoEntity> mapearInventarioPorConcepto(String tenantId) {
        List<InventarioDispositivoEntity> registros = inventarioRepository.findByTenantId(tenantId);
        Map<UUID, InventarioDispositivoEntity> mapa = new HashMap<>();
        for (InventarioDispositivoEntity item : registros) {
            if (item.getConceptoId() != null) {
                mapa.put(item.getConceptoId(), item);
            }
        }
        return mapa;
    }

    private InventarioDispositivoEntity crearVistaDefault(UUID conceptoId) {
        return InventarioDispositivoEntity.builder()
                .conceptoId(conceptoId)
                .stockFisico(0)
                .stockReservado(0)
                .stockMinimoAlerta(DEFAULT_STOCK_MINIMO_ALERTA)
                .controlarStock(true)
                .activo(true)
                .build();
    }

    private DisponibilidadDispositivoDTO construirDisponibilidadDTO(
            CatalogoConceptoEntity concepto,
            InventarioDispositivoEntity inv) {
        if (inv == null) {
            return DisponibilidadDispositivoDTO.builder()
                    .conceptoId(concepto.getId())
                    .claveConcepto(concepto.getClave())
                    .nombreConcepto(concepto.getNombre())
                    .montoBase(concepto.getMontoBase())
                    .controlarStock(true)
                    .disponible(false)
                    .cantidadDisponible(0)
                    .mensajeDisponibilidad("Sin existencias disponibles. Comunícate con la Administración.")
                    .build();
        }
        if (!Boolean.TRUE.equals(inv.getActivo())) {
            return DisponibilidadDispositivoDTO.builder()
                    .conceptoId(concepto.getId())
                    .claveConcepto(concepto.getClave())
                    .nombreConcepto(concepto.getNombre())
                    .montoBase(concepto.getMontoBase())
                    .controlarStock(inv.getControlarStock())
                    .disponible(false)
                    .cantidadDisponible(0)
                    .mensajeDisponibilidad("Temporalmente no disponible. Comunícate con la Administración.")
                    .build();
        }
        if (!Boolean.TRUE.equals(inv.getControlarStock())) {
            return DisponibilidadDispositivoDTO.builder()
                    .conceptoId(concepto.getId())
                    .claveConcepto(concepto.getClave())
                    .nombreConcepto(concepto.getNombre())
                    .montoBase(concepto.getMontoBase())
                    .controlarStock(false)
                    .disponible(true)
                    .cantidadDisponible(null)
                    .mensajeDisponibilidad("Disponible bajo pedido")
                    .build();
        }
        int disponible = inv.getStockDisponible();
        return DisponibilidadDispositivoDTO.builder()
                .conceptoId(concepto.getId())
                .claveConcepto(concepto.getClave())
                .nombreConcepto(concepto.getNombre())
                .montoBase(concepto.getMontoBase())
                .controlarStock(true)
                .disponible(disponible > 0)
                .cantidadDisponible(disponible)
                .mensajeDisponibilidad(disponible > 0
                        ? disponible + " disponible(s)"
                        : "Sin existencias disponibles. Comunícate con la Administración.")
                .build();
    }

    private InventarioDispositivoResponseDTO toInventarioResponseDTO(
            CatalogoConceptoEntity concepto,
            InventarioDispositivoEntity inv) {
        int disponible = inv.getStockDisponible();
        int minimo = inv.getStockMinimoAlerta() != null ? inv.getStockMinimoAlerta() : DEFAULT_STOCK_MINIMO_ALERTA;
        boolean controlar = Boolean.TRUE.equals(inv.getControlarStock());
        return InventarioDispositivoResponseDTO.builder()
                .id(inv.getId())
                .conceptoId(concepto.getId())
                .claveConcepto(concepto.getClave())
                .nombreConcepto(concepto.getNombre())
                .tipoCargo(concepto.getTipoCargo())
                .montoBase(concepto.getMontoBase())
                .stockFisico(inv.getStockFisico())
                .stockReservado(inv.getStockReservado())
                .stockDisponible(disponible)
                .stockMinimoAlerta(minimo)
                .enAlertaStockBajo(controlar && disponible <= minimo)
                .agotado(controlar && disponible == 0)
                .controlarStock(controlar)
                .activo(Boolean.TRUE.equals(inv.getActivo()))
                .notas(inv.getNotas())
                .updatedAt(inv.getUpdatedAt())
                .build();
    }

    private InventarioMovimientoResponseDTO toMovimientoResponseDTO(
            InventarioDispositivoMovimientoEntity mov,
            CatalogoConceptoEntity concepto) {
        return InventarioMovimientoResponseDTO.builder()
                .id(mov.getId())
                .inventarioId(mov.getInventarioId())
                .conceptoId(mov.getConceptoId())
                .claveConcepto(concepto != null ? concepto.getClave() : null)
                .nombreConcepto(concepto != null ? concepto.getNombre() : null)
                .tipoMovimiento(mov.getTipoMovimiento())
                .cantidad(mov.getCantidad())
                .stockFisicoAnterior(mov.getStockFisicoAnterior())
                .stockFisicoNuevo(mov.getStockFisicoNuevo())
                .stockReservadoAnterior(mov.getStockReservadoAnterior())
                .stockReservadoNuevo(mov.getStockReservadoNuevo())
                .solicitudId(mov.getSolicitudId())
                .dispositivoId(mov.getDispositivoId())
                .motivo(mov.getMotivo())
                .createdAt(mov.getCreatedAt())
                .createdBy(mov.getCreatedBy())
                .build();
    }

    private String construirMensajeSinStock(String nombreConcepto, int disponibles) {
        return String.format(
                "No hay existencias suficientes de %s (disponibles: %d). Comunícate con la Administración.",
                nombreConcepto, disponibles);
    }
}
