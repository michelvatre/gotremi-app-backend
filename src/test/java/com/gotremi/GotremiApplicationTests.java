package com.gotremi;

import com.gotremi.core.notification.service.NotificationService;
import net.javacrumbs.shedlock.core.LockProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.sql.DataSource;

@SpringBootTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:9000/oauth2/jwks"
})
class GotremiApplicationTests {

    @MockitoBean
    private DataSource dataSource;

    @MockitoBean
    private LockProvider lockProvider;

    @MockitoBean
    private NotificationService notificationService;

    @Test
    void contextLoads() {
        // Smoke test de carga de contexto sin requerir conexión física a BD
    }
}
