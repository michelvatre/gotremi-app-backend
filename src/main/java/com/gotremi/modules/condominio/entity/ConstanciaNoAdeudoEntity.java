package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.EstatusConstanciaNoAdeudo;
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
        name = "constancias_no_adeudo",
        schema = "condominio",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_constancia_folio", columnNames = {"folio"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConstanciaNoAdeudoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "casa_id", nullable = false)
    private CasaEntity casa;

    @Column(name = "usuario_solicitante_id", nullable = false)
    private UUID usuarioSolicitanteId;

    @Column(name = "folio", length = 60)
    private String folio;

    @Column(name = "nombre_propietario", length = 200)
    private String nombrePropietario;

    @Column(name = "motivo_solicitud", length = 300)
    private String motivoSolicitud;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 35)
    @Builder.Default
    private EstatusConstanciaNoAdeudo estatus = EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "firmante_id")
    private ConstanciaFirmanteEntity firmante;

    @Column(name = "firmante_nombre_snapshot", length = 150)
    private String firmanteNombreSnapshot;

    @Column(name = "firmante_cargo_snapshot", length = 150)
    private String firmanteCargoSnapshot;

    @Column(name = "firma_imagen_url_snapshot", columnDefinition = "TEXT")
    private String firmaImagenUrlSnapshot;

    @Column(name = "cuerpo_renderizado_snapshot", columnDefinition = "TEXT")
    private String cuerpoRenderizadoSnapshot;

    @Column(name = "pie_pagina_snapshot", columnDefinition = "TEXT")
    private String piePaginaSnapshot;

    @Column(name = "fecha_emision")
    private LocalDate fechaEmision;

    @Column(name = "fecha_corte")
    private LocalDate fechaCorte;

    @Column(name = "costo_expedicion", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal costoExpedicion = BigDecimal.ZERO;

    @Column(name = "cargo_casa_id")
    private UUID cargoCasaId;

    @Column(name = "aprobado_por_usuario_id")
    private UUID aprobadoPorUsuarioId;

    @Column(name = "fecha_aprobacion")
    private OffsetDateTime fechaAprobacion;

    @Column(name = "motivo_rechazo_cancelacion", columnDefinition = "TEXT")
    private String motivoRechazoCancelacion;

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
