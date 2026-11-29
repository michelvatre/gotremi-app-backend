package com.gotremi.core.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.gotremi.core.exception.SystemErrorCode;
import com.gotremi.core.response.ErrorNotificationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.JwtException;

import java.io.IOException;
import java.net.ConnectException;

import static org.junit.jupiter.api.Assertions.*;

class SecurityExceptionHandlingTest {

    private RestAuthenticationEntryPoint authenticationEntryPoint;
    private RestAccessDeniedHandler accessDeniedHandler;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        authenticationEntryPoint = new RestAuthenticationEntryPoint(objectMapper);
        accessDeniedHandler = new RestAccessDeniedHandler(objectMapper);
    }

    @Test
    @DisplayName("RestAuthenticationEntryPoint debe retornar SYS-OPE-001 cuando el servidor OAuth / JWKS está caído")
    void shouldReturnSysOpe001WhenOAuthServerIsDown() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        ConnectException connectException = new ConnectException("Connection refused: getsockopt");
        JwtException jwtException = new JwtException("I/O error on GET request for \"http://localhost:9000/oauth2/jwks\": Connection refused", connectException);
        OAuth2AuthenticationException authException = new OAuth2AuthenticationException(new OAuth2Error("invalid_token"), jwtException);

        authenticationEntryPoint.commence(request, response, authException);

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/json"));

        ErrorNotificationResponse body = objectMapper.readValue(response.getContentAsString(), ErrorNotificationResponse.class);
        assertNotNull(body);
        assertNotNull(body.getNotificacion());
        assertEquals(SystemErrorCode.ERR_OAUTH_JWKS_UNAVAILABLE.getCodError(), body.getNotificacion().getCodError());
        assertEquals("401", body.getNotificacion().getHttpCode());
        assertTrue(body.getNotificacion().getMsgError().contains("JWKS"));
    }

    @Test
    @DisplayName("RestAuthenticationEntryPoint debe retornar SYS-AUT-001 para fallos de autenticación generales")
    void shouldReturnSysAut001ForStandardAuthFailure() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        BadCredentialsException authException = new BadCredentialsException("Token ausente");

        authenticationEntryPoint.commence(request, response, authException);

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/json"));

        ErrorNotificationResponse body = objectMapper.readValue(response.getContentAsString(), ErrorNotificationResponse.class);
        assertNotNull(body);
        assertNotNull(body.getNotificacion());
        assertEquals(SystemErrorCode.ERR_AUTHENTICATION_REQUIRED.getCodError(), body.getNotificacion().getCodError());
    }

    @Test
    @DisplayName("RestAccessDeniedHandler debe retornar SYS-AUT-002 con HTTP 403")
    void shouldReturnSysAut002ForAccessDenied() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        AccessDeniedException accessDeniedException = new AccessDeniedException("Forbidden");

        accessDeniedHandler.handle(request, response, accessDeniedException);

        assertEquals(403, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/json"));

        ErrorNotificationResponse body = objectMapper.readValue(response.getContentAsString(), ErrorNotificationResponse.class);
        assertNotNull(body);
        assertNotNull(body.getNotificacion());
        assertEquals(SystemErrorCode.ERR_ACCESS_DENIED.getCodError(), body.getNotificacion().getCodError());
        assertEquals("403", body.getNotificacion().getHttpCode());
    }
}
