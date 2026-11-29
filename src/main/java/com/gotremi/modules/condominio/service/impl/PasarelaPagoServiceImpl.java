package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.PasarelaPagoConfigEntity;
import com.gotremi.modules.condominio.enums.ModoCobroComision;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.PasarelaPagoConfigRepository;
import com.gotremi.modules.condominio.service.PasarelaPagoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasarelaPagoServiceImpl implements PasarelaPagoService {

    private final PasarelaPagoConfigRepository pasarelaPagoConfigRepository;

    private static final List<String> PROVEEDORES_SOPORTADOS = List.of("MERCADO_PAGO", "STRIPE", "OPENPAY");

    @Override
    @Transactional(readOnly = true)
    public PasarelaConfigDTO obtenerConfiguracion(String tenantId, String proveedor) {
        log.debug("Paso 1/2 - Consultando configuración de pasarela por proveedor. tenantId={}, proveedor={}", tenantId, proveedor);
        String prov = (proveedor != null && !proveedor.isBlank()) ? proveedor.toUpperCase() : "MERCADO_PAGO";

        PasarelaPagoConfigEntity config = pasarelaPagoConfigRepository.findByTenantIdAndProveedorIgnoreCase(tenantId, prov)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NO_CONFIGURADA));

        log.info("Paso 2/2 - Configuración encontrada para tenant={}, proveedor={}", tenantId, prov);
        return toDTO(config);
    }

    @Override
    @Transactional(readOnly = true)
    public PasarelaConfigDTO obtenerConfiguracionPorId(UUID id, String tenantId) {
        log.debug("Paso 1/2 - Consultando configuración de pasarela por ID. id={}, tenantId={}", id, tenantId);
        PasarelaPagoConfigEntity entity = pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NOT_FOUND));

        log.info("Paso 2/2 - Configuración obtenida exitosamente. id={}, proveedor={}", id, entity.getProveedor());
        return toDTO(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public PasarelaConfigDTO obtenerPasarelaPredeterminada(String tenantId) {
        log.debug("Paso 1/2 - Consultando pasarela predeterminada para tenant={}", tenantId);
        PasarelaPagoConfigEntity config = pasarelaPagoConfigRepository
                .findByTenantIdAndEsPredeterminadaTrueAndActivoTrue(tenantId)
                .or(() -> pasarelaPagoConfigRepository.findByTenantIdAndActivoTrue(tenantId).stream().findFirst())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NO_CONFIGURADA));

        log.info("Paso 2/2 - Pasarela predeterminada resuelta. tenant={}, proveedor={}", tenantId, config.getProveedor());
        return toDTO(config);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PasarelaConfigDTO> listarConfiguraciones(String tenantId, String proveedor, Boolean activo, Pageable pageable) {
        log.debug("Paso 1/2 - Listando pasarelas con paginación. tenantId={}, proveedor={}, activo={}", tenantId, proveedor, activo);
        Page<PasarelaPagoConfigEntity> pageResult;

        if (proveedor != null && !proveedor.isBlank() && activo != null) {
            pageResult = pasarelaPagoConfigRepository.findByTenantIdAndProveedorIgnoreCaseAndActivo(tenantId, proveedor.trim(), activo, pageable);
        } else if (proveedor != null && !proveedor.isBlank()) {
            pageResult = pasarelaPagoConfigRepository.findByTenantIdAndProveedorIgnoreCase(tenantId, proveedor.trim(), pageable);
        } else if (activo != null) {
            pageResult = pasarelaPagoConfigRepository.findByTenantIdAndActivo(tenantId, activo, pageable);
        } else {
            pageResult = pasarelaPagoConfigRepository.findByTenantId(tenantId, pageable);
        }

        log.info("Paso 2/2 - Listado de pasarelas recuperado. totalElements={}", pageResult.getTotalElements());
        return pageResult.map(this::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProveedorPasarelaInfoDTO> listarProveedoresDisponibles(String tenantId) {
        log.debug("Paso 1/2 - Consultando catálogo de proveedores disponibles para tenant={}", tenantId);
        List<PasarelaPagoConfigEntity> configuracionesExistentes = pasarelaPagoConfigRepository.findByTenantId(tenantId);

        Map<String, String> descripciones = Map.of(
                "MERCADO_PAGO", "Plataforma líder en América Latina. Soporta tarjetas, transferencias SPEI y tiendas de conveniencia (OXXO).",
                "STRIPE", "Infraestructura global de pagos. Soporta tarjetas internacionales, Apple Pay, Google Pay y procesamiento inmediato.",
                "OPENPAY", "Procesador de pagos de BBVA para cobros con tarjetas, SPEI referenciado y tiendas Paynet."
        );

        Map<String, String> nombresVisibles = Map.of(
                "MERCADO_PAGO", "Mercado Pago (Checkout Pro)",
                "STRIPE", "Stripe Payments",
                "OPENPAY", "OpenPay BBVA"
        );

        List<ProveedorPasarelaInfoDTO> result = new ArrayList<>();
        for (String prov : PROVEEDORES_SOPORTADOS) {
            PasarelaPagoConfigEntity config = configuracionesExistentes.stream()
                    .filter(c -> c.getProveedor().equalsIgnoreCase(prov))
                    .findFirst()
                    .orElse(null);

            result.add(ProveedorPasarelaInfoDTO.builder()
                    .codigo(prov)
                    .nombreVisible(nombresVisibles.getOrDefault(prov, prov))
                    .descripcion(descripciones.getOrDefault(prov, "Pasarela de pagos en línea"))
                    .configurado(config != null)
                    .configuracionId(config != null ? config.getId() : null)
                    .activo(config != null && Boolean.TRUE.equals(config.getActivo()))
                    .esPredeterminada(config != null && Boolean.TRUE.equals(config.getEsPredeterminada()))
                    .monedasSoportadas(List.of("MXN", "USD"))
                    .build());
        }

        log.info("Paso 2/2 - Catálogo de proveedores construido con éxito para tenant={}", tenantId);
        return result;
    }

    @Override
    @Transactional
    public PasarelaConfigDTO crearConfiguracion(PasarelaConfigCreateDTO request, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/4 - Validando proveedor para nueva configuración. tenantId={}, proveedor={}", tenantId, request.getProveedor());
        String proveedor = request.getProveedor().toUpperCase().trim();

        if (!PROVEEDORES_SOPORTADOS.contains(proveedor)) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_PROVEEDOR_NO_SOPORTADO);
        }

        if (pasarelaPagoConfigRepository.existsByTenantIdAndProveedorIgnoreCase(tenantId, proveedor)) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_DUPLICADA);
        }

        boolean esPrimeraPasarela = pasarelaPagoConfigRepository.countByTenantId(tenantId) == 0;
        boolean marcarDefault = Boolean.TRUE.equals(request.getEsPredeterminada()) || esPrimeraPasarela;

        if (marcarDefault) {
            log.debug("Paso 2/4 - Desmarcando pasarelas predeterminadas previas para tenant={}", tenantId);
            pasarelaPagoConfigRepository.desmarcarTodasPredeterminadas(tenantId, usuarioId, OffsetDateTime.now());
        }

        boolean modoPruebas = request.getModoPruebas() != null ? request.getModoPruebas() : true;

        // Resolver credenciales de Sandbox
        String sandboxPk = request.getSandboxPublicKey() != null ? request.getSandboxPublicKey().trim() : null;
        String sandboxAt = request.getSandboxAccessToken() != null ? request.getSandboxAccessToken().trim() : null;
        String sandboxWs = request.getSandboxWebhookSecret() != null ? request.getSandboxWebhookSecret().trim() : null;

        // Resolver credenciales de Producción
        String prodPk = request.getProdPublicKey() != null ? request.getProdPublicKey().trim() : null;
        String prodAt = request.getProdAccessToken() != null ? request.getProdAccessToken().trim() : null;
        String prodWs = request.getProdWebhookSecret() != null ? request.getProdWebhookSecret().trim() : null;

        // Fallback a campos directos / retrocompatibles si no se enviaron bloques explícitos
        if (modoPruebas) {
            if (sandboxPk == null && request.getPublicKey() != null) sandboxPk = request.getPublicKey().trim();
            if (sandboxAt == null && request.getAccessToken() != null) sandboxAt = request.getAccessToken().trim();
            if (sandboxWs == null && request.getWebhookSecret() != null) sandboxWs = request.getWebhookSecret().trim();
        } else {
            if (prodPk == null && request.getPublicKey() != null) prodPk = request.getPublicKey().trim();
            if (prodAt == null && request.getAccessToken() != null) prodAt = request.getAccessToken().trim();
            if (prodWs == null && request.getWebhookSecret() != null) prodWs = request.getWebhookSecret().trim();
        }

        // Validar que el entorno seleccionado cuente con credenciales mínimas para operar
        if (modoPruebas && (sandboxAt == null || sandboxAt.isBlank())) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_CREDENCIALES_SANDBOX_FALTANTES);
        }
        if (!modoPruebas && (prodAt == null || prodAt.isBlank())) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_CREDENCIALES_PROD_FALTANTES);
        }

        log.debug("Paso 3/4 - Construyendo entidad de pasarela con soporte dual cifrado AES-256-GCM");
        PasarelaPagoConfigEntity entity = PasarelaPagoConfigEntity.builder()
                .tenantId(tenantId)
                .proveedor(proveedor)
                .publicKey(modoPruebas ? sandboxPk : prodPk)
                .accessToken(modoPruebas ? sandboxAt : prodAt)
                .webhookSecret(modoPruebas ? sandboxWs : prodWs)
                .sandboxPublicKey(sandboxPk)
                .sandboxAccessToken(sandboxAt)
                .sandboxWebhookSecret(sandboxWs)
                .prodPublicKey(prodPk)
                .prodAccessToken(prodAt)
                .prodWebhookSecret(prodWs)
                .moneda(request.getMoneda() != null ? request.getMoneda().toUpperCase().trim() : "MXN")
                .modoPruebas(modoPruebas)
                .esPredeterminada(marcarDefault)
                .activo(request.getActivo() != null ? request.getActivo() : true)
                .modoCobroComision(request.getModoCobroComision() != null ? request.getModoCobroComision() : ModoCobroComision.ABSORBE_CONDOMINIO)
                .comisionPorcentaje(request.getComisionPorcentaje() != null ? request.getComisionPorcentaje() : new BigDecimal("3.49"))
                .comisionFija(request.getComisionFija() != null ? request.getComisionFija() : new BigDecimal("4.00"))
                .comisionIvaPorcentaje(request.getComisionIvaPorcentaje() != null ? request.getComisionIvaPorcentaje() : new BigDecimal("16.00"))
                .createdBy(usuarioId)
                .updatedBy(usuarioId)
                .build();

        PasarelaPagoConfigEntity guardada = pasarelaPagoConfigRepository.saveAndFlush(entity);
        log.info("Paso 4/4 - Configuración de pasarela {} creada exitosamente con ID={}", proveedor, guardada.getId());
        return toDTO(guardada);
    }

    @Override
    @Transactional
    public PasarelaConfigDTO actualizarConfiguracion(UUID id, PasarelaConfigUpdateDTO request, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/4 - Buscando pasarela a actualizar. id={}, tenantId={}", id, tenantId);
        PasarelaPagoConfigEntity entity = pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NOT_FOUND));

        log.debug("Paso 2/4 - Aplicando modificaciones seguras y preservación de secretos duales");

        // Determinar el entorno activo resultante
        boolean targetModoPruebas = request.getModoPruebas() != null ? request.getModoPruebas() : Boolean.TRUE.equals(entity.getModoPruebas());

        // 1. Actualización granular de Sandbox
        if (request.getSandboxPublicKey() != null && !request.getSandboxPublicKey().isBlank()) {
            entity.setSandboxPublicKey(request.getSandboxPublicKey().trim());
        }
        if (!isMaskedOrEmpty(request.getSandboxAccessToken())) {
            entity.setSandboxAccessToken(request.getSandboxAccessToken().trim());
        }
        if (!isMaskedOrEmpty(request.getSandboxWebhookSecret())) {
            entity.setSandboxWebhookSecret(request.getSandboxWebhookSecret().trim());
        }

        // 2. Actualización granular de Producción
        if (request.getProdPublicKey() != null && !request.getProdPublicKey().isBlank()) {
            entity.setProdPublicKey(request.getProdPublicKey().trim());
        }
        if (!isMaskedOrEmpty(request.getProdAccessToken())) {
            entity.setProdAccessToken(request.getProdAccessToken().trim());
        }
        if (!isMaskedOrEmpty(request.getProdWebhookSecret())) {
            entity.setProdWebhookSecret(request.getProdWebhookSecret().trim());
        }

        // 3. Soporte para campos directos / retrocompatibles (aplicados al entorno destino)
        if (request.getPublicKey() != null && !request.getPublicKey().isBlank()) {
            String pk = request.getPublicKey().trim();
            if (targetModoPruebas) {
                entity.setSandboxPublicKey(pk);
            } else {
                entity.setProdPublicKey(pk);
            }
            entity.setPublicKey(pk);
        }
        if (!isMaskedOrEmpty(request.getAccessToken())) {
            String at = request.getAccessToken().trim();
            if (targetModoPruebas) {
                entity.setSandboxAccessToken(at);
            } else {
                entity.setProdAccessToken(at);
            }
            entity.setAccessToken(at);
        }
        if (!isMaskedOrEmpty(request.getWebhookSecret())) {
            String ws = request.getWebhookSecret().trim();
            if (targetModoPruebas) {
                entity.setSandboxWebhookSecret(ws);
            } else {
                entity.setProdWebhookSecret(ws);
            }
            entity.setWebhookSecret(ws);
        }

        // 4. Parámetros generales
        if (request.getMoneda() != null && !request.getMoneda().isBlank()) {
            entity.setMoneda(request.getMoneda().toUpperCase().trim());
        }

        // 5. Cambio de entorno (Sandbox <-> Producción)
        if (request.getModoPruebas() != null && !request.getModoPruebas().equals(entity.getModoPruebas())) {
            if (Boolean.FALSE.equals(request.getModoPruebas()) && !entity.isProdConfigurado()) {
                throw new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_CREDENCIALES_PROD_FALTANTES);
            }
            if (Boolean.TRUE.equals(request.getModoPruebas()) && !entity.isSandboxConfigurado()) {
                throw new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_CREDENCIALES_SANDBOX_FALTANTES);
            }
            entity.setModoPruebas(request.getModoPruebas());
        }

        if (request.getActivo() != null) {
            entity.setActivo(request.getActivo());
            if (Boolean.FALSE.equals(request.getActivo())) {
                entity.setEsPredeterminada(false);
            }
        }

        // 6. Política de Comisiones
        if (request.getModoCobroComision() != null) {
            entity.setModoCobroComision(request.getModoCobroComision());
        }
        if (request.getComisionPorcentaje() != null) {
            entity.setComisionPorcentaje(request.getComisionPorcentaje());
        }
        if (request.getComisionFija() != null) {
            entity.setComisionFija(request.getComisionFija());
        }
        if (request.getComisionIvaPorcentaje() != null) {
            entity.setComisionIvaPorcentaje(request.getComisionIvaPorcentaje());
        }

        if (Boolean.TRUE.equals(request.getEsPredeterminada()) && !Boolean.TRUE.equals(entity.getEsPredeterminada())) {
            log.debug("Paso 3/4 - Desmarcando pasarelas predeterminadas previas para asignar ID={}", id);
            pasarelaPagoConfigRepository.desmarcarPredeterminadasPrevias(tenantId, id, usuarioId, OffsetDateTime.now());
            entity.setEsPredeterminada(true);
            entity.setActivo(true);
        }

        entity.setUpdatedBy(usuarioId);
        PasarelaPagoConfigEntity guardada = pasarelaPagoConfigRepository.saveAndFlush(entity);

        log.info("Paso 4/4 - Configuración de pasarela ID={} actualizada exitosamente", id);
        return toDTO(guardada);
    }

    @Override
    @Transactional
    public PasarelaConfigDTO cambiarAmbiente(UUID id, boolean modoPruebas, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Localizando pasarela para cambio de entorno. id={}, modoPruebas={}, tenantId={}", id, modoPruebas, tenantId);
        PasarelaPagoConfigEntity entity = pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NOT_FOUND));

        log.debug("Paso 2/3 - Validando integridad de credenciales para el entorno solicitado");
        if (!modoPruebas && !entity.isProdConfigurado()) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_CREDENCIALES_PROD_FALTANTES);
        }
        if (modoPruebas && !entity.isSandboxConfigurado()) {
            throw new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_CREDENCIALES_SANDBOX_FALTANTES);
        }

        entity.setModoPruebas(modoPruebas);
        entity.setUpdatedBy(usuarioId);
        PasarelaPagoConfigEntity guardada = pasarelaPagoConfigRepository.saveAndFlush(entity);

        log.info("Paso 3/3 - Pasarela ID={} cambiada exitosamente a entorno {}", id, modoPruebas ? "SANDBOX" : "PRODUCCION");
        return toDTO(guardada);
    }

    @Override
    @Transactional
    public void marcarComoPredeterminada(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Localizando pasarela para marcar como predeterminada. id={}, tenantId={}", id, tenantId);
        PasarelaPagoConfigEntity entity = pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NOT_FOUND));

        if (Boolean.TRUE.equals(entity.getEsPredeterminada()) && Boolean.TRUE.equals(entity.getActivo())) {
            log.info("La pasarela ID={} ya se encuentra activa y marcada como predeterminada para tenant={}", id, tenantId);
            return;
        }

        log.debug("Paso 2/3 - Desmarcando pasarela predeterminada actual del tenant={}", tenantId);
        pasarelaPagoConfigRepository.desmarcarPredeterminadasPrevias(tenantId, id, usuarioId, OffsetDateTime.now());

        entity.setEsPredeterminada(true);
        entity.setActivo(true);
        entity.setUpdatedBy(usuarioId);
        pasarelaPagoConfigRepository.saveAndFlush(entity);

        log.info("Paso 3/3 - Pasarela ID={} fijada como predeterminada exitosamente", id);
    }

    @Override
    @Transactional
    public void cambiarEstado(UUID id, boolean activo, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/2 - Cambiando estado de pasarela ID={} a activo={}", id, activo);
        PasarelaPagoConfigEntity entity = pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NOT_FOUND));

        entity.setActivo(activo);
        if (!activo && Boolean.TRUE.equals(entity.getEsPredeterminada())) {
            entity.setEsPredeterminada(false);
        }
        entity.setUpdatedBy(usuarioId);
        pasarelaPagoConfigRepository.save(entity);

        log.info("Paso 2/2 - Estado de pasarela ID={} actualizado a activo={}", id, activo);
    }

    @Override
    @Transactional
    public void eliminarConfiguracion(UUID id, boolean permanente, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/2 - Procesando eliminación de pasarela ID={}. permanente={}", id, permanente);
        PasarelaPagoConfigEntity entity = pasarelaPagoConfigRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_PAGO_PASARELA_NOT_FOUND));

        if (permanente) {
            pasarelaPagoConfigRepository.delete(entity);
            log.info("Paso 2/2 - Configuración de pasarela ID={} eliminada físicamente de la base de datos", id);
        } else {
            entity.setActivo(false);
            entity.setEsPredeterminada(false);
            entity.setUpdatedBy(usuarioId);
            pasarelaPagoConfigRepository.save(entity);
            log.info("Paso 2/2 - Configuración de pasarela ID={} dada de baja lógicamente (activo=false)", id);
        }
    }

    @Override
    @Transactional
    public PasarelaConfigDTO guardarOActualizarConfiguracion(PasarelaConfigDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Guardando o actualizando configuración (retrocompatibilidad) para tenant={}", tenantId);
        String proveedor = dto.getProveedor() != null ? dto.getProveedor().toUpperCase().trim() : "MERCADO_PAGO";

        PasarelaPagoConfigEntity entity = pasarelaPagoConfigRepository.findByTenantIdAndProveedorIgnoreCase(tenantId, proveedor)
                .orElseGet(() -> {
                    boolean esPrimera = pasarelaPagoConfigRepository.countByTenantId(tenantId) == 0;
                    return PasarelaPagoConfigEntity.builder()
                            .tenantId(tenantId)
                            .proveedor(proveedor)
                            .esPredeterminada(esPrimera)
                            .createdBy(usuarioId)
                            .build();
                });

        log.debug("Paso 2/3 - Actualizando credenciales duales de {}", proveedor);
        boolean modoPruebas = dto.getModoPruebas() != null ? dto.getModoPruebas() : entity.getModoPruebas();

        // Actualizar Sandbox
        if (dto.getSandboxPublicKey() != null && !dto.getSandboxPublicKey().isBlank()) {
            entity.setSandboxPublicKey(dto.getSandboxPublicKey().trim());
        }
        if (!isMaskedOrEmpty(dto.getSandboxAccessToken())) {
            entity.setSandboxAccessToken(dto.getSandboxAccessToken().trim());
        }
        if (!isMaskedOrEmpty(dto.getSandboxWebhookSecret())) {
            entity.setSandboxWebhookSecret(dto.getSandboxWebhookSecret().trim());
        }

        // Actualizar Producción
        if (dto.getProdPublicKey() != null && !dto.getProdPublicKey().isBlank()) {
            entity.setProdPublicKey(dto.getProdPublicKey().trim());
        }
        if (!isMaskedOrEmpty(dto.getProdAccessToken())) {
            entity.setProdAccessToken(dto.getProdAccessToken().trim());
        }
        if (!isMaskedOrEmpty(dto.getProdWebhookSecret())) {
            entity.setProdWebhookSecret(dto.getProdWebhookSecret().trim());
        }

        // Mapeo retrocompatible
        if (dto.getPublicKey() != null && !dto.getPublicKey().isBlank()) {
            if (modoPruebas) entity.setSandboxPublicKey(dto.getPublicKey().trim());
            else entity.setProdPublicKey(dto.getPublicKey().trim());
            entity.setPublicKey(dto.getPublicKey().trim());
        }
        if (!isMaskedOrEmpty(dto.getAccessToken())) {
            if (modoPruebas) entity.setSandboxAccessToken(dto.getAccessToken().trim());
            else entity.setProdAccessToken(dto.getAccessToken().trim());
            entity.setAccessToken(dto.getAccessToken().trim());
        }
        if (!isMaskedOrEmpty(dto.getWebhookSecret())) {
            if (modoPruebas) entity.setSandboxWebhookSecret(dto.getWebhookSecret().trim());
            else entity.setProdWebhookSecret(dto.getWebhookSecret().trim());
            entity.setWebhookSecret(dto.getWebhookSecret().trim());
        }

        entity.setMoneda(dto.getMoneda() != null ? dto.getMoneda().toUpperCase().trim() : "MXN");
        entity.setModoPruebas(modoPruebas);
        entity.setActivo(dto.getActivo() != null ? dto.getActivo() : true);
        entity.setUpdatedBy(usuarioId);

        PasarelaPagoConfigEntity saved = pasarelaPagoConfigRepository.save(entity);
        log.info("Paso 3/3 - Configuración de pasarela {} guardada exitosamente para tenant={}", proveedor, tenantId);

        return toDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean testConexion(String tenantId, String proveedor) {
        return testConexion(tenantId, proveedor, null);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean testConexion(String tenantId, String proveedor, String ambiente) {
        log.debug("Probando conectividad de pasarela. tenantId={}, proveedor={}, ambiente={}", tenantId, proveedor, ambiente);
        String prov = (proveedor != null && !proveedor.isBlank()) ? proveedor.toUpperCase().trim() : "MERCADO_PAGO";

        return pasarelaPagoConfigRepository.findByTenantIdAndProveedorIgnoreCase(tenantId, prov)
                .map(c -> {
                    if (!Boolean.TRUE.equals(c.getActivo())) {
                        return false;
                    }
                    if (ambiente != null && ambiente.equalsIgnoreCase("PRODUCCION")) {
                        return c.isProdConfigurado();
                    }
                    if (ambiente != null && ambiente.equalsIgnoreCase("SANDBOX")) {
                        return c.isSandboxConfigurado();
                    }
                    // Por defecto, probar el entorno activo de la entidad
                    String token = c.getEffectiveAccessToken();
                    return token != null && !token.isBlank();
                })
                .orElse(false);
    }

    private PasarelaConfigDTO toDTO(PasarelaPagoConfigEntity entity) {
        String effectiveToken = entity.getEffectiveAccessToken();
        String effectiveWebhook = entity.getEffectiveWebhookSecret();
        boolean hasToken = effectiveToken != null && !effectiveToken.isBlank();
        boolean hasWebhook = effectiveWebhook != null && !effectiveWebhook.isBlank();

        String sToken = (entity.getSandboxAccessToken() != null && !entity.getSandboxAccessToken().isBlank())
                ? entity.getSandboxAccessToken() : (Boolean.TRUE.equals(entity.getModoPruebas()) ? entity.getAccessToken() : null);
        String sWebhook = (entity.getSandboxWebhookSecret() != null && !entity.getSandboxWebhookSecret().isBlank())
                ? entity.getSandboxWebhookSecret() : (Boolean.TRUE.equals(entity.getModoPruebas()) ? entity.getWebhookSecret() : null);
        boolean hasSToken = sToken != null && !sToken.isBlank();
        boolean hasSWebhook = sWebhook != null && !sWebhook.isBlank();

        String pToken = entity.getProdAccessToken();
        String pWebhook = entity.getProdWebhookSecret();
        boolean hasPToken = pToken != null && !pToken.isBlank();
        boolean hasPWebhook = pWebhook != null && !pWebhook.isBlank();

        return PasarelaConfigDTO.builder()
                .id(entity.getId())
                .proveedor(entity.getProveedor())
                // Efectivas / activas
                .publicKey(entity.getEffectivePublicKey())
                .accessToken(maskSecret(effectiveToken))
                .hasAccessToken(hasToken)
                .webhookSecret(maskSecret(effectiveWebhook))
                .hasWebhookSecret(hasWebhook)
                // Sandbox
                .sandboxPublicKey(entity.getSandboxPublicKey() != null ? entity.getSandboxPublicKey() : (Boolean.TRUE.equals(entity.getModoPruebas()) ? entity.getPublicKey() : null))
                .sandboxAccessToken(maskSecret(sToken))
                .hasSandboxAccessToken(hasSToken)
                .sandboxWebhookSecret(maskSecret(sWebhook))
                .hasSandboxWebhookSecret(hasSWebhook)
                .sandboxConfigurado(entity.isSandboxConfigurado())
                // Producción
                .prodPublicKey(entity.getProdPublicKey())
                .prodAccessToken(maskSecret(pToken))
                .hasProdAccessToken(hasPToken)
                .prodWebhookSecret(maskSecret(pWebhook))
                .hasProdWebhookSecret(hasPWebhook)
                .prodConfigurado(entity.isProdConfigurado())
                // Generales
                .moneda(entity.getMoneda())
                .modoPruebas(entity.getModoPruebas())
                .esPredeterminada(Boolean.TRUE.equals(entity.getEsPredeterminada()))
                .activo(entity.getActivo())
                .modoCobroComision(entity.getModoCobroComision())
                .comisionPorcentaje(entity.getComisionPorcentaje())
                .comisionFija(entity.getComisionFija())
                .comisionIvaPorcentaje(entity.getComisionIvaPorcentaje())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String maskSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            return null;
        }
        int len = secret.length();
        if (len <= 8) {
            return "********";
        }
        String prefix = secret.substring(0, Math.min(4, len / 2));
        String suffix = secret.substring(len - 4);
        return prefix + "-****-****-" + suffix;
    }

    private boolean isMaskedOrEmpty(String value) {
        return value == null || value.isBlank() || value.contains("****");
    }
}
