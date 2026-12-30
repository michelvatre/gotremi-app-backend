package com.gotremi.core.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtBlacklistValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error REVOKED_TOKEN_ERROR = new OAuth2Error(
            "invalid_token",
            "El token JWT ha sido revocado.",
            null
    );

    private final JwtBlacklistService jwtBlacklistService;

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        if (jwt == null) {
            return OAuth2TokenValidatorResult.failure(REVOKED_TOKEN_ERROR);
        }
        if (jwtBlacklistService.isRevoked(jwt.getId(), jwt.getTokenValue())) {
            log.warn("Seguridad JWT: Token revocado detectado en blacklist Redis. sub={}, jti={}",
                    jwt.getSubject(), jwt.getId());
            return OAuth2TokenValidatorResult.failure(REVOKED_TOKEN_ERROR);
        }
        return OAuth2TokenValidatorResult.success();
    }
}
