package com.gotremi.core.notification.dispatcher;

import com.gotremi.core.notification.dto.NotificationDetailDTO;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailNotificationDispatcher {

    private final Optional<JavaMailSender> mailSender;
    private final TemplateEngine templateEngine;

    private static final String DEFAULT_LOGO_PATH = "static/assets/logo-default.png";
    private static final String DEFAULT_COLOR_PRIMARY = "#2563eb"; // Tailwind Blue-600

    @Async
    public void dispatchEmail(String recipientEmail, NotificationDetailDTO notification) {
        dispatchEmail(recipientEmail, notification, notification.getMetadatos());
    }

    @Async
    public void dispatchEmail(String recipientEmail, NotificationDetailDTO notification, Map<String, Object> rawMetadatos) {
        if (recipientEmail == null || recipientEmail.isBlank()) {
            log.debug("[Email Dispatcher] No se especificó correo electrónico de destino; omitiendo despacho SMTP.");
            return;
        }

        log.debug("[Email Dispatcher] Paso 1/3 - Iniciando despacho asíncrono de correo a: {}", recipientEmail);

        if (mailSender.isEmpty()) {
            log.info("[Email Dispatcher] Paso 2/3 - JavaMailSender no configurado. Simulando envío de correo: Destino={}, Asunto={}",
                    recipientEmail, notification.getTitulo());
            return;
        }

        try {
            JavaMailSender sender = mailSender.get();
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());

            helper.setTo(recipientEmail);
            helper.setSubject(notification.getTitulo());

            // Procesar datos de branding desde los metadatos crudos
            Map<String, Object> metadatos = rawMetadatos != null ? rawMetadatos : Map.of();
            String tenantNombre = extractString(metadatos, "tenantNombre", notification.getTenantId());
            String logoUrl = extractString(metadatos, "logoUrl", null);
            String colorPrimario = extractString(metadatos, "colorPrimario", DEFAULT_COLOR_PRIMARY);
            String botonTexto = extractString(metadatos, "botonTexto", null);
            String botonUrl = extractString(metadatos, "botonUrl", null);

            // Colores del Badge según el tipo funcional
            String tipo = notification.getTipo() != null ? notification.getTipo().toUpperCase() : "INFO";
            String badgeBgColor = resolveBadgeBgColor(tipo);
            String badgeTextColor = resolveBadgeTextColor(tipo);

            // Contexto Thymeleaf
            Context context = new Context(Locale.forLanguageTag("es"));
            context.setVariable("titulo", notification.getTitulo());
            context.setVariable("contenido", notification.getContenido());
            context.setVariable("tipo", tipo);
            context.setVariable("badgeBgColor", badgeBgColor);
            context.setVariable("badgeTextColor", badgeTextColor);
            context.setVariable("tenantNombre", tenantNombre);
            context.setVariable("logoUrl", logoUrl);
            context.setVariable("colorPrimario", colorPrimario);
            context.setVariable("botonTexto", botonTexto);
            context.setVariable("botonUrl", botonUrl);
            context.setVariable("metadatos", metadatos);

            String htmlBody = templateEngine.process("email/notificacion-email", context);
            helper.setText(htmlBody, true);

            // Si no se proporcionó URL externa para el logo, adjuntar el logo por defecto embebido como recurso inline CID
            if (logoUrl == null || logoUrl.isBlank()) {
                ClassPathResource logoResource = new ClassPathResource(DEFAULT_LOGO_PATH);
                if (logoResource.exists()) {
                    helper.addInline("defaultLogo", logoResource, "image/png");
                }
            }

            log.debug("[Email Dispatcher] Paso 2/3 - Enviando mensaje Mime a través del servidor SMTP.");
            sender.send(message);

            log.info("[Email Dispatcher] Paso 3/3 - Correo electrónico enviado exitosamente a: {}", recipientEmail);

        } catch (Exception ex) {
            log.error("[Email Dispatcher] Error al enviar correo electrónico a: {}. Causa: {}", recipientEmail, ex.getMessage(), ex);
        }
    }

    private String extractString(Map<String, Object> map, String key, String defaultValue) {
        if (map == null || !map.containsKey(key)) {
            return defaultValue;
        }
        Object val = map.get(key);
        return (val != null && !val.toString().isBlank()) ? val.toString().trim() : defaultValue;
    }

    private String resolveBadgeBgColor(String tipo) {
        return switch (tipo) {
            case "ALERTA", "WARNING", "STOCK" -> "#fef3c7"; // Amber-100
            case "ERROR", "URGENTE", "SEGURIDAD" -> "#fee2e2"; // Red-100
            case "SUCCESS", "EXITO", "PAGO_APROBADO" -> "#dcfce7"; // Green-100
            case "FACTURACION", "COBRO", "FINANZAS" -> "#ede9fe"; // Purple-100
            default -> "#dbeafe"; // Blue-100
        };
    }

    private String resolveBadgeTextColor(String tipo) {
        return switch (tipo) {
            case "ALERTA", "WARNING", "STOCK" -> "#92400e"; // Amber-800
            case "ERROR", "URGENTE", "SEGURIDAD" -> "#991b1b"; // Red-800
            case "SUCCESS", "EXITO", "PAGO_APROBADO" -> "#166534"; // Green-800
            case "FACTURACION", "COBRO", "FINANZAS" -> "#5b21b6"; // Purple-800
            default -> "#1e40af"; // Blue-800
        };
    }
}
