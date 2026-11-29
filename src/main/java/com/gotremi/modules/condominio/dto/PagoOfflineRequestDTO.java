package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoOperacionPago;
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
public class PagoOfflineRequestDTO {

    @NotNull(message = "El ID de la casa es obligatorio")
    private UUID casaId;

    @NotNull(message = "El método de pago es obligatorio (TRANSFERENCIA_SPEI, DEPOSITO_VENTANILLA, EFECTIVO_ADMIN)")
    private MetodoPago metodoPago;

    @NotNull(message = "El tipo de operación es obligatorio (PAGO_CARGOS o RECARGA_SALDO_A_FAVOR)")
    @Builder.Default
    private TipoOperacionPago tipoOperacion = TipoOperacionPago.PAGO_CARGOS;

    private List<UUID> cargoIds;

    @NotNull(message = "El monto total es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0")
    @Digits(integer = 10, fraction = 2, message = "El monto debe tener máximo 2 decimales")
    private BigDecimal montoTotal;

    @Size(max = 100, message = "El banco de origen no debe exceder 100 caracteres")
    private String bancoOrigen;

    @Size(max = 100, message = "La cuenta bancaria destino no debe exceder 100 caracteres")
    private String cuentaBancariaDestino;

    @Size(max = 100, message = "La clave de rastreo SPEI no debe exceder 100 caracteres")
    private String claveRastreoSpei;

    @Size(max = 100, message = "La referencia bancaria no debe exceder 100 caracteres")
    private String referenciaBancaria;

    private String comprobanteUrl;
}
