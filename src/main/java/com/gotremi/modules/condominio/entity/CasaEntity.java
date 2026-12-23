package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
@Table(name = "casas", schema = "condominio")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CasaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "numero_identificador", nullable = false, length = 50)
    private String numeroIdentificador;

    @Column(name = "calle_manzana", length = 100)
    private String calleManzana;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_unidad", nullable = false, length = 30)
    private TipoUnidad tipoUnidad;

    @Column(name = "metros_cuadrados", precision = 10, scale = 2)
    private BigDecimal metrosCuadrados;

    @Column(name = "numero_medidor_agua", length = 50)
    private String numeroMedidorAgua;

    @Column(name = "saldo_a_favor", nullable = false, precision = 12, scale = 2)
    private BigDecimal saldoAFavor;

    @Column(name = "total_adeudo", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAdeudo;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 20)
    private EstatusCasa estatus;

    @Column(name = "es_area_comun", nullable = false)
    @Builder.Default
    private Boolean esAreaComun = false;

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
        if (this.tipoUnidad == null) {
            this.tipoUnidad = TipoUnidad.CASA;
        }
        if (this.metrosCuadrados == null) {
            this.metrosCuadrados = BigDecimal.ZERO;
        }
        if (this.saldoAFavor == null) {
            this.saldoAFavor = BigDecimal.ZERO;
        }
        if (this.totalAdeudo == null) {
            this.totalAdeudo = BigDecimal.ZERO;
        }
        if (this.estatus == null) {
            this.estatus = EstatusCasa.ACTIVA;
        }
        if (this.esAreaComun == null) {
            this.esAreaComun = false;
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
        CasaEntity that = (CasaEntity) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
