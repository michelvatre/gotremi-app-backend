package com.gotremi.core.config;

import com.gotremi.core.client.AuthM2mRoleSyncClient;
import com.gotremi.core.client.AuthTenantBrandingClient;
import com.gotremi.core.client.AuthUserLookupClient;
import com.gotremi.core.client.M2mTokenProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.time.Duration;

@Slf4j
@Configuration
public class AuthClientConfig {

    @Bean
    public AuthUserLookupClient authUserLookupClient(
            @Value("${app.services.auth-server-url:${spring.security.oauth2.resourceserver.jwt.issuer-uri:http://localhost:8080}}") String authServerUrl,
            @Value("${app.services.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${app.services.read-timeout-ms:5000}") int readTimeoutMs
    ) {
        log.info("Inicializando AuthUserLookupClient declarativo (@HttpExchange). BaseURL: {}", authServerUrl);

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        RestClient restClient = RestClient.builder()
                .baseUrl(authServerUrl)
                .requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
                        request.getHeaders().setBearerAuth(jwt.getTokenValue());
                    }
                    return execution.execute(request, body);
                })
                .build();

        RestClientAdapter adapter = RestClientAdapter.create(restClient);
        HttpServiceProxyFactory factory = HttpServiceProxyFactory.builderFor(adapter).build();
        return factory.createClient(AuthUserLookupClient.class);
    }

    @Bean
    public AuthM2mRoleSyncClient authM2mRoleSyncClient(
            M2mTokenProvider m2mTokenProvider,
            @Value("${app.services.auth-server-url:${spring.security.oauth2.resourceserver.jwt.issuer-uri:http://localhost:8080}}") String authServerUrl,
            @Value("${app.services.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${app.services.read-timeout-ms:5000}") int readTimeoutMs
    ) {
        log.info("Inicializando AuthM2mRoleSyncClient declarativo (@HttpExchange M2M). BaseURL: {}", authServerUrl);

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        RestClient restClient = RestClient.builder()
                .baseUrl(authServerUrl)
                .requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    String m2mToken = m2mTokenProvider.getAccessToken();
                    request.getHeaders().setBearerAuth(m2mToken);
                    return execution.execute(request, body);
                })
                .build();

        RestClientAdapter adapter = RestClientAdapter.create(restClient);
        HttpServiceProxyFactory factory = HttpServiceProxyFactory.builderFor(adapter).build();
        return factory.createClient(AuthM2mRoleSyncClient.class);
    }

    @Bean
    public AuthTenantBrandingClient authTenantBrandingClient(
            @Value("${app.services.auth-server-url:${spring.security.oauth2.resourceserver.jwt.issuer-uri:http://localhost:8080}}") String authServerUrl,
            @Value("${app.services.branding.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${app.services.branding.read-timeout-ms:3000}") int readTimeoutMs
    ) {
        log.info("Inicializando AuthTenantBrandingClient declarativo (@HttpExchange). BaseURL: {}", authServerUrl);

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        RestClient restClient = RestClient.builder()
                .baseUrl(authServerUrl)
                .requestFactory(requestFactory)
                .build();

        RestClientAdapter adapter = RestClientAdapter.create(restClient);
        HttpServiceProxyFactory factory = HttpServiceProxyFactory.builderFor(adapter).build();
        return factory.createClient(AuthTenantBrandingClient.class);
    }
}
