package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.ConstanciaVerificacionPublicaDTO;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.ConstanciaNoAdeudoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/condominio/public/constancias")
@RequiredArgsConstructor
@Tag(name = "Verificación Pública de Constancias (QR)", description = "Endpoint público sin token JWT para validar autenticidad, vigencia y estatus financiero de una Constancia de No Adeudo por folio")
public class ConstanciaPublicController {

    private final ConstanciaNoAdeudoService constanciaService;

    @GetMapping("/verificar/{folio}")
    @Operation(summary = "Verificar autenticidad y vigencia en tiempo real de una Constancia de No Adeudo por folio")
    public ResponseEntity<ApiResponse<ConstanciaVerificacionPublicaDTO>> verificarPorFolio(@PathVariable String folio) {
        ConstanciaVerificacionPublicaDTO response = constanciaService.verificarPorFolioPublico(folio);
        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                "Verificación pública de constancia ejecutada exitosamente."));
    }
}
