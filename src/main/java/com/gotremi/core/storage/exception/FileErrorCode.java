package com.gotremi.core.storage.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum FileErrorCode {

    SUCCESS_UPLOAD("COF-OPER-001", HttpStatus.CREATED, "Archivo subido y registrado exitosamente."),
    SUCCESS_DOWNLOAD_PRESIGNED("COF-OPER-002", HttpStatus.OK, "URL prefirmada de descarga generada exitosamente."),
    SUCCESS_UPDATE("COF-OPER-003", HttpStatus.OK, "Archivo actualizado exitosamente."),
    SUCCESS_DELETE("COF-OPER-004", HttpStatus.OK, "Archivo eliminado exitosamente."),
    SUCCESS_PRESIGN_UPLOAD("COF-OPER-005", HttpStatus.CREATED, "URL prefirmada de carga directa generada exitosamente."),
    SUCCESS_CONFIRM_UPLOAD("COF-OPER-006", HttpStatus.OK, "Archivo confirmado y validado exitosamente."),

    ERR_FILE_EMPTY("COF-VAL-001", HttpStatus.BAD_REQUEST, "El archivo enviado se encuentra vacío o no fue proporcionado."),
    ERR_MAGIC_BYTES_MISMATCH("COF-VAL-002", HttpStatus.BAD_REQUEST, "Fallo de seguridad: La firma binaria real del archivo no corresponde a los tipos permitidos para la categoría especificada."),
    ERR_FILE_SIZE_EXCEEDED("COF-VAL-003", HttpStatus.BAD_REQUEST, "El tamaño del archivo excede el límite permitido para la categoría configurada."),
    ERR_CATEGORY_NOT_FOUND("COF-VAL-004", HttpStatus.BAD_REQUEST, "La categoría de archivo solicitada no está configurada en el sistema."),
    ERR_UPLOAD_NOT_PENDING("COF-VAL-005", HttpStatus.CONFLICT, "El archivo no se encuentra pendiente de confirmación o ya fue procesado."),
    ERR_UPLOAD_EXPIRED("COF-VAL-006", HttpStatus.GONE, "La sesión de carga directa ha expirado. Genere una nueva URL prefirmada."),
    ERR_OBJECT_NOT_UPLOADED("COF-VAL-007", HttpStatus.BAD_REQUEST, "El archivo aún no se encuentra cargado en el almacenamiento R2."),

    ERR_FILE_NOT_FOUND("COF-NOTF-001", HttpStatus.NOT_FOUND, "El archivo solicitado no existe o ha sido eliminado."),
    ERR_TENANT_ACCESS_DENIED("COF-SEC-001", HttpStatus.FORBIDDEN, "No tiene permisos para acceder o modificar archivos de este tenant."),

    ERR_STORAGE_COMMUNICATION("COF-EXT-001", HttpStatus.BAD_GATEWAY, "Error de comunicación con el servicio de almacenamiento Cloudflare R2."),
    ERR_INTERNAL_SERVER_ERROR("COF-SRV-500", HttpStatus.INTERNAL_SERVER_ERROR, "Ha ocurrido un error interno inesperado durante el procesamiento del archivo.");

    private final String codError;
    private final HttpStatus httpStatus;
    private final String defaultMessage;
}
