package com.gotremi.core.pdf;

import com.gotremi.core.client.AuthTenantBrandingClient;
import com.gotremi.core.client.dto.TenantApplicationPublicDTO;
import com.gotremi.core.pdf.dto.TenantBrandingDTO;
import com.gotremi.core.pdf.service.impl.TenantBrandingServiceImpl;
import com.gotremi.core.response.ApiResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantBrandingServiceTest {

    @Mock
    private AuthTenantBrandingClient authTenantBrandingClient;

    private static final String CLIENT_ID = "app_mTa42IY_Uucj0Pj8tm-H05";

    @Test
    @DisplayName("Branding dinámico: descarga logo PNG válido a Data URI, guarda nombre y cachea siguientes llamadas")
    void obtenerBranding_LogoPngValido_RetornaDataUriYCachea() {
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01, 0x02};
        AtomicReference<byte[]> simulatedBytes = new AtomicReference<>(pngBytes);

        TenantBrandingServiceImpl service = new TenantBrandingServiceImpl(authTenantBrandingClient) {
            @Override
            protected byte[] descargarLogoBytes(String logoUrl) {
                return simulatedBytes.get();
            }
        };

        TenantApplicationPublicDTO app = new TenantApplicationPublicDTO(
                "Mallorca 1",
                "Condominio Residencial",
                "mallorca1",
                CLIENT_ID,
                "https://cdn.example.com/logos/mallorca1.png",
                null,
                true
        );
        when(authTenantBrandingClient.obtenerPorClientId(CLIENT_ID))
                .thenReturn(ApiResponse.success(app, "APP-OP-001", "OK"));

        TenantBrandingDTO first = service.obtenerBranding(CLIENT_ID);
        TenantBrandingDTO second = service.obtenerBranding(CLIENT_ID);

        assertEquals("Mallorca 1", first.condominioNombre());
        assertEquals("data:image/png;base64," + Base64.getEncoder().encodeToString(pngBytes), first.logoBase64());
        assertEquals(first, second);
        verify(authTenantBrandingClient, times(1)).obtenerPorClientId(CLIENT_ID);
    }

    @Test
    @DisplayName("Branding dinámico: ignora logo incompatible (ej. WebP/ICO) pero conserva el nombre real del condominio")
    void obtenerBranding_LogoFormatoIncompatible_MantieneNombreYLogoNull() {
        byte[] webpBytes = new byte[]{'R', 'I', 'F', 'F', 0x00, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'};
        TenantBrandingServiceImpl service = new TenantBrandingServiceImpl(authTenantBrandingClient) {
            @Override
            protected byte[] descargarLogoBytes(String logoUrl) {
                return webpBytes;
            }
        };

        TenantApplicationPublicDTO app = new TenantApplicationPublicDTO(
                "Mallorca 1", null, "mallorca1", CLIENT_ID,
                "https://cdn.example.com/logos/mallorca1.webp", null, true
        );
        when(authTenantBrandingClient.obtenerPorClientId(CLIENT_ID))
                .thenReturn(ApiResponse.success(app, "APP-OP-001", "OK"));

        TenantBrandingDTO branding = service.obtenerBranding(CLIENT_ID);

        assertEquals("Mallorca 1", branding.condominioNombre());
        assertNull(branding.logoBase64());
    }

    @Test
    @DisplayName("Resiliencia: si oauth2-ms falla o no responde, aplica fallback seguro sin abortar PDFs")
    void obtenerBranding_ErrorOAuth_RetornaFallback() {
        TenantBrandingServiceImpl service = new TenantBrandingServiceImpl(authTenantBrandingClient);
        when(authTenantBrandingClient.obtenerPorClientId(CLIENT_ID))
                .thenThrow(new RuntimeException("Connection refused"));

        TenantBrandingDTO branding = service.obtenerBranding(CLIENT_ID);

        assertEquals("Condominio Residencial", branding.condominioNombre());
        assertNull(branding.logoBase64());
    }
}
