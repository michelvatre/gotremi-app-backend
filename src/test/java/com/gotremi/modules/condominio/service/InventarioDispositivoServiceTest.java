package com.gotremi.modules.condominio.service;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.DisponibilidadDispositivoDTO;
import com.gotremi.modules.condominio.dto.InventarioDispositivoConfigRequestDTO;
import com.gotremi.modules.condominio.dto.InventarioDispositivoResponseDTO;
import com.gotremi.modules.condominio.dto.InventarioMovimientoRequestDTO;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.entity.InventarioDispositivoEntity;
import com.gotremi.modules.condominio.entity.InventarioDispositivoMovimientoEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoMovimientoInventarioDispositivo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.repository.InventarioDispositivoMovimientoRepository;
import com.gotremi.modules.condominio.repository.InventarioDispositivoRepository;
import com.gotremi.modules.condominio.service.impl.InventarioDispositivoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventarioDispositivoServiceTest {

    @Mock
    private InventarioDispositivoRepository inventarioRepository;

    @Mock
    private InventarioDispositivoMovimientoRepository movimientoRepository;

    @Mock
    private CatalogoConceptoRepository conceptoRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private InventarioDispositivoServiceImpl inventarioService;

    private static final String TENANT_ID = "tenant-condo-1";
    private final UUID usuarioId = UUID.randomUUID();
    private CatalogoConceptoEntity conceptoPorton;
    private CatalogoConceptoEntity conceptoTagPeatonal;

    @BeforeEach
    void setUp() {
        conceptoPorton = CatalogoConceptoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .clave("CONTROL_PORTON")
                .nombre("CONTROL PORTON")
                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                .montoBase(BigDecimal.valueOf(300))
                .requiereInventario(true)
                .activo(true)
                .build();

        conceptoTagPeatonal = CatalogoConceptoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .clave("TAG_PEATONAL")
                .nombre("TAG PEATONAL")
                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                .montoBase(BigDecimal.valueOf(90))
                .requiereInventario(true)
                .activo(true)
                .build();
    }

    @Test
    @DisplayName("Listado dinámico: solo lista conceptos del catálogo con requiereInventario=true")
    void listarYConsultarDisponibilidad_SoloConceptosConRequiereInventarioTrue() {
        when(conceptoRepository.findByTenantIdAndRequiereInventarioTrueAndActivoTrueOrderByNombreAsc(TENANT_ID))
                .thenReturn(List.of(conceptoPorton, conceptoTagPeatonal));
        when(inventarioRepository.findByTenantId(TENANT_ID)).thenReturn(List.of());

        List<InventarioDispositivoResponseDTO> inv = inventarioService.listarInventario(TENANT_ID);
        assertEquals(2, inv.size());
        assertEquals(conceptoPorton.getId(), inv.get(0).conceptoId());
        assertEquals("CONTROL PORTON", inv.get(0).nombreConcepto());
        assertTrue(inv.get(0).agotado());

        List<DisponibilidadDispositivoDTO> disp = inventarioService.consultarDisponibilidad(TENANT_ID);
        assertEquals(2, disp.size());
        assertTrue(disp.stream().noneMatch(DisponibilidadDispositivoDTO::disponible));
    }

    @Test
    @DisplayName("Modo estricto: sin registro de inventario asume 0 disponibles y bloquea solicitud y alta directa")
    void modoEstricto_SinFilaInventario_BloqueaConErrDispSinStock() {
        when(conceptoRepository.findByTenantIdAndId(TENANT_ID, conceptoPorton.getId()))
                .thenReturn(Optional.of(conceptoPorton));
        when(inventarioRepository.findByTenantIdAndConceptoIdForUpdate(TENANT_ID, conceptoPorton.getId()))
                .thenReturn(Optional.empty());

        CondominioException exSol = assertThrows(CondominioException.class,
                () -> inventarioService.reservarStockPorSolicitud(
                        TENANT_ID, conceptoPorton.getId(), 1, UUID.randomUUID(), usuarioId));
        assertEquals(CondominioErrorCode.ERR_DISP_SIN_STOCK, exSol.getErrorCode());
        assertTrue(exSol.getMessage().contains("CONTROL PORTON"));

        CondominioException exDir = assertThrows(CondominioException.class,
                () -> inventarioService.descontarPorAsignacionDirecta(
                        TENANT_ID, conceptoPorton.getId(), UUID.randomUUID(), usuarioId));
        assertEquals(CondominioErrorCode.ERR_DISP_SIN_STOCK, exDir.getErrorCode());
    }

    @Test
    @DisplayName("Movimientos manuales: registra compra, rechaza movimientos de sistema y protege unidades reservadas")
    void registrarMovimientoManual_ValidaTipoYReservas() {
        UUID invId = UUID.randomUUID();
        InventarioDispositivoEntity inv = InventarioDispositivoEntity.builder()
                .id(invId)
                .tenantId(TENANT_ID)
                .conceptoId(conceptoTagPeatonal.getId())
                .stockFisico(4)
                .stockReservado(3)
                .stockMinimoAlerta(2)
                .controlarStock(true)
                .activo(true)
                .build();

        when(conceptoRepository.findByTenantIdAndId(TENANT_ID, conceptoTagPeatonal.getId()))
                .thenReturn(Optional.of(conceptoTagPeatonal));
        when(inventarioRepository.findByTenantIdAndConceptoIdForUpdate(TENANT_ID, conceptoTagPeatonal.getId()))
                .thenReturn(Optional.of(inv));
        when(inventarioRepository.save(any(InventarioDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(movimientoRepository.save(any(InventarioDispositivoMovimientoEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Rechaza tipo exclusivo del sistema
        CondominioException exTipo = assertThrows(CondominioException.class,
                () -> inventarioService.registrarMovimientoManual(
                        conceptoTagPeatonal.getId(),
                        new InventarioMovimientoRequestDTO(TipoMovimientoInventarioDispositivo.SALIDA_ENTREGA, 1, "Manual"),
                        TENANT_ID,
                        usuarioId));
        assertEquals(CondominioErrorCode.ERR_DISP_INVENTARIO_INVALIDO, exTipo.getErrorCode());

        // Rechaza ajuste negativo que bajaría de las 3 unidades reservadas (4 - 2 = 2 < 3)
        CondominioException exReserva = assertThrows(CondominioException.class,
                () -> inventarioService.registrarMovimientoManual(
                        conceptoTagPeatonal.getId(),
                        new InventarioMovimientoRequestDTO(TipoMovimientoInventarioDispositivo.AJUSTE_NEGATIVO, 2, "Pérdida"),
                        TENANT_ID,
                        usuarioId));
        assertEquals(CondominioErrorCode.ERR_DISP_INVENTARIO_INVALIDO, exReserva.getErrorCode());

        // Permite ENTRADA_COMPRA (+6 -> 10 físico, 7 disponible)
        InventarioDispositivoResponseDTO res = inventarioService.registrarMovimientoManual(
                conceptoTagPeatonal.getId(),
                new InventarioMovimientoRequestDTO(TipoMovimientoInventarioDispositivo.ENTRADA_COMPRA, 6, "Factura F-100"),
                TENANT_ID,
                usuarioId);
        assertEquals(10, res.stockFisico());
        assertEquals(3, res.stockReservado());
        assertEquals(7, res.stockDisponible());
        verify(movimientoRepository, times(1)).save(any(InventarioDispositivoMovimientoEntity.class));
    }

    @Test
    @DisplayName("Ciclo reserva -> alerta stock bajo -> entrega -> liberación por cancelación")
    void cicloCompletoReservaEntregaYAlertas() {
        InventarioDispositivoEntity inv = InventarioDispositivoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .conceptoId(conceptoPorton.getId())
                .stockFisico(3)
                .stockReservado(0)
                .stockMinimoAlerta(2)
                .controlarStock(true)
                .activo(true)
                .build();

        when(conceptoRepository.findByTenantIdAndId(TENANT_ID, conceptoPorton.getId()))
                .thenReturn(Optional.of(conceptoPorton));
        when(inventarioRepository.findByTenantIdAndConceptoIdForUpdate(TENANT_ID, conceptoPorton.getId()))
                .thenReturn(Optional.of(inv));
        when(inventarioRepository.save(any(InventarioDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(movimientoRepository.save(any(InventarioDispositivoMovimientoEntity.class))).thenAnswer(i -> i.getArgument(0));

        // 1. Juan reserva 2 -> queda 1 disponible (<= umbral 2) -> alerta WARNING
        UUID solJuan = UUID.randomUUID();
        inventarioService.reservarStockPorSolicitud(TENANT_ID, conceptoPorton.getId(), 2, solJuan, usuarioId);
        assertEquals(2, inv.getStockReservado());
        assertEquals(1, inv.getStockDisponible());

        // 2. David intenta reservar 2 -> solo hay 1 -> ERR_DISP_SIN_STOCK
        CondominioException exDavid = assertThrows(CondominioException.class,
                () -> inventarioService.reservarStockPorSolicitud(
                        TENANT_ID, conceptoPorton.getId(), 2, UUID.randomUUID(), usuarioId));
        assertEquals(CondominioErrorCode.ERR_DISP_SIN_STOCK, exDavid.getErrorCode());

        // 3. David reserva el último (1) -> quedan 0 disponibles -> alerta ERROR (agotado)
        UUID solDavid = UUID.randomUUID();
        inventarioService.reservarStockPorSolicitud(TENANT_ID, conceptoPorton.getId(), 1, solDavid, usuarioId);
        assertEquals(3, inv.getStockReservado());
        assertEquals(0, inv.getStockDisponible());

        // 4. Se cancela solicitud de David -> libera 1 reserva (disponible vuelve a 1)
        inventarioService.liberarReservaPorCancelacion(
                TENANT_ID, conceptoPorton.getId(), 1, solDavid, usuarioId, "Desistió");
        assertEquals(2, inv.getStockReservado());
        assertEquals(1, inv.getStockDisponible());

        // 5. Se entrega solicitud de Juan (2) -> fisico baja de 3 a 1, reservado baja de 2 a 0, disponible sigue en 1
        inventarioService.consumirReservaPorEntrega(
                TENANT_ID, conceptoPorton.getId(), 2, solJuan, usuarioId);
        assertEquals(1, inv.getStockFisico());
        assertEquals(0, inv.getStockReservado());
        assertEquals(1, inv.getStockDisponible());

        ArgumentCaptor<NotificationRequestDTO> notifCaptor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
        verify(notificationService, times(2)).sendNotification(notifCaptor.capture(), eq(TENANT_ID), eq("SYSTEM"));
        List<NotificationRequestDTO> alertas = notifCaptor.getAllValues();

        assertEquals(TipoNotificacion.WARNING.name(), alertas.get(0).getTipo());
        assertEquals(CodigoEventoNotificacion.INVENTARIO_DISPOSITIVO_STOCK_BAJO.name(), alertas.get(0).getMetadatos().get("codigoEvento"));
        assertEquals(conceptoPorton.getId().toString(), alertas.get(0).getMetadatos().get("conceptoId"));
        assertEquals("/accesos/gestion?tab=inventario", alertas.get(0).getMetadatos().get("accionUrl"));

        assertEquals(TipoNotificacion.ERROR.name(), alertas.get(1).getTipo());
        assertEquals(Boolean.TRUE, alertas.get(1).getMetadatos().get("agotado"));
    }

    @Test
    @DisplayName("Concepto con requiereInventario=false o controlarStock=false omite validación de existencias")
    void requiereInventarioFalse_YControlarStockFalse_OmitenBloqueo() {
        CatalogoConceptoEntity servicioReprogramacion = CatalogoConceptoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .clave("REPROGRAMACION_CONTROL")
                .nombre("Reprogramación de Control")
                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                .montoBase(BigDecimal.valueOf(50))
                .requiereInventario(false)
                .activo(true)
                .build();

        when(conceptoRepository.findByTenantIdAndId(TENANT_ID, servicioReprogramacion.getId()))
                .thenReturn(Optional.of(servicioReprogramacion));

        assertDoesNotThrow(() -> inventarioService.reservarStockPorSolicitud(
                TENANT_ID, servicioReprogramacion.getId(), 3, UUID.randomUUID(), usuarioId));
        verify(inventarioRepository, never()).findByTenantIdAndConceptoIdForUpdate(any(), eq(servicioReprogramacion.getId()));

        // También probar controlarStock = false
        InventarioDispositivoEntity invBajoPedido = InventarioDispositivoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .conceptoId(conceptoPorton.getId())
                .stockFisico(0)
                .stockReservado(0)
                .stockMinimoAlerta(0)
                .controlarStock(false)
                .activo(true)
                .build();
        when(conceptoRepository.findByTenantIdAndId(TENANT_ID, conceptoPorton.getId()))
                .thenReturn(Optional.of(conceptoPorton));
        when(inventarioRepository.findByTenantIdAndConceptoIdForUpdate(TENANT_ID, conceptoPorton.getId()))
                .thenReturn(Optional.of(invBajoPedido));
        when(inventarioRepository.save(any(InventarioDispositivoEntity.class))).thenAnswer(i -> i.getArgument(0));

        InventarioDispositivoResponseDTO cfg = inventarioService.configurarInventario(
                conceptoPorton.getId(),
                new InventarioDispositivoConfigRequestDTO(0, false, true, "Bajo pedido"),
                TENANT_ID,
                usuarioId);
        assertFalse(cfg.controlarStock());
        assertDoesNotThrow(() -> inventarioService.reservarStockPorSolicitud(
                TENANT_ID, conceptoPorton.getId(), 5, UUID.randomUUID(), usuarioId));
        verify(movimientoRepository, never()).save(any());
    }
}
