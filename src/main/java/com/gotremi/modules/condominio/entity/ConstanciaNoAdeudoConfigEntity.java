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
        name = "constancia_no_adeudo_config",
        schema = "condominio",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_constancia_config_tenant", columnNames = {"tenant_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConstanciaNoAdeudoConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "razon_social", nullable = false, length = 250)
    private String razonSocial;

    @Column(name = "rfc", length = 20)
    private String rfc;

    @Column(name = "domicilio_fiscal", length = 400)
    private String domicilioFiscal;

    @Column(name = "ciudad_estado", nullable = false, length = 150)
    @Builder.Default
    private String ciudadEstado = "Santiago de Querétaro, Querétaro";

    @Column(name = "telefono_contacto", length = 50)
    private String telefonoContacto;

    @Column(name = "correo_contacto", length = 150)
    private String correoContacto;

    @Column(name = "titulo_documento", nullable = false, length = 150)
    @Builder.Default
    private String tituloDocumento = "CONSTANCIA DE NO ADEUDO";

    @Column(name = "cuerpo_plantilla", nullable = false, columnDefinition = "TEXT")
    private String cuerpoPlantilla;

    @Column(name = "pie_pagina", columnDefinition = "TEXT")
    private String piePagina;

    @Column(name = "costo_expedicion", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal costoExpedicion = BigDecimal.ZERO;

    @Column(name = "url_base_verificacion", length = 300)
    private String urlBaseVerificacion;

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
