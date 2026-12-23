package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusDispositivo;
import com.gotremi.modules.condominio.enums.TipoDispositivoAcceso;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccesoDispositivoDTO {

    private UUID id;

    @NotNull(message = "El ID de la casa es obligatorio")
    private UUID casaId;

    private String numeroCasa;

    @NotNull(message = "El tipo de dispositivo es obligatorio")
    private TipoDispositivoAcceso tipoDispositivo;

    private UUID conceptoId;

    @NotBlank(message = "El número de serie o código RFID es obligatorio")
    @Size(max = 100, message = "El número de serie no debe exceder 100 caracteres")
    private String numeroSerieCodigo;

    @Size(max = 255, message = "La descripción de asignación no debe exceder 255 caracteres")
    private String descripcionAsignacion;

    @Builder.Default
    private EstatusDispositivo estatus = EstatusDispositivo.ACTIVO;

    private LocalDate fechaEmision;
    private OffsetDateTime createdAt;

    @Builder.Default
    private Boolean descontarInventario = true;

    public static AccesoDispositivoDTO fromEntity(com.gotremi.modules.condominio.entity.AccesoDispositivoEntity entity) {
        if (entity == null) return null;
        return AccesoDispositivoDTO.builder()
                .id(entity.getId())
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .tipoDispositivo(entity.getTipoDispositivo())
                .numeroSerieCodigo(entity.getNumeroSerieCodigo())
                .descripcionAsignacion(entity.getDescripcionAsignacion())
                .estatus(entity.getEstatus())
                .fechaEmision(entity.getFechaEmision())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
