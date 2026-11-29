package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.ModoCobroComision;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Respuesta con los datos de la preferencia creada en Mercado Pago Checkout Pro y su desglose financiero")
public class PreferenciaPagoResponseDTO {

    @Schema(description = "Identificador interno del pago registrado en el sistema", example = "d9a1e0b5-7c3a-4a8e-9f2d-6b1a2c3d4e5f")
    private UUID pagoId;

    @Schema(description = "Folio único de transacción generado para conciliación (external_reference)", example = "PAGO-20261020-001")
    private String folioTransaccion;

    @Schema(description = "ID de la preferencia creada en Mercado Pago", example = "123456789-abcdef01-2345-6789-abcd-ef0123456789")
    private String preferenceId;

    @Schema(description = "URL oficial de redirección para completar el pago en Checkout Pro", example = "https://www.mercadopago.com.mx/checkout/v1/redirect?pref_id=...")
    private String initPointUrl;

    @Schema(description = "URL para pruebas en ambiente Sandbox de Mercado Pago", example = "https://sandbox.mercadopago.com.mx/checkout/v1/redirect?pref_id=...")
    private String sandboxInitPointUrl;

    @Schema(description = "Clave pública activa de la pasarela para inicializar SDK en frontend", example = "TEST-6f8190c1-xxxx")
    private String publicKey;

    @Schema(description = "Subtotal neto correspondiente a los adeudos o recarga seleccionada", example = "1000.00")
    private BigDecimal montoSubtotal;

    @Schema(description = "Comisión cobrada por servicio de procesamiento en pasarela digital (0.00 si la absorbe el condominio)", example = "44.50")
    private BigDecimal montoComision;

    @Schema(description = "Monto total cargado al residente (Subtotal + Comisión)", example = "1044.50")
    private BigDecimal montoTotal;

    @Schema(description = "Modalidad de cobro de comisión aplicada (ABSORBE_CONDOMINIO o TRASLADA_RESIDENTE)", example = "ABSORBE_CONDOMINIO")
    private ModoCobroComision modoCobroComision;

    @Schema(description = "Estatus inicial del pago (INICIADO)", example = "INICIADO")
    private String estatusPago;
}
