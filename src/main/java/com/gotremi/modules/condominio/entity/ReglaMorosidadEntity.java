package com.gotremi.modules.condominio.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "reglas_morosidad", schema = "condominio")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglaMorosidadEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "casa_id")
    private CasaEntity casa;

    @Column(name = "porcentaje_recargo_mensual", nullable = false, precision = 5, scale = 2)
    private BigDecimal porcentajeRecargoMensual;

    @Column(name = "monto_fijo_recargo", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoFijoRecargo;

    @Column(name = "dias_gracia", nullable = false)
    private Integer diasGracia;

    @Column(name = "tipo_calculo", nullable = false, length = 30)
    private String tipoCalculo;

    @Column(name = "aplica_recargo_automatico", nullable = false)
    private Boolean aplicaRecargoAutomatico;

    @Column(name = "motivo_personalizacion", columnDefinition = "TEXT")
    private String motivoPersonalizacion;

    @Column(name = "activo", nullable = false)
    private Boolean activo;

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
        if (this.porcentajeRecargoMensual == null) {
            this.porcentajeRecargoMensual = new BigDecimal("5.00");
        }
        if (this.montoFijoRecargo == null) {
            this.montoFijoRecargo = BigDecimal.ZERO;
        }
        if (this.diasGracia == null) {
            this.diasGracia = 10;
        }
        if (this.tipoCalculo == null) {
            this.tipoCalculo = "PORCENTAJE_SALDO";
        }
        if (this.aplicaRecargoAutomatico == null) {
            this.aplicaRecargoAutomatico = true;
        }
        if (this.activo == null) {
            this.activo = true;
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ReglaMorosidadEntity that = (ReglaMorosidadEntity) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
