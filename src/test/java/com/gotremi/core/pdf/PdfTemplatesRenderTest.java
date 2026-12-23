package com.gotremi.core.pdf;

import com.gotremi.core.pdf.service.impl.PdfGeneratorServiceImpl;
import com.gotremi.modules.condominio.dto.PagoDetalleCargoResponseDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.SaldoCasaMovimientoEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoMovimientoSaldo;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PdfTemplatesRenderTest {

    private PdfGeneratorServiceImpl pdfGeneratorService;

    @BeforeEach
    void setUp() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resolver.setCheckExistence(true);

        SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        templateEngine.setTemplateResolver(resolver);

        pdfGeneratorService = new PdfGeneratorServiceImpl(templateEngine);
    }

    @Test
    @DisplayName("Render real OpenHTMLtoPDF: estado_cuenta_casa.html")
    void renderEstadoCuentaCasa_GeneraPdfValidoSinErroresXml() {
        CasaEntity casa = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId("app_mTa42IY_Uucj0Pj8tm-H05")
                .numeroIdentificador("Casa 41")
                .calleManzana("Av. Mallorca 251")
                .tipoUnidad(TipoUnidad.CASA)
                .build();

        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .concepto("Mantenimiento Diciembre 2026")
                .tipoCargo(TipoCargo.MTTO)
                .fechaVencimiento(LocalDate.of(2026, 12, 20))
                .montoTotal(BigDecimal.valueOf(1200))
                .montoPendiente(BigDecimal.valueOf(1200))
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        SaldoCasaMovimientoEntity mov = SaldoCasaMovimientoEntity.builder()
                .id(UUID.randomUUID())
                .tipoMovimiento(TipoMovimientoSaldo.ABONO)
                .monto(BigDecimal.valueOf(500))
                .saldoAnterior(BigDecimal.ZERO)
                .saldoNuevo(BigDecimal.valueOf(500))
                .motivo("Abono anticipado")
                .fechaMovimiento(OffsetDateTime.now())
                .build();

        Map<String, Object> vars = new HashMap<>();
        vars.put("tenantId", "app_mTa42IY_Uucj0Pj8tm-H05");
        vars.put("condominioNombre", "Mallorca 1");
        vars.put("casa", casa);
        vars.put("periodoTexto", "Diciembre 2026");
        vars.put("fechaEmision", "13/12/2026");
        vars.put("horaEmision", "17:45");
        vars.put("saldoAFavor", BigDecimal.valueOf(500));
        vars.put("totalAdeudo", BigDecimal.valueOf(1200));
        vars.put("totalCargosPeriodo", BigDecimal.valueOf(1200));
        vars.put("totalAbonosPeriodo", BigDecimal.valueOf(500));
        vars.put("cargos", List.of(cargo));
        vars.put("movimientos", List.of(mov));

        byte[] pdf = pdfGeneratorService.generatePdfFromTemplate("pdf/estado_cuenta_casa", vars);
        assertValidPdf(pdf);
    }

    @Test
    @DisplayName("Render real OpenHTMLtoPDF: comprobante_pago.html")
    void renderComprobantePago_GeneraPdfValidoSinErroresXml() {
        List<PagoDetalleCargoResponseDTO> detalles = List.of(
                PagoDetalleCargoResponseDTO.builder()
                        .cargoCasaId(UUID.randomUUID())
                        .concepto("Cuota de Agua Noviembre 2026")
                        .tipoCargo("AGUA")
                        .montoAplicado(BigDecimal.valueOf(243.63))
                        .build()
        );

        Map<String, Object> vars = new HashMap<>();
        vars.put("condominioNombre", "Mallorca 1");
        vars.put("folioTransaccion", "PAG-20261213-ABCD1234");
        vars.put("casaNumero", "Casa 41");
        vars.put("calle", "Av. Mallorca 251");
        vars.put("tipoOperacion", "PAGO DE CARGOS");
        vars.put("metodoPago", "TRANSFERENCIA SPEI");
        vars.put("bancoOrigen", "BBVA");
        vars.put("claveRastreoSpei", "SPEI-998877");
        vars.put("referenciaBancaria", "REF-41");
        vars.put("fechaOperacion", "13/12/2026 17:30");
        vars.put("fechaConciliacion", "13/12/2026 17:40");
        vars.put("estatusPago", "APROBADO");
        vars.put("montoTotal", BigDecimal.valueOf(243.63));
        vars.put("detalles", detalles);
        vars.put("saldoAFavorActual", BigDecimal.ZERO);
        vars.put("totalAdeudoActual", BigDecimal.ZERO);
        vars.put("selloDigital", "DIGITAL-SEAL-SHA256: TESTSEAL | TENANT: app_mTa42IY | AUTH-FOLIO: PAG-20261213-ABCD1234");

        byte[] pdf = pdfGeneratorService.generatePdfFromTemplate("pdf/comprobante_pago", vars);
        assertValidPdf(pdf);
    }

    @Test
    @DisplayName("Render real OpenHTMLtoPDF: recibo_agua_cea.html con gráfica SVG Batik")
    void renderReciboAguaCea_GeneraPdfValidoSinErroresXml() {
        String svgGrafica = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"660\" height=\"118\" viewBox=\"0 0 660 118\">"
                + "<line x1=\"28.0\" y1=\"96.0\" x2=\"650.0\" y2=\"96.0\" stroke=\"#475569\" stroke-width=\"1.2\"/>"
                + "<rect x=\"40.0\" y=\"60.0\" width=\"16.0\" height=\"36.0\" fill=\"#94a3b8\"/>"
                + "<rect x=\"60.0\" y=\"50.0\" width=\"16.0\" height=\"46.0\" fill=\"#20535e\"/>"
                + "<text x=\"58.0\" y=\"110\" text-anchor=\"middle\" font-family=\"Helvetica, Arial, sans-serif\" font-size=\"8\" fill=\"#20535e\">Dic</text>"
                + "</svg>";

        Map<String, Object> vars = new HashMap<>();
        vars.put("condominioNombre", "Mallorca 1");
        vars.put("folioRecibo", "AGUA-202612-Casa41");
        vars.put("casaNumero", "Casa 41");
        vars.put("calle", "Av. Mallorca 251");
        vars.put("numeroMedidor", "170033672");
        vars.put("periodoFacturado", "Diciembre 2026");
        vars.put("fechaLectura", "05/12/2026");
        vars.put("fechaEmision", "06/12/2026");
        vars.put("fechaVencimiento", "21/12/2026");
        vars.put("diasPeriodo", 30);
        vars.put("lecturaAnterior", BigDecimal.valueOf(807.48));
        vars.put("lecturaActual", BigDecimal.valueOf(810.00));
        vars.put("consumoM3", BigDecimal.valueOf(2.52));
        vars.put("consumoPromedio", BigDecimal.valueOf(2.15));
        vars.put("anioAnterior", 2025);
        vars.put("anioActual", 2026);
        vars.put("graficaComparativaSvg", svgGrafica);
        vars.put("limiteBase", 10);
        vars.put("precioBase", BigDecimal.valueOf(33.86));
        vars.put("consumoBaseM3", BigDecimal.valueOf(2.52));
        vars.put("importeBase", BigDecimal.valueOf(85.33));
        vars.put("precioExcedente", BigDecimal.valueOf(33.86));
        vars.put("consumoExcedenteM3", BigDecimal.ZERO);
        vars.put("importeExcedente", BigDecimal.ZERO);
        vars.put("esPerdidaSubsidio", true);
        vars.put("modoCalculo", "PERDIDA_SUBSIDIO");
        vars.put("cuotaFija", BigDecimal.valueOf(70.43));
        vars.put("cuotaAlcantarillado", BigDecimal.valueOf(32.33));
        vars.put("cuotaSaneamiento", BigDecimal.valueOf(38.10));
        vars.put("cuotaMantenimientoRed", BigDecimal.ZERO);
        vars.put("subtotalConsumo", BigDecimal.valueOf(85.33));
        vars.put("montoTotal", BigDecimal.valueOf(155.76));
        vars.put("cargoEstatus", "PENDIENTE");
        vars.put("cargoEstatusCss", "PENDIENTE");
        vars.put("codigoBarras", "*AGUA-202612-Casa41*");

        byte[] pdf = pdfGeneratorService.generatePdfFromTemplate("pdf/recibo_agua_cea", vars);
        assertValidPdf(pdf);
    }

    private void assertValidPdf(byte[] pdf) {
        assertNotNull(pdf);
        assertTrue(pdf.length > 1000, "El PDF generado debe tener un tamaño válido");
        String header = new String(pdf, 0, Math.min(5, pdf.length), StandardCharsets.US_ASCII);
        assertEquals("%PDF-", header, "El archivo generado debe iniciar con cabecera %PDF-");
    }
}
