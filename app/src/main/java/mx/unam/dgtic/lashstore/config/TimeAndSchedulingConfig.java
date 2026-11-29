package mx.unam.dgtic.lashstore.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Configuración del reloj oficial ({@code America/Mexico_City}, RNF-06) y del planificador de
 * tareas dinámico para el semáforo de caducidad (RNF-02).
 */
@Configuration
@EnableConfigurationProperties(LashStoreSchedulerProperties.class)
public class TimeAndSchedulingConfig {

    public static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");

    @Bean
    public Clock clock() {
        return Clock.system(ZONA_MEXICO);
    }

    @Bean
    public ThreadPoolTaskScheduler lashStoreTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("lashstore-sched-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(10);
        scheduler.initialize();
        return scheduler;
    }
}
