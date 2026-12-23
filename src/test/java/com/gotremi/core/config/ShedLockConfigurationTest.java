package com.gotremi.core.config;

import com.gotremi.modules.condominio.scheduler.BillingRecurrenteScheduler;
import com.gotremi.modules.condominio.scheduler.CargoEvidenciaCleanupScheduler;
import com.gotremi.modules.condominio.scheduler.MorosidadScheduler;
import com.gotremi.modules.condominio.scheduler.PagoReconciliacionScheduler;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ShedLockConfigurationTest {

    @Test
    @DisplayName("ShedLockConfig debe habilitar SchedulerLock con defaultLockAtMostFor=10m y crear JdbcTemplateLockProvider")
    void shouldConfigureJdbcTemplateLockProvider() {
        EnableSchedulerLock annotation = ShedLockConfig.class.getAnnotation(EnableSchedulerLock.class);
        assertNotNull(annotation);
        assertEquals("10m", annotation.defaultLockAtMostFor());

        ShedLockConfig config = new ShedLockConfig();
        DataSource dataSource = mock(DataSource.class);
        LockProvider lockProvider = config.lockProvider(dataSource);
        assertNotNull(lockProvider);
        assertInstanceOf(JdbcTemplateLockProvider.class, lockProvider);
    }

    @Test
    @DisplayName("Los 4 schedulers y los 2 catch-ups de arranque deben tener @SchedulerLock con nombres y tiempos esperados")
    void shouldAnnotateAllSchedulersAndCatchUpsWithSchedulerLock() throws Exception {
        assertSchedulerLock(PagoReconciliacionScheduler.class, "ejecutarReconciliacionPagosPasarela",
                "pago_reconciliacion", "14m", "1m");
        assertSchedulerLock(BillingRecurrenteScheduler.class, "ejecutarEmisionRecurrenteProgramada",
                "billing_recurrente", "25m", "2m");
        assertSchedulerLock(BillingRecurrenteScheduler.class, "ejecutarCatchUpAlIniciarServidor",
                "billing_recurrente", "25m", "2m");
        assertSchedulerLock(MorosidadScheduler.class, "ejecutarMorosidadProgramada",
                "morosidad_diaria", "25m", "2m");
        assertSchedulerLock(MorosidadScheduler.class, "ejecutarCatchUpAlIniciarServidor",
                "morosidad_diaria", "25m", "2m");
        assertSchedulerLock(CargoEvidenciaCleanupScheduler.class, "ejecutarLimpiezaProgramadaEvidencias",
                "cargo_evidencia_cleanup", "25m", "2m");
    }

    private void assertSchedulerLock(
            Class<?> targetClass,
            String methodName,
            String expectedName,
            String expectedLockAtMostFor,
            String expectedLockAtLeastFor) throws NoSuchMethodException {
        Method method = targetClass.getMethod(methodName);
        SchedulerLock lock = method.getAnnotation(SchedulerLock.class);
        assertNotNull(lock, targetClass.getSimpleName() + "." + methodName + " debe tener @SchedulerLock");
        assertEquals(expectedName, lock.name());
        assertEquals(expectedLockAtMostFor, lock.lockAtMostFor());
        assertEquals(expectedLockAtLeastFor, lock.lockAtLeastFor());
    }
}
