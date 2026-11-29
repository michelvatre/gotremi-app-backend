package com.gotremi.core.client.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Resumen público e informativo de usuario")
public record UserSummaryDTO(
        @Schema(description = "Identificador único de usuario", example = "ead93ba6-f15f-47f3-9ae9-650206d1127d")
        UUID id,

        @Schema(description = "Nombre de usuario", example = "juan.perez")
        String username,

        @Schema(description = "Correo electrónico", example = "juan.perez@mitre.com")
        String email,

        @Schema(description = "Nombre de pila", example = "Juan")
        String nombre,

        @Schema(description = "Apellidos", example = "Pérez González")
        String apellido,

        @Schema(description = "Nombre completo unificado", example = "Juan Pérez González")
        String nombreCompleto,

        @Schema(description = "Teléfono o número de contacto", example = "+52 55 1234 5678")
        String telefono,

        @Schema(description = "URL de foto de perfil", example = "https://storage.mitre.com/avatars/juan.png")
        String fotoPerfilUrl,

        @Schema(description = "Estatus de actividad del usuario", example = "true")
        boolean activo
) {
    public static UserSummaryDTO fallback(UUID id) {
        return new UserSummaryDTO(
                id,
                "desconocido",
                "no-disponible",
                "Usuario",
                "No Disponible",
                "Usuario No Disponible",
                null,
                null,
                false
        );
    }
}
