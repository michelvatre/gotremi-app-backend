package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Desglose de egresos agrupados por categoría para gráficas de dona/barras")
public record CategoriaEgresoDTO(
        String categoria,
        BigDecimal montoTotal,
        long cantidadMovimientos,
        BigDecimal porcentaje
) {}
