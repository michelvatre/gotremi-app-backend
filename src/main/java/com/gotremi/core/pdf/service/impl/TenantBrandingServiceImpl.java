package com.gotremi.core.pdf.service.impl;

import com.gotremi.core.client.AuthTenantBrandingClient;
import com.gotremi.core.client.dto.TenantApplicationPublicDTO;
import com.gotremi.core.pdf.dto.TenantBrandingDTO;
import com.gotremi.core.pdf.service.TenantBrandingService;
import com.gotremi.core.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class TenantBrandingServiceImpl implements TenantBrandingService {

    private static final Duration CACHE_TTL_SUCCESS = Duration.ofMinutes(20);
    private static final Duration CACHE_TTL_FALLBACK = Duration.ofSeconds(60);
    private static final int MAX_LOGO_BYTES = 2 * 1024 * 1024;
    private static final int LOGO_CONNECT_TIMEOUT_MS = 2000;
    private static final int LOGO_READ_TIMEOUT_MS = 3000;

    private final AuthTenantBrandingClient authTenantBrandingClient;
    private final Map<String, CachedBranding> cache = new ConcurrentHashMap<>();

    private RestClient createLogoRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(LOGO_CONNECT_TIMEOUT_MS));
        requestFactory.setReadTimeout(Duration.ofMillis(LOGO_READ_TIMEOUT_MS));
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    @Override
    public TenantBrandingDTO obtenerBranding(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            return TenantBrandingDTO.DEFAULT;
        }
        String key = tenantId.trim();
        Instant now = Instant.now();

        CachedBranding cached = cache.get(key);
        if (cached != null && now.isBefore(cached.expiresAt())) {
            return cached.branding();
        }

        return resolverYCachear(key, now);
    }

    private TenantBrandingDTO resolverYCachear(String clientId, Instant now) {
        try {
            ApiResponse<TenantApplicationPublicDTO> response = authTenantBrandingClient.obtenerPorClientId(clientId);
            TenantApplicationPublicDTO app = response != null ? response.getData() : null;
            if (app == null || Boolean.FALSE.equals(app.activo())) {
                log.warn("Respuesta vacía o inactiva desde oauth2-ms para clientId={}; aplicando branding por defecto.", clientId);
                TenantBrandingDTO fallback = TenantBrandingDTO.DEFAULT;
                cache.put(clientId, new CachedBranding(fallback, now.plus(CACHE_TTL_FALLBACK)));
                return fallback;
            }

            String nombre = (app.nombre() != null && !app.nombre().isBlank())
                    ? app.nombre().trim()
                    : TenantBrandingDTO.DEFAULT.condominioNombre();
            String logoBase64 = resolverLogoDataUri(app.logoUrl());

            TenantBrandingDTO branding = new TenantBrandingDTO(nombre, logoBase64);
            cache.put(clientId, new CachedBranding(branding, now.plus(CACHE_TTL_SUCCESS)));
            return branding;
        } catch (Exception e) {
            log.warn("No se pudo obtener branding desde oauth2-ms para clientId={}: {}. Usando fallback.",
                    clientId, e.getMessage());
            TenantBrandingDTO fallback = TenantBrandingDTO.DEFAULT;
            cache.put(clientId, new CachedBranding(fallback, now.plus(CACHE_TTL_FALLBACK)));
            return fallback;
        }
    }

    private String resolverLogoDataUri(String logoUrl) {
        if (logoUrl == null || logoUrl.isBlank()) {
            return null;
        }
        String urlLimpia = logoUrl.trim();
        URI uri;
        try {
            uri = URI.create(urlLimpia);
        } catch (IllegalArgumentException e) {
            log.warn("logoUrl inválida omitida en branding PDF: {}", urlLimpia);
            return null;
        }

        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if ((!"https".equals(scheme) && !"http".equals(scheme)) || uri.getHost() == null) {
            log.warn("logoUrl con esquema o host no permitido omitida: {}", urlLimpia);
            return null;
        }

        try {
            byte[] bytes = descargarLogoBytes(urlLimpia);
            if (bytes == null || bytes.length == 0) {
                return null;
            }
            if (bytes.length > MAX_LOGO_BYTES) {
                log.warn("Logo excede el tamaño máximo permitido ({} bytes) y se omitirá del PDF.", bytes.length);
                return null;
            }

            String mime = detectarMimeImagenCompatiblePdf(bytes);
            if (mime == null) {
                log.warn("El archivo en logoUrl ({}) no es PNG ni JPEG compatible con OpenHTMLtoPDF; se usará monograma.",
                        urlLimpia);
                return null;
            }
            return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            log.warn("No se pudo descargar logoUrl ({}) para PDF: {}", urlLimpia, e.getMessage());
            return null;
        }
    }

    protected byte[] descargarLogoBytes(String logoUrl) {
        return createLogoRestClient().get()
                .uri(logoUrl)
                .retrieve()
                .body(byte[].class);
    }

    private String detectarMimeImagenCompatiblePdf(byte[] bytes) {
        if (bytes.length >= 4
                && (bytes[0] & 0xFF) == 0x89
                && (bytes[1] & 0xFF) == 0x50
                && (bytes[2] & 0xFF) == 0x4E
                && (bytes[3] & 0xFF) == 0x47) {
            return "image/png";
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        return null;
    }

    private record CachedBranding(TenantBrandingDTO branding, Instant expiresAt) {
    }
}
