package com.gotremi.core.exception;

import com.gotremi.core.response.ErrorNotificationResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorNotificationResponse> handleBusinessException(BusinessException ex) {
        log.warn("Regla de negocio no satisfecha [{}]: {}", ex.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(ex.getHttpStatus())
                .body(ErrorNotificationResponse.of(ex.getHttpStatus(), ex.getCodError(), ex.getMessage()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorNotificationResponse> handleResourceNotFoundException(ResourceNotFoundException ex) {
        log.warn("Recurso no encontrado [{}]: {}", ex.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(ex.getHttpStatus())
                .body(ErrorNotificationResponse.of(ex.getHttpStatus(), ex.getCodError(), ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorNotificationResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
        String validationErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));

        SystemErrorCode code = SystemErrorCode.ERR_VALIDATION_FAILED;
        String message = (validationErrors != null && !validationErrors.isBlank()) ? validationErrors : code.getDefaultMessage();

        log.warn("Fallo de validación de campos [{}]: {}", code.getCodError(), message);
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), message));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorNotificationResponse> handleConstraintViolationException(ConstraintViolationException ex) {
        String violations = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining(", "));

        SystemErrorCode code = SystemErrorCode.ERR_CONSTRAINT_VIOLATION;
        String message = (violations != null && !violations.isBlank()) ? violations : code.getDefaultMessage();

        log.warn("Violación de restricciones de validación [{}]: {}", code.getCodError(), message);
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorNotificationResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_HTTP_MESSAGE_NOT_READABLE;
        log.warn("Cuerpo de la petición HTTP no legible o malformado [{}]: {}", code.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorNotificationResponse> handleMissingServletRequestParameterException(MissingServletRequestParameterException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_MISSING_REQUEST_PARAM;
        String message = String.format("El parámetro obligatorio de solicitud '%s' no está presente.", ex.getParameterName());
        log.warn("Parámetro de solicitud ausente [{}]: {}", code.getCodError(), message);
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), message));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorNotificationResponse> handleMissingServletRequestPartException(MissingServletRequestPartException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_MISSING_REQUEST_PART;
        String message = String.format("La parte de archivo multipart obligatoria '%s' no está presente.", ex.getRequestPartName());
        log.warn("Parte multipart ausente [{}]: {}", code.getCodError(), message);
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), message));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorNotificationResponse> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_PARAM_TYPE_MISMATCH;
        String message = String.format("El parámetro '%s' posee un formato o tipo de dato inválido.", ex.getName());
        log.warn("Tipo de parámetro incompatible [{}]: {}", code.getCodError(), message);
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), message));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorNotificationResponse> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_MAX_UPLOAD_SIZE_EXCEEDED;
        log.warn("Tamaño de archivo excedido [{}]: {}", code.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ErrorNotificationResponse> handleMultipartException(MultipartException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_MULTIPART_PROCESSING;
        log.warn("Error en procesamiento multipart [{}]: {}", code.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorNotificationResponse> handleNoResourceFoundException(NoResourceFoundException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_RESOURCE_NOT_FOUND;
        log.warn("Endpoint o recurso estático no localizado [{}]: {}", code.getCodError(), ex.getResourcePath());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorNotificationResponse> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_METHOD_NOT_SUPPORTED;
        String message = String.format("El método HTTP '%s' no está soportado para esta ruta.", ex.getMethod());
        log.warn("Método HTTP no soportado [{}]: {}", code.getCodError(), message);
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), message));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorNotificationResponse> handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_MEDIA_TYPE_NOT_SUPPORTED;
        log.warn("Media type no soportado [{}]: {}", code.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ErrorNotificationResponse> handleHttpMediaTypeNotAcceptableException(HttpMediaTypeNotAcceptableException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_MEDIA_TYPE_NOT_ACCEPTABLE;
        log.warn("Media type no aceptable [{}]: {}", code.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    @ExceptionHandler({DataIntegrityViolationException.class, org.springframework.dao.OptimisticLockingFailureException.class})
    public ResponseEntity<ErrorNotificationResponse> handleDataIntegrityViolationException(Exception ex) {
        SystemErrorCode code = SystemErrorCode.ERR_DATA_INTEGRITY_VIOLATION;
        log.warn("Violación de integridad o conflicto de concurrencia en datos [{}]: {}", code.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorNotificationResponse> handleAccessDeniedException(AccessDeniedException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_ACCESS_DENIED;
        log.warn("Acceso denegado por autorización [{}]: {}", code.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    @ExceptionHandler({AuthenticationException.class, JwtException.class})
    public ResponseEntity<ErrorNotificationResponse> handleAuthenticationException(Exception ex) {
        SystemErrorCode code = isJwksConnectionError(ex)
                ? SystemErrorCode.ERR_OAUTH_JWKS_UNAVAILABLE
                : SystemErrorCode.ERR_AUTHENTICATION_REQUIRED;

        log.warn("Fallo de autenticación o validación de token [{}]: {}", code.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<ErrorNotificationResponse> handleIllegalArgumentException(RuntimeException ex) {
        SystemErrorCode code = SystemErrorCode.ERR_ILLEGAL_ARGUMENT;
        log.warn("Argumento o estado inválido [{}]: {}", code.getCodError(), ex.getMessage());
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(
                        code.getHttpStatus(),
                        code.getCodError(),
                        ex.getMessage() != null ? ex.getMessage() : code.getDefaultMessage()
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorNotificationResponse> handleGeneralException(Exception ex) {
        SystemErrorCode code = SystemErrorCode.ERR_INTERNAL_SERVER_ERROR;
        log.error("Error no controlado en el microservicio [{}]:", code.getCodError(), ex);
        return ResponseEntity
                .status(code.getHttpStatus())
                .body(ErrorNotificationResponse.of(code.getHttpStatus(), code.getCodError(), code.getDefaultMessage()));
    }

    private boolean isJwksConnectionError(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String msg = current.getMessage() != null ? current.getMessage().toLowerCase() : "";
            String cls = current.getClass().getName().toLowerCase();
            if (msg.contains("jwks") || msg.contains("connection refused")
                    || msg.contains("i/o error") || msg.contains("connectexception")
                    || msg.contains("remotekeysourceexception") || msg.contains("resourceaccessexception")
                    || cls.contains("remotekeysourceexception") || cls.contains("connectexception")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
