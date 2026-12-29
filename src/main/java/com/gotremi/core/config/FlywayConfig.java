package com.gotremi.core.config;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

@Configuration
@ConditionalOnProperty(prefix = "spring.flyway", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FlywayConfig {

    @Value("${spring.flyway.schemas:util,public}")
    private String[] schemas;

    @Value("${spring.flyway.table:flyway_schema_history_gotremi}")
    private String table;

    @Value("${spring.flyway.locations:classpath:db/migration}")
    private String locations;

    @Value("${spring.flyway.baseline-on-migrate:true}")
    private boolean baselineOnMigrate;

    @Value("${spring.flyway.out-of-order:true}")
    private boolean outOfOrder;

    @Value("${app.flyway.repair-on-migrate:false}")
    private boolean repairOnMigrate;

    @Bean
    public Flyway flyway(DataSource dataSource) {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .schemas(schemas)
                .table(table)
                .locations(locations)
                .baselineOnMigrate(baselineOnMigrate)
                .outOfOrder(outOfOrder)
                .load();
        if (repairOnMigrate) {
            flyway.repair();
        }
        flyway.migrate();
        return flyway;
    }

    /**
     * Garantiza de forma nativa con Spring Framework 7 que EntityManagerFactory
     * espere la ejecución y migración de Flyway antes de validar el esquema JPA.
     */
    @Bean
    public static BeanFactoryPostProcessor entityManagerDependsOnFlyway() {
        return beanFactory -> {
            if (beanFactory.containsBeanDefinition("entityManagerFactory")) {
                beanFactory.getBeanDefinition("entityManagerFactory").setDependsOn("flyway");
            }
        };
    }
}
