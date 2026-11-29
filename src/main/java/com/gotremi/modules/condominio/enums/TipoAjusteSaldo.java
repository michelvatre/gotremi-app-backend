package com.gotremi.modules.condominio.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Tipo de ajuste contable sobre el saldo a favor")
public enum TipoAjusteSaldo {
    @Schema(description = "Abono / bonificación que incrementa el saldo a favor de la casa")
    CREDITO_A_FAVOR,

    @Schema(description = "Cargo / deducción que disminuye el saldo a favor de la casa")
    DEBITO_A_CARGO
}
