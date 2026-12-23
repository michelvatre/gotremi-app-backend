package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusLecturaAgua;
import com.gotremi.modules.condominio.enums.ModoCalculoTarifaAgua;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "DTO de respuesta para lectura de agua individual")
public class LecturaAguaResponseDTO {

    private UUID id;
    private UUID casaId;
    private String numeroIdentificadorCasa;
    private UUID macroLecturaId;
    private UUID tarifaId;
    private Integer periodoAnio;
    private Integer periodoMes;
    private LocalDate fechaLectura;
    private BigDecimal lecturaAnteriorM3;
    private BigDecimal lecturaActualM3;
    private BigDecimal consumoM3;
    private BigDecimal subtotalConsumo;
    private BigDecimal cuotaFija;
    private BigDecimal cuotaAlcantarillado;
    private BigDecimal cuotaSaneamiento;
    private BigDecimal cuotaMantenimientoRed;
    private BigDecimal montoTotal;
    private ModoCalculoTarifaAgua modoCalculoAplicado;
    private String fotoMedidorUrl;
    private String fotoReciboOficialUrl;
    private String fotoMacroMedidorUrl;
    private EstatusLecturaAgua estatus;
    private OffsetDateTime fechaAprobacion;
    private UUID aprobadoPor;
    private UUID cargoCasaId;
    private Boolean esAreaComun;
    private Boolean esHistorico;
    private Boolean cargoPagado;
    private Boolean puedeEditar;
    private Boolean puedeEliminar;
    private OffsetDateTime createdAt;
}
