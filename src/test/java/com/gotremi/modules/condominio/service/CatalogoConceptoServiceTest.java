package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.CatalogoConceptoRequestDTO;
import com.gotremi.modules.condominio.dto.CatalogoConceptoResponseDTO;
import com.gotremi.modules.condominio.dto.ConceptoDisponibleResidenteDTO;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.service.impl.CatalogoConceptoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CatalogoConceptoServiceTest {

    @Mock
    private CatalogoConceptoRepository conceptoRepository;

    @InjectMocks
    private CatalogoConceptoServiceImpl conceptoService;

    private final String tenantId = "tenant-condo-alpha";
    private final UUID usuarioId = UUID.randomUUID();
    private CatalogoConceptoEntity entidadBase;

    @BeforeEach
    void setUp() {
        entidadBase = CatalogoConceptoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .clave("MTTO_ORD_2026")
                .nombre("Mantenimiento Habitacional Ordinario")
                .descripcion("Cuota ordinaria mensual por lote habitado")
                .tipoCargo(TipoCargo.MTTO)
                .montoBase(BigDecimal.valueOf(1400.00))
                .esMontoEditable(false)
                .esRecurrente(true)
                .frecuencia(FrecuenciaConcepto.MENSUAL)
                .diaCorteSugerido(1)
                .diasParaVencimiento(10)
                .permiteSolicitudResidente(false)
                .activo(true)
                .build();
    }

    @Test
    @DisplayName("Debe crear un concepto exitosamente cuando los datos son válidos y la clave no existe")
    void testCrearConcepto_exitoso() {
        CatalogoConceptoRequestDTO request = new CatalogoConceptoRequestDTO(
                "TAG_RFID",
                "Tag de Acceso Vehicular",
                "Tag para portón principal",
                TipoCargo.SOLICITUD_TAG,
                BigDecimal.valueOf(200.00),
                false,
                false,
                FrecuenciaConcepto.EVENTUAL,
                null,
                5,
                true,
                "https://icons/tag.png",
                true
        );

        when(conceptoRepository.existsByTenantIdAndClave(tenantId, "TAG_RFID")).thenReturn(false);
        when(conceptoRepository.save(any(CatalogoConceptoEntity.class))).thenAnswer(i -> {
            CatalogoConceptoEntity e = i.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });

        CatalogoConceptoResponseDTO response = conceptoService.crearConcepto(request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals("TAG_RFID", response.clave());
        assertEquals("Tag de Acceso Vehicular", response.nombre());
        assertEquals(BigDecimal.valueOf(200.00), response.montoBase());
        assertTrue(response.permiteSolicitudResidente());
        verify(conceptoRepository, times(1)).save(any(CatalogoConceptoEntity.class));
    }

    @Test
    @DisplayName("Debe lanzar excepción al intentar crear un concepto con clave duplicada en el tenant")
    void testCrearConcepto_claveDuplicada_lanzaExcepcion() {
        CatalogoConceptoRequestDTO request = new CatalogoConceptoRequestDTO(
                "MTTO_ORD_2026",
                "Mantenimiento Duplicado",
                null,
                TipoCargo.MTTO,
                BigDecimal.valueOf(1400.00),
                false,
                true,
                FrecuenciaConcepto.MENSUAL,
                1,
                10,
                false,
                null,
                true
        );

        when(conceptoRepository.existsByTenantIdAndClave(tenantId, "MTTO_ORD_2026")).thenReturn(true);

        assertThrows(CondominioException.class, () ->
                conceptoService.crearConcepto(request, tenantId, usuarioId));

        verify(conceptoRepository, never()).save(any(CatalogoConceptoEntity.class));
    }

    @Test
    @DisplayName("Debe actualizar un concepto exitosamente")
    void testActualizarConcepto_exitoso() {
        UUID id = entidadBase.getId();
        CatalogoConceptoRequestDTO request = new CatalogoConceptoRequestDTO(
                "MTTO_ORD_2026",
                "Mantenimiento Habitacional 2026 Actualizado",
                "Incremento por asamblea general",
                TipoCargo.MTTO,
                BigDecimal.valueOf(1550.00),
                false,
                true,
                FrecuenciaConcepto.MENSUAL,
                1,
                10,
                false,
                null,
                true
        );

        when(conceptoRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadBase));
        when(conceptoRepository.existsByTenantIdAndClaveAndIdNot(tenantId, "MTTO_ORD_2026", id)).thenReturn(false);
        when(conceptoRepository.save(any(CatalogoConceptoEntity.class))).thenAnswer(i -> i.getArgument(0));

        CatalogoConceptoResponseDTO response = conceptoService.actualizarConcepto(id, request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(BigDecimal.valueOf(1550.00), response.montoBase());
        assertEquals("Mantenimiento Habitacional 2026 Actualizado", response.nombre());
        verify(conceptoRepository, times(1)).save(entidadBase);
    }

    @Test
    @DisplayName("Debe consultar concepto por ID exitosamente")
    void testObtenerConceptoPorId_exitoso() {
        UUID id = entidadBase.getId();
        when(conceptoRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadBase));

        CatalogoConceptoResponseDTO response = conceptoService.obtenerConceptoPorId(id, tenantId);

        assertNotNull(response);
        assertEquals(id, response.id());
        assertEquals("MTTO_ORD_2026", response.clave());
    }

    @Test
    @DisplayName("Debe consultar concepto por Clave exitosamente")
    void testObtenerConceptoPorClave_exitoso() {
        when(conceptoRepository.findByTenantIdAndClave(tenantId, "MTTO_ORD_2026")).thenReturn(Optional.of(entidadBase));

        CatalogoConceptoResponseDTO response = conceptoService.obtenerConceptoPorClave("mtto_ord_2026", tenantId);

        assertNotNull(response);
        assertEquals("MTTO_ORD_2026", response.clave());
    }

    @Test
    @DisplayName("Debe listar conceptos con filtros y paginación")
    void testListarConceptos_conFiltros() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<CatalogoConceptoEntity> page = new PageImpl<>(List.of(entidadBase), pageable, 1);

        when(conceptoRepository.findWithFilters(
                eq(tenantId), eq(true), eq(TipoCargo.MTTO), isNull(), isNull(), isNull(), eq(pageable)
        )).thenReturn(page);

        Page<CatalogoConceptoResponseDTO> result = conceptoService.listarConceptos(
                tenantId, true, TipoCargo.MTTO, null, null, null, pageable
        );

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("MTTO_ORD_2026", result.getContent().get(0).clave());
    }

    @Test
    @DisplayName("Debe listar conceptos disponibles para residentes para la tienda o catálogo de la app")
    void testListarConceptosDisponiblesResidente_exitoso() {
        CatalogoConceptoEntity tag = CatalogoConceptoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .clave("TAG_RFID")
                .nombre("Tag RFID")
                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                .montoBase(BigDecimal.valueOf(180))
                .permiteSolicitudResidente(true)
                .activo(true)
                .build();

        when(conceptoRepository.findByTenantIdAndPermiteSolicitudResidenteTrueAndActivoTrueOrderByNombreAsc(tenantId))
                .thenReturn(List.of(tag));

        List<ConceptoDisponibleResidenteDTO> list = conceptoService.listarConceptosDisponiblesResidente(tenantId);

        assertNotNull(list);
        assertEquals(1, list.size());
        assertEquals("TAG_RFID", list.get(0).clave());
        assertEquals(BigDecimal.valueOf(180), list.get(0).monto());
    }

    @Test
    @DisplayName("Debe listar conceptos disponibles para residentes con paginación y filtros para scroll infinito")
    void testListarConceptosDisponiblesResidente_paginado_exitoso() {
        CatalogoConceptoEntity tag = CatalogoConceptoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .clave("TAG_RFID")
                .nombre("Tag RFID Vehicular")
                .descripcion("Tag para acceso automático vehicular")
                .tipoCargo(TipoCargo.SOLICITUD_TAG)
                .montoBase(BigDecimal.valueOf(180))
                .permiteSolicitudResidente(true)
                .activo(true)
                .build();

        Pageable pageable = PageRequest.of(0, 15);
        Page<CatalogoConceptoEntity> pageMock = new PageImpl<>(List.of(tag), pageable, 1);

        when(conceptoRepository.findDisponiblesResidente(tenantId, TipoCargo.SOLICITUD_TAG, "tag", pageable))
                .thenReturn(pageMock);

        Page<ConceptoDisponibleResidenteDTO> result = conceptoService.listarConceptosDisponiblesResidente(
                tenantId, TipoCargo.SOLICITUD_TAG, "tag", pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getTotalPages());
        assertEquals("TAG_RFID", result.getContent().get(0).clave());
        assertEquals(BigDecimal.valueOf(180), result.getContent().get(0).monto());
        verify(conceptoRepository, times(1))
                .findDisponiblesResidente(tenantId, TipoCargo.SOLICITUD_TAG, "tag", pageable);
    }

    @Test
    @DisplayName("Debe cambiar estatus activo de un concepto")
    void testCambiarEstatusActivo() {
        UUID id = entidadBase.getId();
        when(conceptoRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadBase));
        when(conceptoRepository.save(any(CatalogoConceptoEntity.class))).thenAnswer(i -> i.getArgument(0));

        CatalogoConceptoResponseDTO response = conceptoService.cambiarEstatusActivo(id, false, tenantId, usuarioId);

        assertNotNull(response);
        assertFalse(response.activo());
        verify(conceptoRepository, times(1)).save(entidadBase);
    }

    @Test
    @DisplayName("Debe eliminar un concepto del catálogo")
    void testEliminarConcepto() {
        UUID id = entidadBase.getId();
        when(conceptoRepository.findByTenantIdAndId(tenantId, id)).thenReturn(Optional.of(entidadBase));

        conceptoService.eliminarConcepto(id, tenantId, usuarioId);

        verify(conceptoRepository, times(1)).delete(entidadBase);
    }
}
