package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.EstatusLecturaAgua;
import com.gotremi.modules.condominio.enums.ModoCalculoTarifaAgua;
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
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "lecturas_agua",
        schema = "condominio",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_lectura_casa_periodo", columnNames = {"tenant_id", "casa_id", "periodo_anio", "periodo_mes"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LecturaAguaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "casa_id", nullable = false)
    private CasaEntity casa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "macro_lectura_id")
    private MacroMedidorLecturaEntity macroLectura;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tarifa_id")
    private TarifaAguaConfigEntity tarifa;

    @Column(name = "periodo_anio", nullable = false)
    private Integer periodoAnio;

    @Column(name = "periodo_mes", nullable = false)
    private Integer periodoMes;

    @Column(name = "fecha_lectura", nullable = false)
    private LocalDate fechaLectura;

    @Column(name = "lectura_anterior_m3", nullable = false, precision = 10, scale = 2)
    private BigDecimal lecturaAnteriorM3;

    @Column(name = "lectura_actual_m3", nullable = false, precision = 10, scale = 2)
    private BigDecimal lecturaActualM3;

    @Column(name = "consumo_m3", nullable = false, precision = 10, scale = 2)
    private BigDecimal consumoM3;

    @Column(name = "subtotal_consumo", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotalConsumo;

    @Column(name = "cuota_fija", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal cuotaFija = BigDecimal.ZERO;

    @Column(name = "cuota_alcantarillado", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal cuotaAlcantarillado = BigDecimal.ZERO;

    @Column(name = "cuota_saneamiento", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal cuotaSaneamiento = BigDecimal.ZERO;

    @Column(name = "cuota_mantenimiento_red", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal cuotaMantenimientoRed = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "modo_calculo_aplicado", nullable = false, length = 30)
    @Builder.Default
    private ModoCalculoTarifaAgua modoCalculoAplicado = ModoCalculoTarifaAgua.ESCALONADO;

    @Column(name = "monto_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoTotal;

    @Column(name = "foto_medidor_url", columnDefinition = "TEXT")
    private String fotoMedidorUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus", nullable = false, length = 30)
    @Builder.Default
    private EstatusLecturaAgua estatus = EstatusLecturaAgua.BORRADOR;

    @Column(name = "es_historico", nullable = false)
    @Builder.Default
    private Boolean esHistorico = false;

    @Column(name = "fecha_aprobacion")
    private OffsetDateTime fechaAprobacion;

    @Column(name = "aprobado_por")
    private UUID aprobadoPor;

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
        if (this.estatus == null) {
            this.estatus = EstatusLecturaAgua.BORRADOR;
        }
        if (this.cuotaFija == null) {
            this.cuotaFija = BigDecimal.ZERO;
        }
        if (this.cuotaAlcantarillado == null) {
            this.cuotaAlcantarillado = BigDecimal.ZERO;
        }
        if (this.cuotaSaneamiento == null) {
            this.cuotaSaneamiento = BigDecimal.ZERO;
        }
        if (this.cuotaMantenimientoRed == null) {
            this.cuotaMantenimientoRed = BigDecimal.ZERO;
        }
        if (this.modoCalculoAplicado == null) {
            this.modoCalculoAplicado = ModoCalculoTarifaAgua.ESCALONADO;
        }
        if (this.esHistorico == null) {
            this.esHistorico = false;
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }
}
