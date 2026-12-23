package com.gotremi.modules.condominio.dto;

import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConstanciaVerificacionPublicaDTO {

    private Boolean valida;
    private String estatusValidacion;
    private String folio;
    private String condominioNombre;
    private String numeroCasa;
    private LocalDate fechaEmision;
    private LocalDate fechaCorte;
    private String firmanteNombre;
    private String firmanteCargo;
    private String mensaje;
}
