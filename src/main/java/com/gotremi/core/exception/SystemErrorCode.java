package com.gotremi.core.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum SystemErrorCode {

    // Errores de Comunicación y Servicios Externos del Sistema
    ERR_OAUTH_JWKS_UNAVAILABLE("SYS-OPE-001", HttpStatus.UNAUTHORIZED, "Error de comunicación al validar claves JWKS con el servidor de autorización OAuth2. El servicio de autenticación no se encuentra disponible."),

    // Errores de Seguridad y Autenticación
    ERR_AUTHENTICATION_REQUIRED("SYS-AUT-001", HttpStatus.UNAUTHORIZED, "No autenticado. Token JWT ausente, inválido o expirado."),
    ERR_ACCESS_DENIED("SYS-AUT-002", HttpStatus.FORBIDDEN, "Acceso denegado. No posee los roles o permisos suficientes para realizar esta operación."),

    // Errores de Validación y Petición HTTP
    ERR_VALIDATION_FAILED("SYS-VAL-001", HttpStatus.BAD_REQUEST, "Entrada de datos inválida."),
    ERR_CONSTRAINT_VIOLATION("SYS-VAL-002", HttpStatus.BAD_REQUEST, "Violación de restricciones de validación."),
    ERR_HTTP_MESSAGE_NOT_READABLE("SYS-REQ-001", HttpStatus.BAD_REQUEST, "El cuerpo de la petición HTTP es inválido o no se pudo procesar."),
    ERR_MISSING_REQUEST_PARAM("SYS-REQ-002", HttpStatus.BAD_REQUEST, "Parámetro obligatorio de solicitud ausente."),
    ERR_MISSING_REQUEST_PART("SYS-REQ-003", HttpStatus.BAD_REQUEST, "Parte obligatoria de la petición multipart ausente."),
    ERR_PARAM_TYPE_MISMATCH("SYS-REQ-004", HttpStatus.BAD_REQUEST, "Tipo de dato o formato de parámetro inválido."),

    // Errores de Rutas y Métodos HTTP
    ERR_RESOURCE_NOT_FOUND("SYS-NOTF-001", HttpStatus.NOT_FOUND, "El recurso solicitado no fue encontrado en el servidor."),
    ERR_METHOD_NOT_SUPPORTED("SYS-MTH-001", HttpStatus.METHOD_NOT_ALLOWED, "Método HTTP no permitido para esta ruta."),
    ERR_MEDIA_TYPE_NOT_SUPPORTED("SYS-MTH-002", HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de contenido multimedia (Content-Type) no soportado."),
    ERR_MEDIA_TYPE_NOT_ACCEPTABLE("SYS-MTH-003", HttpStatus.NOT_ACCEPTABLE, "Tipo de medio no aceptable por el cliente (Accept header)."),

    // Errores de Persistencia y Base de Datos
    ERR_DATA_INTEGRITY_VIOLATION("SYS-DB-001", HttpStatus.CONFLICT, "Conflicto de integridad de datos en la base de datos."),

    // Errores de Archivos y Cargas
    ERR_MAX_UPLOAD_SIZE_EXCEEDED("SYS-FILE-001", HttpStatus.CONTENT_TOO_LARGE, "El tamaño del archivo cargado excede el límite máximo configurado."),
    ERR_MULTIPART_PROCESSING("SYS-FILE-002", HttpStatus.BAD_REQUEST, "Fallo al procesar la carga del archivo multipart."),

    // Errores de Argumentos y Estado
    ERR_ILLEGAL_ARGUMENT("SYS-ARG-001", HttpStatus.BAD_REQUEST, "Argumento o parámetro inválido para la operación solicitada."),

    // Error Inesperado de Servidor
    ERR_INTERNAL_SERVER_ERROR("SYS-SRV-500", HttpStatus.INTERNAL_SERVER_ERROR, "Ha ocurrido un error interno en el servidor. Por favor contacte al administrador.");

    private final String codError;
    private final HttpStatus httpStatus;
    private final String defaultMessage;
}
