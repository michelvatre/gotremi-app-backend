package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.TipoCargo;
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
@Table(name = "catalogo_conceptos", schema = "condominio")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CatalogoConceptoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "clave", nullable = false, length = 50)
    private String clave;

    @Column(name = "nombre", nullable = false, length = 150)
    private String nombre;

    @Column(name = "descripcion", columnDefinition = "TEXT")
    private String descripcion;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_cargo", nullable = false, length = 40)
    private TipoCargo tipoCargo;

    @Column(name = "monto_base", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoBase;

    @Column(name = "es_monto_editable", nullable = false)
    private Boolean esMontoEditable;

    @Column(name = "es_recurrente", nullable = false)
    private Boolean esRecurrente;

    @Enumerated(EnumType.STRING)
    @Column(name = "frecuencia", nullable = false, length = 30)
    private FrecuenciaConcepto frecuencia;

    @Column(name = "dia_corte_sugerido")
    private Integer diaCorteSugerido;

    @Column(name = "dias_para_vencimiento", nullable = false)
    private Integer diasParaVencimiento;

    @Column(name = "permite_solicitud_residente", nullable = false)
    private Boolean permiteSolicitudResidente;

    @Column(name = "requiere_inventario", nullable = false)
    private Boolean requiereInventario;

    @Column(name = "icono_url", columnDefinition = "TEXT")
    private String iconoUrl;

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
        if (this.montoBase == null) {
            this.montoBase = BigDecimal.ZERO;
        }
        if (this.esMontoEditable == null) {
            this.esMontoEditable = false;
        }
        if (this.esRecurrente == null) {
            this.esRecurrente = false;
        }
        if (this.frecuencia == null) {
            this.frecuencia = FrecuenciaConcepto.EVENTUAL;
        }
        if (this.diasParaVencimiento == null) {
            this.diasParaVencimiento = 10;
        }
        if (this.permiteSolicitudResidente == null) {
            this.permiteSolicitudResidente = false;
        }
        if (this.requiereInventario == null) {
            this.requiereInventario = this.tipoCargo == TipoCargo.SOLICITUD_TAG;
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
        CatalogoConceptoEntity that = (CatalogoConceptoEntity) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
