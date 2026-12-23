package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.FondoCaja;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Solicitud para registrar un traspaso interno entre BANCO y CAJA_CHICA sin alterar el saldo global ni inflar ingresos/egresos")
public class TraspasoCajaRequestDTO {

    @NotNull(message = "El fondo de origen es obligatorio")
    @Schema(description = "Fondo desde donde sale el dinero", example = "BANCO")
    private FondoCaja fondoOrigen;

    @NotNull(message = "El fondo de destino es obligatorio")
    @Schema(description = "Fondo hacia donde entra el dinero", example = "CAJA_CHICA")
    private FondoCaja fondoDestino;

    @NotNull(message = "El monto es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto debe ser estrictamente positivo")
    @Digits(integer = 10, fraction = 2, message = "El monto debe tener máximo 2 decimales")
    @Schema(description = "Monto a traspasar", example = "3000.00")
    private BigDecimal monto;

    @NotBlank(message = "El concepto o motivo del traspaso es obligatorio")
    @Size(max = 255, message = "El concepto no debe exceder 255 caracteres")
    @Schema(description = "Descripción del traspaso", example = "Reposición de fondo fijo de caja chica")
    private String concepto;

    @Schema(description = "Fecha y hora del traspaso (opcional, por defecto ahora)")
    private OffsetDateTime fechaMovimiento;

    @Schema(description = "URL opcional del comprobante de retiro/depósito en R2")
    private String comprobantePdfUrl;
}
