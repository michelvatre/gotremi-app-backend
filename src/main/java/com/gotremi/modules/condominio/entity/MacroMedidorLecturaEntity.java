package com.gotremi.modules.condominio.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "macro_medidores_lecturas",
        schema = "condominio",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_macro_medidor_periodo", columnNames = {"tenant_id", "periodo_anio", "periodo_mes"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MacroMedidorLecturaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "periodo_anio", nullable = false)
    private Integer periodoAnio;

    @Column(name = "periodo_mes", nullable = false)
    private Integer periodoMes;

    @Column(name = "fecha_lectura", nullable = false)
    private LocalDate fechaLectura;

    @Column(name = "lectura_anterior_m3", nullable = false, precision = 12, scale = 2)
    private BigDecimal lecturaAnteriorM3;

    @Column(name = "lectura_actual_m3", nullable = false, precision = 12, scale = 2)
    private BigDecimal lecturaActualM3;

    @Column(name = "consumo_total_m3", nullable = false, precision = 12, scale = 2)
    private BigDecimal consumoTotalM3;

    @Column(name = "monto_recibo_oficial", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoReciboOficial;

    @Column(name = "costo_promedio_m3", nullable = false, precision = 10, scale = 4)
    private BigDecimal costoPromedioM3;

    @Column(name = "foto_macro_medidor_url", columnDefinition = "TEXT")
    private String fotoMacroMedidorUrl;

    @Column(name = "foto_recibo_oficial_url", columnDefinition = "TEXT")
    private String fotoReciboOficialUrl;

    @Column(name = "suma_consumo_casas_m3", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal sumaConsumoCasasM3 = BigDecimal.ZERO;

    @Column(name = "diferencia_m3_fuga", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal diferenciaM3Fuga = BigDecimal.ZERO;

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
