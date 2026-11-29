package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoOperacionPago;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Solicitud para crear una preferencia de pago en Mercado Pago Checkout Pro (modelo Tienda Online / Carrito de Cargos)")
public class CrearPreferenciaPagoRequestDTO {

    @NotNull(message = "El ID de la casa es obligatorio")
    @Schema(description = "Identificador de la casa / unidad condominal que realiza el pago", example = "c8f2b1a0-5a3d-4c7b-9e1f-8a2b3c4d5e6f")
    private UUID casaId;

    @NotNull(message = "El tipo de operación es obligatorio (PAGO_CARGOS o RECARGA_SALDO_A_FAVOR)")
    @Builder.Default
    @Schema(description = "Tipo de operación: PAGO_CARGOS (liquidar conceptos seleccionados o pago general) o RECARGA_SALDO_A_FAVOR (abono a monedero prepago)", example = "PAGO_CARGOS")
    private TipoOperacionPago tipoOperacion = TipoOperacionPago.PAGO_CARGOS;

    @Schema(description = "Lista de UUIDs de adeudos seleccionados en el carrito de compras. Si se omite o se envía vacío en PAGO_CARGOS, el sistema liquidará automáticamente la totalidad del adeudo pendiente de la casa (Pago General en orden FIFO).", example = "[\"b1a2c3d4-0000-0000-0000-111122223333\", \"b1a2c3d4-0000-0000-0000-444455556666\"]")
    private List<UUID> cargoIds;

    @DecimalMin(value = "1.00", message = "El monto debe ser mínimo 1.00")
    @Digits(integer = 10, fraction = 2, message = "El monto debe tener máximo 2 decimales")
    @Schema(description = "Monto requerido únicamente para RECARGA_SALDO_A_FAVOR. Para PAGO_CARGOS se ignora, ya que el sistema calcula el subtotal exacto de los cargos en base de datos para garantizar la integridad financiera.", example = "500.00")
    private BigDecimal monto;

    @Size(max = 255, message = "La descripción no debe exceder 255 caracteres")
    @Schema(description = "Descripción opcional del pago. Si no se proporciona, el sistema generará automáticamente un resumen detallado concatenando los conceptos que se están liquidando.", example = "Pago mantenimiento Octubre y agua")
    private String descripcion;

    @Size(max = 500, message = "La URL de retorno no debe exceder 500 caracteres")
    @Schema(description = "URL de retorno en caso de pago aprobado en pasarela", example = "https://app.gotremi.com/pagos/mis-pagos?estado=aprobado")
    private String backUrlSuccess;

    @Size(max = 500, message = "La URL de retorno no debe exceder 500 caracteres")
    @Schema(description = "URL de retorno en caso de pago pendiente en pasarela", example = "https://app.gotremi.com/pagos/mis-pagos?estado=pendiente")
    private String backUrlPending;

    @Size(max = 500, message = "La URL de retorno no debe exceder 500 caracteres")
    @Schema(description = "URL de retorno en caso de pago rechazado o cancelado", example = "https://app.gotremi.com/pagos/mis-pagos?estado=rechazado")
    private String backUrlFailure;
}
