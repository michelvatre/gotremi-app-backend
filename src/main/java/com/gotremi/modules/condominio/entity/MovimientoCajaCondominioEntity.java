package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.FondoCaja;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "movimientos_caja_condominio",
        schema = "condominio"
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimientoCajaCondominioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_movimiento", nullable = false, length = 10)
    private TipoMovimientoCaja tipoMovimiento;

    @Enumerated(EnumType.STRING)
    @Column(name = "fondo", nullable = false, length = 20)
    @Builder.Default
    private FondoCaja fondo = FondoCaja.BANCO;

    @Column(name = "es_traspaso", nullable = false)
    @Builder.Default
    private Boolean esTraspaso = false;

    @Column(name = "traspaso_grupo_id")
    private UUID traspasoGrupoId;

    @Column(name = "categoria", nullable = false, length = 50)
    private String categoria;

    @Column(name = "concepto", nullable = false, length = 255)
    private String concepto;

    @Column(name = "monto", nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "fecha_movimiento", nullable = false)
    @Builder.Default
    private OffsetDateTime fechaMovimiento = OffsetDateTime.now();

    @Column(name = "pago_id")
    private UUID pagoId;

    @Column(name = "proveedor_nombre", length = 150)
    private String proveedorNombre;

    @Column(name = "factura_folio", length = 100)
    private String facturaFolio;

    @Column(name = "factura_xml_url", columnDefinition = "TEXT")
    private String facturaXmlUrl;

    @Column(name = "factura_pdf_url", columnDefinition = "TEXT")
    private String facturaPdfUrl;

    @Column(name = "usuario_registro_id", nullable = false)
    private UUID usuarioRegistroId;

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
