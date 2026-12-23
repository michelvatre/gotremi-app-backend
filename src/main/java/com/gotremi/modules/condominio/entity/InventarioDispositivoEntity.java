package com.gotremi.modules.condominio.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "inventario_dispositivos",
        schema = "condominio",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_inventario_disp_tenant_concepto", columnNames = {"tenant_id", "concepto_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventarioDispositivoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "concepto_id", nullable = false)
    private UUID conceptoId;

    @Column(name = "stock_fisico", nullable = false)
    @Builder.Default
    private Integer stockFisico = 0;

    @Column(name = "stock_reservado", nullable = false)
    @Builder.Default
    private Integer stockReservado = 0;

    @Column(name = "stock_minimo_alerta", nullable = false)
    @Builder.Default
    private Integer stockMinimoAlerta = 3;

    @Column(name = "controlar_stock", nullable = false)
    @Builder.Default
    private Boolean controlarStock = true;

    @Column(name = "activo", nullable = false)
    @Builder.Default
    private Boolean activo = true;

    @Column(name = "notas", columnDefinition = "TEXT")
    private String notas;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Transient
    public int getStockDisponible() {
        int fisico = stockFisico != null ? stockFisico : 0;
        int reservado = stockReservado != null ? stockReservado : 0;
        return Math.max(0, fisico - reservado);
    }
}
