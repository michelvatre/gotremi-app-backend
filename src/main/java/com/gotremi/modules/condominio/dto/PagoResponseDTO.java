package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoOperacionPago;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PagoResponseDTO {

    private UUID id;
    private UUID casaId;
    private String numeroIdentificadorCasa;
    private UUID usuarioPagaId;
    private String folioTransaccion;
    private MetodoPago metodoPago;
    private TipoOperacionPago tipoOperacion;
    private String preferenceIdPasarela;
    private String transaccionPasarelaId;
    private String initPointUrl;
    private String bancoOrigen;
    private String cuentaBancariaDestino;
    private String claveRastreoSpei;
    private String referenciaBancaria;
    private OffsetDateTime fechaOperacion;
    private BigDecimal montoSubtotal;
    private BigDecimal montoComision;
    private BigDecimal montoTotal;
    private String comprobanteUrl;
    private String reciboPdfUrl;
    private EstatusPago estatusPago;
    private UUID conciliadoPorUsuarioId;
    private OffsetDateTime fechaConciliacion;
    private String motivoRechazo;
    private List<PagoDetalleCargoResponseDTO> detallesCargos;
    private OffsetDateTime createdAt;

    public static PagoResponseDTO fromEntity(com.gotremi.modules.condominio.entity.PagoEntity entity) {
        if (entity == null) return null;
        return PagoResponseDTO.builder()
                .id(entity.getId())
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroIdentificadorCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .usuarioPagaId(entity.getUsuarioPagaId())
                .folioTransaccion(entity.getFolioTransaccion())
                .metodoPago(entity.getMetodoPago())
                .tipoOperacion(entity.getTipoOperacion())
                .preferenceIdPasarela(entity.getPreferenceIdPasarela())
                .transaccionPasarelaId(entity.getTransaccionPasarelaId())
                .initPointUrl(entity.getInitPointUrl())
                .bancoOrigen(entity.getBancoOrigen())
                .cuentaBancariaDestino(entity.getCuentaBancariaDestino())
                .claveRastreoSpei(entity.getClaveRastreoSpei())
                .referenciaBancaria(entity.getReferenciaBancaria())
                .fechaOperacion(entity.getFechaOperacion())
                .montoSubtotal(entity.getMontoSubtotal() != null ? entity.getMontoSubtotal() : entity.getMontoTotal())
                .montoComision(entity.getMontoComision() != null ? entity.getMontoComision() : BigDecimal.ZERO)
                .montoTotal(entity.getMontoTotal())
                .comprobanteUrl(entity.getComprobanteUrl())
                .reciboPdfUrl(entity.getReciboPdfUrl())
                .estatusPago(entity.getEstatusPago())
                .conciliadoPorUsuarioId(entity.getConciliadoPorUsuarioId())
                .fechaConciliacion(entity.getFechaConciliacion())
                .motivoRechazo(entity.getMotivoRechazo())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
