package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Catálogo de proveedores de pasarela soportados por Gotremi con el estado de configuración para el condominio")
public class ProveedorPasarelaInfoDTO {

    @Schema(description = "Código del proveedor", example = "MERCADO_PAGO")
    private String codigo;

    @Schema(description = "Nombre amigable para la interfaz de usuario", example = "Mercado Pago (Checkout Pro)")
    private String nombreVisible;

    @Schema(description = "Descripción operativa y ventajas de la pasarela", example = "Soporta cobros con tarjetas de crédito, débito, transferencias SPEI y pagos en OXXO.")
    private String descripcion;

    @Schema(description = "Indica si el condominio ya tiene registradas credenciales para este proveedor", example = "true")
    private Boolean configurado;

    @Schema(description = "ID de la configuración existente si ya está dada de alta, de lo contrario null", example = "a72d54e1-231a-4c91-9e7b-118cf94c399b")
    private UUID configuracionId;

    @Schema(description = "Indica si la configuración está activa", example = "true")
    private Boolean activo;

    @Schema(description = "Indica si este proveedor es la pasarela por defecto para los pagos del condominio", example = "true")
    private Boolean esPredeterminada;

    @Schema(description = "Monedas ISO soportadas por la pasarela", example = "[\"MXN\", \"USD\"]")
    private List<String> monedasSoportadas;
}
