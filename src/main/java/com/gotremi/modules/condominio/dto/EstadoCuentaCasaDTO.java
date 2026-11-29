package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Schema(description = "DTO consolidado del estado de cuenta de una casa con soporte de paginación y filtrado")
public record EstadoCuentaCasaDTO(
        @Schema(description = "UUID de la casa")
        UUID casaId,

        @Schema(description = "Número o identificador de la casa", example = "Casa 21-A")
        String numeroCasa,

        @Schema(description = "Calle o manzana", example = "Av. Sauces Mz 4")
        String calleManzana,

        @Schema(description = "Bolsa de saldo a favor prepagado disponible", example = "3000.00")
        BigDecimal saldoAFavor,

        @Schema(description = "Monto total acumulado de adeudos pendientes de la casa", example = "1200.00")
        BigDecimal totalAdeudo,

        @Schema(description = "Lista de cargos de la página actual (por defecto pendientes/vencidos)")
        List<CargoCasaResponseDTO> cargosPendientes,

        @Schema(description = "Movimientos de la bolsa de saldo a favor de la página actual")
        List<SaldoMovimientoResponseDTO> ultimosMovimientosSaldo,

        @Schema(description = "Metadatos de paginación de la lista cargosPendientes")
        PaginacionMetadataDTO cargosPaginacion,

        @Schema(description = "Metadatos de paginación de la lista ultimosMovimientosSaldo")
        PaginacionMetadataDTO movimientosSaldoPaginacion
) {
    public EstadoCuentaCasaDTO(
            UUID casaId,
            String numeroCasa,
            String calleManzana,
            BigDecimal saldoAFavor,
            BigDecimal totalAdeudo,
            List<CargoCasaResponseDTO> cargosPendientes,
            List<SaldoMovimientoResponseDTO> ultimosMovimientosSaldo
    ) {
        this(
                casaId,
                numeroCasa,
                calleManzana,
                saldoAFavor,
                totalAdeudo,
                cargosPendientes,
                ultimosMovimientosSaldo,
                PaginacionMetadataDTO.ofList(cargosPendientes),
                PaginacionMetadataDTO.ofList(ultimosMovimientosSaldo)
        );
    }

    @Schema(description = "Metadatos de paginación para secciones embebidas del estado de cuenta")
    public record PaginacionMetadataDTO(
            @Schema(description = "Número de página actual (base 0)", example = "0")
            int page,
            @Schema(description = "Tamaño de página solicitado", example = "10")
            int size,
            @Schema(description = "Total de registros que cumplen el filtro", example = "25")
            long totalElements,
            @Schema(description = "Total de páginas disponibles", example = "3")
            int totalPages,
            @Schema(description = "Indica si existe una página siguiente", example = "true")
            boolean hasNext,
            @Schema(description = "Indica si existe una página anterior", example = "false")
            boolean hasPrevious
    ) {
        public static PaginacionMetadataDTO ofList(List<?> list) {
            int count = list != null ? list.size() : 0;
            return new PaginacionMetadataDTO(0, Math.max(10, count), count, count > 0 ? 1 : 0, false, false);
        }

        public static PaginacionMetadataDTO fromPage(Page<?> page) {
            if (page == null) {
                return new PaginacionMetadataDTO(0, 10, 0, 0, false, false);
            }
            return new PaginacionMetadataDTO(
                    page.getNumber(),
                    page.getSize(),
                    page.getTotalElements(),
                    page.getTotalPages(),
                    page.hasNext(),
                    page.hasPrevious()
            );
        }
    }
}
