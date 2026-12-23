package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.TipoMovimientoInventarioDispositivo;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "inventario_dispositivos_movimientos",
        schema = "condominio"
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioDispositivoMovimientoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "inventario_id", nullable = false)
    private UUID inventarioId;

    @Column(name = "concepto_id", nullable = false)
    private UUID conceptoId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_movimiento", nullable = false, length = 30)
    private TipoMovimientoInventarioDispositivo tipoMovimiento;

    @Column(name = "cantidad", nullable = false)
    private Integer cantidad;

    @Column(name = "stock_fisico_anterior", nullable = false)
    private Integer stockFisicoAnterior;

    @Column(name = "stock_fisico_nuevo", nullable = false)
    private Integer stockFisicoNuevo;

    @Column(name = "stock_reservado_anterior", nullable = false)
    private Integer stockReservadoAnterior;

    @Column(name = "stock_reservado_nuevo", nullable = false)
    private Integer stockReservadoNuevo;

    @Column(name = "solicitud_id")
    private UUID solicitudId;

    @Column(name = "dispositivo_id")
    private UUID dispositivoId;

    @Column(name = "motivo", columnDefinition = "TEXT")
    private String motivo;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "created_by")
    private UUID createdBy;
}
