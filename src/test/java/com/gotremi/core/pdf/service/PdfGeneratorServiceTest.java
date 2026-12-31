package com.gotremi.core.pdf.service;

import com.gotremi.core.pdf.service.impl.PdfGeneratorServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfGeneratorServiceTest {

    private PdfGeneratorServiceImpl pdfGeneratorService;

    @BeforeEach
    void setUp() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode("HTML");
        resolver.setCharacterEncoding("UTF-8");

        SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        templateEngine.setTemplateResolver(resolver);

        pdfGeneratorService = new PdfGeneratorServiceImpl(templateEngine);
    }

    @Test
    @DisplayName("Debe generar un PDF válido con la cabecera mágica %PDF a partir de la plantilla")
    void shouldGenerateValidPdfFromTemplate() {
        Map<String, Object> variables = new HashMap<>();
        variables.put("tenantId", "tenant-test");
        variables.put("casa", Map.of(
                "numeroIdentificador", "Casa 101",
                "tipoUnidad", "CASA",
                "estatus", "ACTIVA",
                "calleManzana", "Calle Sauces #12"
        ));
        variables.put("periodoTexto", "Septiembre 2026");
        variables.put("fechaEmision", "29/09/2026");
        variables.put("horaEmision", "21:45");
        variables.put("totalAdeudo", 1200.00);
        variables.put("saldoAFavor", 500.00);
        variables.put("totalCargosPeriodo", 1200.00);
        variables.put("totalAbonosPeriodo", 0.00);
        variables.put("cargos", java.util.List.of());
        variables.put("movimientos", java.util.List.of());

        byte[] pdfBytes = pdfGeneratorService.generatePdfFromTemplate("pdf/estado_cuenta_casa", variables);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 100);

        // Validar que el archivo binario comience con el Magic Number de PDF: "%PDF-"
        String header = new String(pdfBytes, 0, Math.min(5, pdfBytes.length), StandardCharsets.US_ASCII);
        assertTrue(header.startsWith("%PDF-"), "El binario generado debe tener el formato PDF válido");
    }

    @Test
    @DisplayName("Debe generar PDF de recibo de agua estilo CEA con barras de consumo")
    void shouldGenerateValidCeaWaterBillPdf() {
        Map<String, Object> variables = new HashMap<>();
        variables.put("condominioNombre", "Condominio Residencial");
        variables.put("folioRecibo", "AGUA-202609-102");
        variables.put("casaNumero", "Casa 102");
        variables.put("calle", "Circuito Los Pinos 45");
        variables.put("numeroMedidor", "MED-102-AQ");
        variables.put("periodoFacturado", "Septiembre 2026");
        variables.put("fechaLectura", "25/09/2026");
        variables.put("fechaEmision", "28/09/2026");
        variables.put("fechaVencimiento", "10/10/2026");
        variables.put("diasPeriodo", 30);
        variables.put("lecturaAnterior", java.math.BigDecimal.valueOf(120.00));
        variables.put("lecturaActual", java.math.BigDecimal.valueOf(134.50));
        variables.put("consumoM3", java.math.BigDecimal.valueOf(14.50));
        variables.put("consumoPromedio", java.math.BigDecimal.valueOf(13.2));
        variables.put("historialConsumo", java.util.List.of(
                new com.gotremi.modules.condominio.dto.ConsumoHistoricoAguaDTO("Jul", 2026, 7, java.math.BigDecimal.valueOf(12.0), 60),
                new com.gotremi.modules.condominio.dto.ConsumoHistoricoAguaDTO("Ago", 2026, 8, java.math.BigDecimal.valueOf(13.0), 65),
                new com.gotremi.modules.condominio.dto.ConsumoHistoricoAguaDTO("Sep", 2026, 9, java.math.BigDecimal.valueOf(14.5), 75)
        ));
        variables.put("limiteBase", java.math.BigDecimal.valueOf(20.00));
        variables.put("precioBase", java.math.BigDecimal.valueOf(15.00));
        variables.put("consumoBaseM3", java.math.BigDecimal.valueOf(14.50));
        variables.put("importeBase", java.math.BigDecimal.valueOf(217.50));
        variables.put("precioExcedente", java.math.BigDecimal.valueOf(25.00));
        variables.put("consumoExcedenteM3", java.math.BigDecimal.ZERO);
        variables.put("importeExcedente", java.math.BigDecimal.ZERO);
        variables.put("cuotaFija", java.math.BigDecimal.valueOf(50.00));
        variables.put("subtotalConsumo", java.math.BigDecimal.valueOf(217.50));
        variables.put("montoTotal", java.math.BigDecimal.valueOf(267.50));
        variables.put("cargoEstatus", "PENDIENTE");
        variables.put("codigoBarras", "*AGUA-202609-102*");

        byte[] pdfBytes = pdfGeneratorService.generatePdfFromTemplate("pdf/recibo_agua_cea", variables);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 100);
        String header = new String(pdfBytes, 0, Math.min(5, pdfBytes.length), StandardCharsets.US_ASCII);
        assertTrue(header.startsWith("%PDF-"));
    }

    @Test
    @DisplayName("Debe generar PDF de comprobante de pago con sello digital")
    void shouldGenerateValidPaymentReceiptPdf() {
        Map<String, Object> variables = new HashMap<>();
        variables.put("condominioNombre", "Condominio Residencial");
        variables.put("folioTransaccion", "PAG-20260929-ABCD1234");
        variables.put("casaNumero", "Casa 102");
        variables.put("calle", "Circuito Los Pinos 45");
        variables.put("tipoOperacion", "PAGO DE CARGOS");
        variables.put("metodoPago", "MERCADO PAGO");
        variables.put("bancoOrigen", "BBVA");
        variables.put("claveRastreoSpei", "2026092940014");
        variables.put("referenciaBancaria", "REF-89231");
        variables.put("fechaOperacion", "29/09/2026 14:30");
        variables.put("fechaConciliacion", "29/09/2026 15:00");
        variables.put("estatusPago", "APROBADO");
        variables.put("montoTotal", java.math.BigDecimal.valueOf(1500.00));
        variables.put("detalles", java.util.List.of());
        variables.put("saldoAFavorActual", java.math.BigDecimal.ZERO);
        variables.put("totalAdeudoActual", java.math.BigDecimal.ZERO);
        variables.put("selloDigital", "SHA256: 4f8b9e1c2d3a4f5b6c7d8e9f0a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b");

        byte[] pdfBytes = pdfGeneratorService.generatePdfFromTemplate("pdf/comprobante_pago", variables);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 100);
        String header = new String(pdfBytes, 0, Math.min(5, pdfBytes.length), StandardCharsets.US_ASCII);
        assertTrue(header.startsWith("%PDF-"));
    }

    @Test
    @DisplayName("Debe generar PDF de comprobante de pago con desglose de comisión pasarela")
    void shouldGeneratePaymentReceiptPdfWithGatewayCommission() {
        Map<String, Object> variables = new HashMap<>();
        variables.put("condominioNombre", "Condominio Residencial");
        variables.put("folioTransaccion", "PAG-20261230-COM01");
        variables.put("casaNumero", "Casa 1");
        variables.put("calle", "AV MALLORCA 251");
        variables.put("tipoOperacion", "PAGO CARGOS");
        variables.put("metodoPago", "MERCADO PAGO");
        variables.put("fechaOperacion", "30/12/2026 22:00");
        variables.put("fechaConciliacion", "30/12/2026 22:08");
        variables.put("estatusPago", "APROBADO");
        variables.put("montoSubtotal", java.math.BigDecimal.valueOf(300.00));
        variables.put("montoComision", java.math.BigDecimal.valueOf(16.79));
        variables.put("tieneComision", true);
        variables.put("montoTotal", java.math.BigDecimal.valueOf(316.79));
        variables.put("detalles", java.util.List.of(
                com.gotremi.modules.condominio.dto.PagoDetalleCargoResponseDTO.builder()
                        .concepto("Sanción / Multa [MULTA_PORTON]: Porton abierto a las 23 hrs")
                        .tipoCargo("MULTA")
                        .montoAplicado(java.math.BigDecimal.valueOf(100.00))
                        .build(),
                com.gotremi.modules.condominio.dto.PagoDetalleCargoResponseDTO.builder()
                        .concepto("Mantenimiento Mensual - 12/2026")
                        .tipoCargo("MTTO")
                        .montoAplicado(java.math.BigDecimal.valueOf(200.00))
                        .build()
        ));
        variables.put("saldoAFavorActual", java.math.BigDecimal.ZERO);
        variables.put("totalAdeudoActual", java.math.BigDecimal.ZERO);
        variables.put("selloDigital", "DIGITAL-SEAL-SHA256: TEST");

        byte[] pdfBytes = pdfGeneratorService.generatePdfFromTemplate("pdf/comprobante_pago", variables);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 100);
        String header = new String(pdfBytes, 0, Math.min(5, pdfBytes.length), StandardCharsets.US_ASCII);
        assertTrue(header.startsWith("%PDF-"));
    }

    @Test
    @DisplayName("Debe ejecutar warm-up del motor PDF sin lanzar excepciones")
    void shouldExecuteWarmupWithoutExceptions() {
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> pdfGeneratorService.ejecutarWarmup());
    }
}
