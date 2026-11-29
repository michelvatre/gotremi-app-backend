package com.gotremi.modules.condominio.entity;

import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoOperacionPago;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "pagos",
        schema = "condominio",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_pago_tenant_folio", columnNames = {"tenant_id", "folio_transaccion"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PagoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "casa_id", nullable = false)
    private CasaEntity casa;

    @Column(name = "usuario_paga_id", nullable = false)
    private UUID usuarioPagaId;

    @Column(name = "folio_transaccion", nullable = false, length = 60)
    private String folioTransaccion;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_pago", nullable = false, length = 30)
    private MetodoPago metodoPago;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_operacion", nullable = false, length = 30)
    @Builder.Default
    private TipoOperacionPago tipoOperacion = TipoOperacionPago.PAGO_CARGOS;

    @Column(name = "preference_id_pasarela", length = 100)
    private String preferenceIdPasarela;

    @Column(name = "transaccion_pasarela_id", length = 100)
    private String transaccionPasarelaId;

    @Column(name = "init_point_url", columnDefinition = "TEXT")
    private String initPointUrl;

    @Column(name = "banco_origen", length = 100)
    private String bancoOrigen;

    @Column(name = "cuenta_bancaria_destino", length = 100)
    private String cuentaBancariaDestino;

    @Column(name = "clave_rastreo_spei", length = 100)
    private String claveRastreoSpei;

    @Column(name = "referencia_bancaria", length = 100)
    private String referenciaBancaria;

    @Column(name = "fecha_operacion", nullable = false)
    @Builder.Default
    private OffsetDateTime fechaOperacion = OffsetDateTime.now();

    @Column(name = "monto_subtotal", precision = 12, scale = 2)
    private BigDecimal montoSubtotal;

    @Column(name = "monto_comision", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal montoComision = BigDecimal.ZERO;

    @Column(name = "monto_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoTotal;

    @Column(name = "comprobante_url", columnDefinition = "TEXT")
    private String comprobanteUrl;

    @Column(name = "recibo_pdf_url", columnDefinition = "TEXT")
    private String reciboPdfUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "estatus_pago", nullable = false, length = 30)
    @Builder.Default
    private EstatusPago estatusPago = EstatusPago.INICIADO;

    @Column(name = "conciliado_por_usuario_id")
    private UUID conciliadoPorUsuarioId;

    @Column(name = "fecha_conciliacion")
    private OffsetDateTime fechaConciliacion;

    @Column(name = "motivo_rechazo", columnDefinition = "TEXT")
    private String motivoRechazo;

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

    public BigDecimal getEffectiveSubtotal() {
        return montoSubtotal != null ? montoSubtotal : montoTotal;
    }
}
