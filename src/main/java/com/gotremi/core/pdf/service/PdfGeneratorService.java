package com.gotremi.core.pdf.service;

import java.util.Map;

public interface PdfGeneratorService {

    /**
     * Renderiza una plantilla Thymeleaf con las variables provistas y la compila en un documento PDF (array de bytes).
     *
     * @param templatePath ruta relativa de la plantilla dentro de templates/ (ej. "pdf/estado_cuenta_casa")
     * @param variables mapa de variables para el contexto Thymeleaf
     * @return arreglo de bytes binario correspondiente al PDF generado
     */
    byte[] generatePdfFromTemplate(String templatePath, Map<String, Object> variables);
}
