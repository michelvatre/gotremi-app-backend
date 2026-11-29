package com.gotremi.core.exception;

import com.gotremi.core.response.ErrorNotificationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.net.ConnectException;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    @DisplayName("Debe manejar BusinessException con el código y mensaje definidos en la excepción")
    void shouldHandleBusinessException() {
        BusinessException ex = new BusinessException("COF-VAL-001", "Archivo no encontrado en catálogo", HttpStatus.BAD_REQUEST);
        ResponseEntity<ErrorNotificationResponse> response = handler.handleBusinessException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("COF-VAL-001", response.getBody().getNotificacion().getCodError());
        assertEquals("Archivo no encontrado en catálogo", response.getBody().getNotificacion().getMsgError());
    }

    @Test
    @DisplayName("Debe manejar JwtException por desconexión de JWKS con SYS-OPE-001")
    void shouldHandleJwtExceptionWithJwksConnectionError() {
        ConnectException rootCause = new ConnectException("Connection refused: getsockopt");
        JwtException ex = new JwtException("I/O error on GET request for \"http://localhost:9000/oauth2/jwks\": Connection refused", rootCause);

        ResponseEntity<ErrorNotificationResponse> response = handler.handleAuthenticationException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("SYS-OPE-001", response.getBody().getNotificacion().getCodError());
        assertTrue(response.getBody().getNotificacion().getMsgError().contains("JWKS"));
    }

    @Test
    @DisplayName("Debe manejar AuthenticationException estándar con SYS-AUT-001")
    void shouldHandleStandardAuthenticationException() {
        BadCredentialsException ex = new BadCredentialsException("Token inválido o expirado");

        ResponseEntity<ErrorNotificationResponse> response = handler.handleAuthenticationException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("SYS-AUT-001", response.getBody().getNotificacion().getCodError());
    }

    @Test
    @DisplayName("Debe manejar AccessDeniedException con SYS-AUT-002")
    void shouldHandleAccessDeniedException() {
        AccessDeniedException ex = new AccessDeniedException("No posee el rol de administrador");

        ResponseEntity<ErrorNotificationResponse> response = handler.handleAccessDeniedException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("SYS-AUT-002", response.getBody().getNotificacion().getCodError());
    }

    @Test
    @DisplayName("Debe manejar MissingServletRequestParameterException con SYS-REQ-002")
    void shouldHandleMissingRequestParamException() {
        MissingServletRequestParameterException ex = new MissingServletRequestParameterException("archivoId", "Long");

        ResponseEntity<ErrorNotificationResponse> response = handler.handleMissingServletRequestParameterException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("SYS-REQ-002", response.getBody().getNotificacion().getCodError());
        assertTrue(response.getBody().getNotificacion().getMsgError().contains("archivoId"));
    }

    @Test
    @DisplayName("Debe manejar MaxUploadSizeExceededException con SYS-FILE-001")
    void shouldHandleMaxUploadSizeExceededException() {
        MaxUploadSizeExceededException ex = new MaxUploadSizeExceededException(25 * 1024 * 1024);

        ResponseEntity<ErrorNotificationResponse> response = handler.handleMaxUploadSizeExceededException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.CONTENT_TOO_LARGE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("SYS-FILE-001", response.getBody().getNotificacion().getCodError());
    }

    @Test
    @DisplayName("Debe manejar HttpRequestMethodNotSupportedException con SYS-MTH-001")
    void shouldHandleMethodNotSupportedException() {
        HttpRequestMethodNotSupportedException ex = new HttpRequestMethodNotSupportedException("POST");

        ResponseEntity<ErrorNotificationResponse> response = handler.handleHttpRequestMethodNotSupportedException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("SYS-MTH-001", response.getBody().getNotificacion().getCodError());
    }

    @Test
    @DisplayName("Debe manejar DataIntegrityViolationException con SYS-DB-001")
    void shouldHandleDataIntegrityViolationException() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException("duplicate key value violates unique constraint");

        ResponseEntity<ErrorNotificationResponse> response = handler.handleDataIntegrityViolationException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("SYS-DB-001", response.getBody().getNotificacion().getCodError());
    }

    @Test
    @DisplayName("Debe manejar Exception genérica con SYS-SRV-500")
    void shouldHandleGenericException() {
        NullPointerException ex = new NullPointerException("NPE inesperado");

        ResponseEntity<ErrorNotificationResponse> response = handler.handleGeneralException(ex);

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("SYS-SRV-500", response.getBody().getNotificacion().getCodError());
    }
}
