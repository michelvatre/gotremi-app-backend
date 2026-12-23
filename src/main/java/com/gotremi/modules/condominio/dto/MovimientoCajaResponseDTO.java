package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.FondoCaja;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimientoCajaResponseDTO {

    private UUID id;
    private TipoMovimientoCaja tipoMovimiento;
    private FondoCaja fondo;
    private Boolean esTraspaso;
    private UUID traspasoGrupoId;
    private String categoria;
    private String concepto;
    private BigDecimal monto;
    private OffsetDateTime fechaMovimiento;
    private UUID pagoId;
    private String proveedorNombre;
    private String facturaFolio;
    private String facturaXmlUrl;
    private String facturaPdfUrl;
    private UUID usuarioRegistroId;
    private OffsetDateTime createdAt;
}
