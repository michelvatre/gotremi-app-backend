package com.gotremi.core.pdf.service.impl;

import com.gotremi.core.pdf.service.PdfGeneratorService;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.svgsupport.BatikSVGDrawer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PdfGeneratorServiceImpl implements PdfGeneratorService {

    private final SpringTemplateEngine templateEngine;

    @Override
    public byte[] generatePdfFromTemplate(String templatePath, Map<String, Object> variables) {
        log.debug("Paso 1/3 - Procesando plantilla Thymeleaf: {}", templatePath);

        Context context = new Context(Locale.forLanguageTag("es-MX"));
        if (variables != null) {
            context.setVariables(variables);
        }

        String renderedHtml = templateEngine.process(templatePath, context);
        log.debug("Paso 2/3 - HTML procesado exitosamente (longitud: {} caracteres). Construyendo PDF con OpenHTMLtoPDF.", renderedHtml.length());

        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.useSVGDrawer(new BatikSVGDrawer());
            builder.withHtmlContent(renderedHtml, null);
            builder.toStream(outputStream);
            builder.run();

            byte[] pdfBytes = outputStream.toByteArray();
            log.info("Paso 3/3 - PDF generado exitosamente desde plantilla {}. Tamaño: {} bytes.", templatePath, pdfBytes.length);
            return pdfBytes;
        } catch (IOException e) {
            log.error("Error I/O al generar documento PDF para plantilla {}: {}", templatePath, e.getMessage(), e);
            throw new RuntimeException("Error al compilar el flujo binario del PDF: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("Error al renderizar documento PDF para plantilla {}: {}", templatePath, e.getMessage(), e);
            throw new RuntimeException("Error interno al renderizar el documento PDF: " + e.getMessage(), e);
        }
    }
}
