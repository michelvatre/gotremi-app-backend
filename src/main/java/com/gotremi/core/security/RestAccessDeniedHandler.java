package com.gotremi.core.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gotremi.core.exception.SystemErrorCode;
import com.gotremi.core.response.ErrorNotificationResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {

        SystemErrorCode errorCode = SystemErrorCode.ERR_ACCESS_DENIED;

        log.warn("Acceso denegado en filtro de seguridad [{}]: {}",
                errorCode.getCodError(), accessDeniedException != null ? accessDeniedException.getMessage() : "Sin permisos");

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
}
