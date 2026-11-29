package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.PasarelaPagoConfigEntity;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.PasarelaPagoConfigRepository;
import com.gotremi.modules.condominio.service.impl.PasarelaPagoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasarelaPagoServiceTest {

    @Mock
    private PasarelaPagoConfigRepository pasarelaPagoConfigRepository;

    @InjectMocks
    private PasarelaPagoServiceImpl pasarelaPagoService;

    private final String tenantId = "tenant-mallorca-1";
    private final UUID usuarioId = UUID.randomUUID();
    private PasarelaPagoConfigEntity entidadMp;

    @BeforeEach
    void setUp() {
        entidadMp = PasarelaPagoConfigEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .proveedor("MERCADO_PAGO")
                .publicKey("TEST-pk-123456789")
                .accessToken("TEST-at-abcdefghijk987654321")
                .webhookSecret("whsec_secret_signature_12345")
                .sandboxPublicKey("TEST-pk-123456789")
                .sandboxAccessToken("TEST-at-abcdefghijk987654321")
                .sandboxWebhookSecret("whsec_secret_signature_12345")
                .prodPublicKey("PROD-pk-987654321")
                .prodAccessToken("PROD-at-abcdefghijk123456789")
                .prodWebhookSecret("whsec_prod_signature_54321")
                .moneda("MXN")
                .modoPruebas(true)
                .esPredeterminada(true)
                .activo(true)
                .build();
    }

    @Test
    @DisplayName("Debe crear primera pasarela y marcarla automáticamente como predeterminada")
    void testCrearPrimeraPasarelaMarcaDefault() {
        PasarelaConfigCreateDTO request = PasarelaConfigCreateDTO.builder()
                .proveedor("MERCADO_PAGO")
                .publicKey("TEST-pk-111")
                .accessToken("TEST-at-222222222222")
                .moneda("MXN")
                .modoPruebas(true)
                .activo(true)
                .build();

        when(pasarelaPagoConfigRepository.existsByTenantIdAndProveedorIgnoreCase(tenantId, "MERCADO_PAGO"))
                .thenReturn(false);
        when(pasarelaPagoConfigRepository.countByTenantId(tenantId)).thenReturn(0L);
        when(pasarelaPagoConfigRepository.saveAndFlush(any(PasarelaPagoConfigEntity.class))).thenAnswer(invocation -> {
            PasarelaPagoConfigEntity saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        PasarelaConfigDTO response = pasarelaPagoService.crearConfiguracion(request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals("MERCADO_PAGO", response.getProveedor());
        assertTrue(response.getEsPredeterminada(), "La primera pasarela debe ser predeterminada");
        assertTrue(response.getHasAccessToken());
        assertTrue(response.getAccessToken().contains("****"), "El token debe estar enmascarado");
        verify(pasarelaPagoConfigRepository).desmarcarTodasPredeterminadas(eq(tenantId), eq(usuarioId), any());
    }

    @Test
    @DisplayName("Debe lanzar excepción si el proveedor no está soportado")
    void testCrearPasarelaProveedorInvalido() {
        PasarelaConfigCreateDTO request = PasarelaConfigCreateDTO.builder()
                .proveedor("BITCOIN_PAY")
                .publicKey("pk-test")
                .accessToken("at-test")
                .build();

        CondominioException ex = assertThrows(CondominioException.class,
                () -> pasarelaPagoService.crearConfiguracion(request, tenantId, usuarioId));

        assertEquals(CondominioErrorCode.ERR_PAGO_PASARELA_PROVEEDOR_NO_SOPORTADO, ex.getErrorCode());
    }

    @Test
    @DisplayName("Debe lanzar excepción si el proveedor ya existe en el condominio")
    void testCrearPasarelaDuplicada() {
        PasarelaConfigCreateDTO request = PasarelaConfigCreateDTO.builder()
                .proveedor("MERCADO_PAGO")
                .publicKey("pk-test")
                .accessToken("at-test")
                .build();

        when(pasarelaPagoConfigRepository.existsByTenantIdAndProveedorIgnoreCase(tenantId, "MERCADO_PAGO"))
                .thenReturn(true);

        CondominioException ex = assertThrows(CondominioException.class,
                () -> pasarelaPagoService.crearConfiguracion(request, tenantId, usuarioId));

        assertEquals(CondominioErrorCode.ERR_PAGO_PASARELA_DUPLICADA, ex.getErrorCode());
    }

    @Test
    @DisplayName("Debe actualizar configuración preservando el token existente si el request envía asteriscos")
    void testActualizarPreservandoToken() {
        UUID id = entidadMp.getId();
        String tokenOriginalSandbox = entidadMp.getSandboxAccessToken();

        PasarelaConfigUpdateDTO request = PasarelaConfigUpdateDTO.builder()
                .publicKey("NUEVA-PUBLIC-KEY")
                .accessToken("TEST-****-****-321") // Máscara del frontend
                .modoPruebas(false)
                .build();

        when(pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadMp));
        when(pasarelaPagoConfigRepository.saveAndFlush(any(PasarelaPagoConfigEntity.class))).thenAnswer(i -> i.getArgument(0));

        PasarelaConfigDTO response = pasarelaPagoService.actualizarConfiguracion(id, request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals("NUEVA-PUBLIC-KEY", entidadMp.getPublicKey());
        assertFalse(entidadMp.getModoPruebas());
        assertEquals(tokenOriginalSandbox, entidadMp.getSandboxAccessToken(),
                "El token de sandbox en BD no debe ser sobrescrito por la máscara");
    }

    @Test
    @DisplayName("Debe alternar de Sandbox a Producción exitosamente si cuenta con credenciales productivas")
    void testCambiarAmbienteAProduccionExitoso() {
        UUID id = entidadMp.getId();
        when(pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadMp));
        when(pasarelaPagoConfigRepository.saveAndFlush(any(PasarelaPagoConfigEntity.class))).thenAnswer(i -> i.getArgument(0));

        PasarelaConfigDTO response = pasarelaPagoService.cambiarAmbiente(id, false, tenantId, usuarioId);

        assertNotNull(response);
        assertFalse(response.getModoPruebas());
        assertEquals("PROD-pk-987654321", response.getPublicKey());
        assertTrue(response.getHasAccessToken());
    }

    @Test
    @DisplayName("Debe rechazar el cambio a Producción si no existen credenciales productivas")
    void testCambiarAmbienteAProduccionFallaSinCredencialesProd() {
        UUID id = entidadMp.getId();
        entidadMp.setProdAccessToken(null);
        when(pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadMp));

        CondominioException ex = assertThrows(CondominioException.class,
                () -> pasarelaPagoService.cambiarAmbiente(id, false, tenantId, usuarioId));

        assertEquals(CondominioErrorCode.ERR_PAGO_PASARELA_CREDENCIALES_PROD_FALTANTES, ex.getErrorCode());
    }

    @Test
    @DisplayName("Debe marcar como predeterminada y desmarcar cualquier otra pasarela del mismo condominio")
    void testMarcarComoPredeterminada() {
        UUID nuevoId = UUID.randomUUID();
        PasarelaPagoConfigEntity pasarelaStripe = PasarelaPagoConfigEntity.builder()
                .id(nuevoId)
                .tenantId(tenantId)
                .proveedor("STRIPE")
                .esPredeterminada(false)
                .activo(true)
                .build();

        when(pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, nuevoId))
                .thenReturn(Optional.of(pasarelaStripe));

        pasarelaPagoService.marcarComoPredeterminada(nuevoId, tenantId, usuarioId);

        assertTrue(pasarelaStripe.getEsPredeterminada());
        assertTrue(pasarelaStripe.getActivo());
        verify(pasarelaPagoConfigRepository).desmarcarPredeterminadasPrevias(eq(tenantId), eq(nuevoId), eq(usuarioId), any());
        verify(pasarelaPagoConfigRepository).saveAndFlush(pasarelaStripe);
    }

    @Test
    @DisplayName("Debe cambiar estado activo y si se desactiva remover bandera predeterminada")
    void testCambiarEstadoDesactivaDefault() {
        UUID id = entidadMp.getId();
        when(pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadMp));

        pasarelaPagoService.cambiarEstado(id, false, tenantId, usuarioId);

        assertFalse(entidadMp.getActivo());
        assertFalse(entidadMp.getEsPredeterminada(), "Si se desactiva, debe perder la condición de predeterminada");
        verify(pasarelaPagoConfigRepository).save(entidadMp);
    }

    @Test
    @DisplayName("Debe realizar baja lógica por defecto en eliminación")
    void testEliminarConfiguracionSoftDelete() {
        UUID id = entidadMp.getId();
        when(pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadMp));

        pasarelaPagoService.eliminarConfiguracion(id, false, tenantId, usuarioId);

        assertFalse(entidadMp.getActivo());
        assertFalse(entidadMp.getEsPredeterminada());
        verify(pasarelaPagoConfigRepository).save(entidadMp);
        verify(pasarelaPagoConfigRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Debe eliminar físicamente si se especifica permanente=true")
    void testEliminarConfiguracionHardDelete() {
        UUID id = entidadMp.getId();
        when(pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadMp));

        pasarelaPagoService.eliminarConfiguracion(id, true, tenantId, usuarioId);

        verify(pasarelaPagoConfigRepository).delete(entidadMp);
    }

    @Test
    @DisplayName("Debe listar catálogo de proveedores indicando cuáles están configurados y activos")
    void testListarProveedoresDisponibles() {
        when(pasarelaPagoConfigRepository.findByTenantId(tenantId)).thenReturn(List.of(entidadMp));

        List<ProveedorPasarelaInfoDTO> proveedores = pasarelaPagoService.listarProveedoresDisponibles(tenantId);

        assertNotNull(proveedores);
        assertEquals(3, proveedores.size());

        ProveedorPasarelaInfoDTO mp = proveedores.stream()
                .filter(p -> "MERCADO_PAGO".equals(p.getCodigo()))
                .findFirst()
                .orElseThrow();

        assertTrue(mp.getConfigurado());
        assertTrue(mp.getActivo());
        assertTrue(mp.getEsPredeterminada());

        ProveedorPasarelaInfoDTO stripe = proveedores.stream()
                .filter(p -> "STRIPE".equals(p.getCodigo()))
                .findFirst()
                .orElseThrow();

        assertFalse(stripe.getConfigurado());
        assertNull(stripe.getConfiguracionId());
    }

    @Test
    @DisplayName("Debe validar testConexion para ambiente específico (Sandbox y Producción)")
    void testTestConexionAmbienteEspecifico() {
        when(pasarelaPagoConfigRepository.findByTenantIdAndProveedorIgnoreCase(tenantId, "MERCADO_PAGO"))
                .thenReturn(Optional.of(entidadMp));

        boolean sandboxOk = pasarelaPagoService.testConexion(tenantId, "MERCADO_PAGO", "SANDBOX");
        boolean prodOk = pasarelaPagoService.testConexion(tenantId, "MERCADO_PAGO", "PRODUCCION");

        assertTrue(sandboxOk);
        assertTrue(prodOk);
    }
}
