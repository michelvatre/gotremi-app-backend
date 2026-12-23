package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.ModoCalculoTarifaAgua;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TarifaAguaDTO {

    private UUID id;

    @NotBlank(message = "El nombre de la tarifa es obligatorio (ej. Tarifa Residencial Estándar)")
    @Size(max = 100, message = "El nombre de la tarifa no debe exceder 100 caracteres")
    private String nombreTarifa;

    @NotNull(message = "El precio por m3 base es obligatorio")
    @DecimalMin(value = "0.00", message = "El precio base debe ser mayor o igual a 0")
    @Digits(integer = 8, fraction = 2, message = "El precio base debe tener máximo 2 decimales")
    private BigDecimal precioM3Base;

    @NotNull(message = "La cuota fija de mantenimiento de red es obligatoria")
    @DecimalMin(value = "0.00", message = "La cuota fija debe ser mayor o igual a 0")
    @Digits(integer = 8, fraction = 2, message = "La cuota fija debe tener máximo 2 decimales")
    @Builder.Default
    private BigDecimal cuotaFijaMantenimiento = BigDecimal.ZERO;

    @DecimalMin(value = "0.00", message = "La cuota de alcantarillado debe ser mayor o igual a 0")
    @Digits(integer = 8, fraction = 2, message = "La cuota de alcantarillado debe tener máximo 2 decimales")
    @Builder.Default
    @Schema(description = "Cuota fija mensual por servicio de alcantarillado", example = "32.33")
    private BigDecimal cuotaAlcantarillado = BigDecimal.ZERO;

    @DecimalMin(value = "0.00", message = "La cuota de saneamiento debe ser mayor o igual a 0")
    @Digits(integer = 8, fraction = 2, message = "La cuota de saneamiento debe tener máximo 2 decimales")
    @Builder.Default
    @Schema(description = "Cuota fija mensual por servicio de saneamiento", example = "38.10")
    private BigDecimal cuotaSaneamiento = BigDecimal.ZERO;

    @Builder.Default
    @Schema(description = "Modo de cálculo tarifario: ESCALONADO (bloques) o PERDIDA_SUBSIDIO (si rebasa el límite todo el consumo se cobra a tarifa excedente)", example = "PERDIDA_SUBSIDIO")
    private ModoCalculoTarifaAgua modoCalculo = ModoCalculoTarifaAgua.ESCALONADO;

    @DecimalMin(value = "0.00", message = "El precio por m3 excedente debe ser mayor o igual a 0")
    @Digits(integer = 8, fraction = 2, message = "El precio excedente debe tener máximo 2 decimales")
    @Builder.Default
    private BigDecimal precioM3Excedente = BigDecimal.ZERO;

    @DecimalMin(value = "0.00", message = "El límite de m3 base debe ser mayor o igual a 0")
    @Digits(integer = 8, fraction = 2, message = "El límite base debe tener máximo 2 decimales")
    @Builder.Default
    private BigDecimal limiteM3Base = BigDecimal.valueOf(20.00);

    @Builder.Default
    private Boolean activo = true;

    private OffsetDateTime updatedAt;
}
