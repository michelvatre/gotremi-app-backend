package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.ModoCalculoTarifaAgua;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "tarifas_agua_config",
        schema = "condominio"
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TarifaAguaConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "nombre_tarifa", nullable = false, length = 100)
    private String nombreTarifa;

    @Column(name = "precio_m3_base", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal precioM3Base = BigDecimal.valueOf(15.00);

    @Column(name = "cuota_fija_mantenimiento", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal cuotaFijaMantenimiento = BigDecimal.ZERO;

    @Column(name = "cuota_alcantarillado", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal cuotaAlcantarillado = BigDecimal.ZERO;

    @Column(name = "cuota_saneamiento", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal cuotaSaneamiento = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "modo_calculo", nullable = false, length = 30)
    @Builder.Default
    private ModoCalculoTarifaAgua modoCalculo = ModoCalculoTarifaAgua.ESCALONADO;

    @Column(name = "precio_m3_excedente", precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal precioM3Excedente = BigDecimal.ZERO;

    @Column(name = "limite_m3_base", precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal limiteM3Base = BigDecimal.valueOf(20.00);

    @Column(name = "activo", nullable = false)
    @Builder.Default
    private Boolean activo = true;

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
}
