package com.gotremi.core.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gotremi.core.exception.SystemErrorCode;
import com.gotremi.core.response.ErrorNotificationResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {

        SystemErrorCode errorCode = resolveErrorCode(authException);

        log.warn("Fallo de autenticación interceptado en el filtro de seguridad [{}]: {}",
                errorCode.getCodError(), authException != null ? authException.getMessage() : "Desconocido");

        ErrorNotificationResponse errorResponse = ErrorNotificationResponse.of(
                errorCode.getHttpStatus(),
                errorCode.getCodError(),
                errorCode.getDefaultMessage()
        );

        response.setStatus(errorCode.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
    }

    private SystemErrorCode resolveErrorCode(AuthenticationException authException) {
        if (authException == null) {
            return SystemErrorCode.ERR_AUTHENTICATION_REQUIRED;
        }

        Throwable cause = authException;
        while (cause != null) {
            String message = cause.getMessage() != null ? cause.getMessage().toLowerCase() : "";
            String className = cause.getClass().getName().toLowerCase();

            if (message.contains("jwks") || message.contains("connection refused")
                    || message.contains("i/o error") || message.contains("connectexception")
                    || message.contains("remotekeysourceexception") || message.contains("resourceaccessexception")
                    || className.contains("remotekeysourceexception") || className.contains("connectexception")) {
                return SystemErrorCode.ERR_OAUTH_JWKS_UNAVAILABLE;
            }
            cause = cause.getCause();
        }

        return SystemErrorCode.ERR_AUTHENTICATION_REQUIRED;
    }
}
