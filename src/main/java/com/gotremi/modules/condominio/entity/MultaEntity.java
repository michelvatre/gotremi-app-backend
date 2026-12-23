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
        name = "multas",
        schema = "condominio"
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MultaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "casa_id", nullable = false)
    private CasaEntity casa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "concepto_id")
    private CatalogoConceptoEntity catalogoConcepto;

    @Column(name = "categoria_multa", nullable = false, length = 50)
    private String categoriaMulta;

    @Column(name = "motivo", nullable = false, columnDefinition = "TEXT")
    private String motivo;

    @Column(name = "monto", nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "fecha_incidencia", nullable = false)
    private OffsetDateTime fechaIncidencia;

    @Column(name = "evidencia_imagen_url", columnDefinition = "TEXT")
    private String evidenciaImagenUrl;

    @Column(name = "evidencia_documento_url", columnDefinition = "TEXT")
    private String evidenciaDocumentoUrl;

    @Column(name = "cargo_casa_id")
    private UUID cargoCasaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 30)
    @Builder.Default
    private com.gotremi.modules.condominio.enums.EstatusMulta estatus = com.gotremi.modules.condominio.enums.EstatusMulta.PENDIENTE_PAGO;

    @Column(name = "motivo_cancelacion", columnDefinition = "TEXT")
    private String motivoCancelacion;

    @Column(name = "fecha_cancelacion")
    private OffsetDateTime fechaCancelacion;

    @Column(name = "cancelado_por_usuario_id")
    private UUID canceladoPorUsuarioId;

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
