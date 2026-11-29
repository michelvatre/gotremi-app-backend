package com.gotremi.modules.condominio.controller;

import com.gotremi.modules.condominio.dto.MercadoPagoWebhookDTO;
import com.gotremi.modules.condominio.service.PagoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/public/webhooks/mercadopago")
@RequiredArgsConstructor
@Tag(name = "Webhooks Pasarelas", description = "Endpoints públicos para recepción de eventos asíncronos IPN/Webhooks de Mercado Pago")
public class MercadoPagoWebhookController {

    private final PagoService pagoService;

    @PostMapping(value = {"", "/{tenantId}"})
    @Operation(
            summary = "Recepción de Webhook / IPN de Mercado Pago",
            description = "Endpoint público al que Mercado Pago notifica eventos de pagos aprobados, rechazados o devueltos. Soporta ruteo multi-tenant directo."
    )
    public ResponseEntity<Void> recibirWebhook(
            @PathVariable(value = "tenantId", required = false) String tenantId,
            @RequestHeader(value = "x-signature", required = false) String xSignature,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId,
            @RequestParam Map<String, String> queryParams,
            @RequestBody(required = false) MercadoPagoWebhookDTO payload
    ) {
        log.info("Recibido webhook de Mercado Pago. tenantId={}, x-request-id={}, params={}", tenantId, xRequestId, queryParams);

        try {
            pagoService.procesarWebhookMercadoPago(tenantId, xSignature, xRequestId, queryParams, payload);
        } catch (Exception e) {
            log.error("Error al procesar webhook de Mercado Pago: {}", e.getMessage(), e);
        }

        // Siempre responder 200 OK a Mercado Pago para confirmar recepción
        return ResponseEntity.ok().build();
    }
}
