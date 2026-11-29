package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.EstatusReserva;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "reservas_amenidad",
        schema = "condominio",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_amenidad_fecha_horario", columnNames = {"tenant_id", "amenidad_id", "fecha_evento", "hora_inicio", "hora_fin"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReservaAmenidadEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "amenidad_id", nullable = false)
    private AmenidadEntity amenidad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "casa_id", nullable = false)
    private CasaEntity casa;

    @Column(name = "usuario_solicitante_id", nullable = false)
    private UUID usuarioSolicitanteId;

    @Column(name = "fecha_evento", nullable = false)
    private LocalDate fechaEvento;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fin", nullable = false)
    private LocalTime horaFin;

    @Column(name = "motivo_evento", length = 255)
    private String motivoEvento;

    @Column(name = "costo_reserva", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal costoReserva = BigDecimal.ZERO;

    @Column(name = "deposito_garantia", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal depositoGarantia = BigDecimal.ZERO;

    @Column(name = "monto_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoTotal;

    @Column(name = "cargo_casa_id")
    private UUID cargoCasaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 30)
    @Builder.Default
    private EstatusReserva estatus = EstatusReserva.PENDIENTE_APROBACION;

    @Column(name = "aprobado_por_usuario_id")
    private UUID aprobadoPorUsuarioId;

    @Column(name = "fecha_aprobacion")
    private OffsetDateTime fechaAprobacion;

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
