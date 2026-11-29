package com.gotremi.modules.condominio.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "amenidades",
        schema = "condominio"
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AmenidadEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "descripcion", columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "costo_reserva", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal costoReserva = BigDecimal.ZERO;

    @Column(name = "deposito_garantia", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal depositoGarantia = BigDecimal.ZERO;

    @Column(name = "capacidad_maxima_personas")
    private Integer capacidadMaximaPersonas;

    @Column(name = "reglamento_pdf_url", columnDefinition = "TEXT")
    private String reglamentoPdfUrl;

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
