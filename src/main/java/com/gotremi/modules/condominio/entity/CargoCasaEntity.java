package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "cargos_casa", schema = "condominio")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CargoCasaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "casa_id", nullable = false)
    private CasaEntity casa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "concepto_id")
    private CatalogoConceptoEntity catalogoConcepto;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_cargo", nullable = false, length = 40)
    private TipoCargo tipoCargo;

    @Column(name = "id_referencia")
    private UUID idReferencia;

    @Column(name = "concepto", nullable = false, length = 255)
    private String concepto;

    @Column(name = "periodo_anio")
    private Integer periodoAnio;

    @Column(name = "periodo_mes")
    private Integer periodoMes;

    @Column(name = "monto_original", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoOriginal;

    @Column(name = "monto_recargo", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoRecargo;

    @Column(name = "monto_descuento", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoDescuento;

    @Column(name = "monto_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoTotal;

    @Column(name = "monto_pagado", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoPagado;

    @Column(name = "monto_pendiente", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoPendiente;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    @Column(name = "fecha_vencimiento", nullable = false)
    private LocalDate fechaVencimiento;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 30)
    private EstatusCargo estatus;

    @Column(name = "evidencia_url", length = 1000)
    private String evidenciaUrl;

    @Column(name = "fecha_pago_completo")
    private OffsetDateTime fechaPagoCompleto;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @PrePersist
    public void prePersist() {
        OffsetDateTime now = OffsetDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.fechaEmision == null) {
            this.fechaEmision = LocalDate.now();
        }
        if (this.montoRecargo == null) {
            this.montoRecargo = BigDecimal.ZERO;
        }
        if (this.montoDescuento == null) {
            this.montoDescuento = BigDecimal.ZERO;
        }
        if (this.montoPagado == null) {
            this.montoPagado = BigDecimal.ZERO;
        }
        if (this.montoTotal == null && this.montoOriginal != null) {
            this.montoTotal = this.montoOriginal.add(this.montoRecargo).subtract(this.montoDescuento);
        }
        if (this.montoPendiente == null && this.montoTotal != null) {
            this.montoPendiente = this.montoTotal.subtract(this.montoPagado);
        }
        if (this.estatus == null) {
            this.estatus = EstatusCargo.PENDIENTE;
        }
        if (this.estatus == EstatusCargo.PAGADO && this.fechaPagoCompleto == null) {
            this.fechaPagoCompleto = now;
        }
    }

    @PreUpdate
    public void preUpdate() {
        OffsetDateTime now = OffsetDateTime.now();
        this.updatedAt = now;
        if (this.estatus == EstatusCargo.PAGADO && this.fechaPagoCompleto == null) {
            this.fechaPagoCompleto = now;
        } else if (this.estatus != EstatusCargo.PAGADO) {
            this.fechaPagoCompleto = null;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CargoCasaEntity that = (CargoCasaEntity) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
