package mx.unam.dgtic.lashstore.service.inventario;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.config.LashStoreSchedulerProperties;
import mx.unam.dgtic.lashstore.config.TimeAndSchedulingConfig;
import mx.unam.dgtic.lashstore.domain.soporte.ConfiguracionSistema;
import mx.unam.dgtic.lashstore.repository.soporte.ConfiguracionSistemaRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Ejecutor programado y reprogramable en caliente del semáforo de caducidad (RNF-02, RNF-06).
 * <p>Lee la expresión cron configurada en {@code configuracion_sistema} (clave
 * {@code CRON_SEMAFORO_CADUCIDAD}) si existe, o usa {@code lashstore.scheduler.semaforo-cron} como
 * respaldo sin insertar filas al arranque. Permanece desactivado cuando
 * {@code lashstore.scheduler.enabled = false}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SemaforoCaducidadScheduler {

    public static final String CLAVE_CRON_SEMAFORO = "CRON_SEMAFORO_CADUCIDAD";

    private final SemaforoCaducidadService semaforoCaducidadService;
    private final ConfiguracionSistemaRepository configuracionSistemaRepository;
    private final ThreadPoolTaskScheduler lashStoreTaskScheduler;
    private final LashStoreSchedulerProperties schedulerProperties;
    private final Clock clock;

    private final AtomicReference<String> expresionCronActiva = new AtomicReference<>();
    private final AtomicReference<LocalDateTime> ultimaEjecucion = new AtomicReference<>();
    private ScheduledFuture<?> tareaProgramada;

    @EventListener(ApplicationReadyEvent.class)
    public synchronized void iniciarAlArranque() {
        String cronInicial = configuracionSistemaRepository.findByClave(CLAVE_CRON_SEMAFORO)
                .map(ConfiguracionSistema::getValor)
                .filter(SemaforoCaducidadScheduler::esCronValido)
                .orElse(schedulerProperties.getSemaforoCron());

        expresionCronActiva.set(cronInicial);

        if (!schedulerProperties.isEnabled()) {
            log.info("Scheduler del semáforo de caducidad deshabilitado por configuración (cron={})", cronInicial);
            return;
        }

        ejecutarBarridoProgramado();
        programarConCron(cronInicial);
    }

    public int ejecutarBarridoProgramado() {
        int actualizados = semaforoCaducidadService.sincronizarTodosLosLotesActivos();
        ultimaEjecucion.set(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        log.info("Barrido del semáforo de caducidad completado: lotesActualizados={}", actualizados);
        return actualizados;
    }

    public synchronized void reprogramar(String nuevaExpresionCron) {
        CronExpression.parse(nuevaExpresionCron);
        expresionCronActiva.set(nuevaExpresionCron);

        if (!schedulerProperties.isEnabled()) {
            log.info("Expresión cron del semáforo actualizada en memoria con scheduler deshabilitado: {}",
                    nuevaExpresionCron);
            return;
        }

        programarConCron(nuevaExpresionCron);
    }

    public String obtenerExpresionCronVigente() {
        String actual = expresionCronActiva.get();
        if (actual != null && !actual.isBlank()) {
            return actual;
        }
        return configuracionSistemaRepository.findByClave(CLAVE_CRON_SEMAFORO)
                .map(ConfiguracionSistema::getValor)
                .filter(SemaforoCaducidadScheduler::esCronValido)
                .orElse(schedulerProperties.getSemaforoCron());
    }

    public String obtenerExpresionDefecto() {
        return schedulerProperties.getSemaforoCron();
    }

    public boolean estaHabilitado() {
        return schedulerProperties.isEnabled();
    }

    public LocalDateTime obtenerUltimaEjecucion() {
        return ultimaEjecucion.get();
    }

    public LocalDateTime calcularProximaEjecucion(String cron) {
        if (!schedulerProperties.isEnabled()) {
            return null;
        }
        CronExpression parsed = CronExpression.parse(cron);
        ZonedDateTime siguiente = parsed.next(ZonedDateTime.now(clock));
        return siguiente != null ? siguiente.toLocalDateTime().truncatedTo(ChronoUnit.SECONDS) : null;
    }

    @PreDestroy
    public synchronized void detener() {
        if (tareaProgramada != null) {
            tareaProgramada.cancel(false);
            tareaProgramada = null;
        }
    }

    private void programarConCron(String cron) {
        if (tareaProgramada != null) {
            tareaProgramada.cancel(false);
        }
        CronTrigger trigger = new CronTrigger(cron, TimeAndSchedulingConfig.ZONA_MEXICO);
        tareaProgramada = lashStoreTaskScheduler.schedule(this::ejecutarBarridoSeguro, trigger);
        log.info("Semáforo de caducidad programado con cron '{}' en zona {}",
                cron, TimeAndSchedulingConfig.ZONA_MEXICO.getId());
    }

    private void ejecutarBarridoSeguro() {
        try {
            ejecutarBarridoProgramado();
        } catch (Exception ex) {
            log.error("Error inesperado durante el barrido programado del semáforo de caducidad", ex);
        }
    }

    private static boolean esCronValido(String cron) {
        if (cron == null || cron.isBlank()) {
            return false;
        }
        try {
            CronExpression.parse(cron.trim());
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
