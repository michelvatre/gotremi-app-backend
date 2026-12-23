package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.FondoCaja;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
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
public class MovimientoCajaRequestDTO {

    @NotNull(message = "El tipo de movimiento es obligatorio (INGRESO o EGRESO)")
    private TipoMovimientoCaja tipoMovimiento;

    private FondoCaja fondo;

    @NotBlank(message = "La categoría del movimiento es obligatoria")
    @Size(max = 50, message = "La categoría no debe exceder 50 caracteres")
    private String categoria;

    @NotBlank(message = "El concepto o descripción es obligatorio")
    @Size(max = 255, message = "El concepto no debe exceder 255 caracteres")
    private String concepto;

    @NotNull(message = "El monto es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto debe ser estrictamente positivo")
    @Digits(integer = 10, fraction = 2, message = "El monto debe tener máximo 2 decimales")
    private BigDecimal monto;

    private OffsetDateTime fechaMovimiento;

    private UUID pagoId;

    @Size(max = 150, message = "El nombre del proveedor no debe exceder 150 caracteres")
    private String proveedorNombre;

    @Size(max = 100, message = "El folio fiscal o de factura no debe exceder 100 caracteres")
    private String facturaFolio;

    private String facturaXmlUrl;

    private String facturaPdfUrl;
}
