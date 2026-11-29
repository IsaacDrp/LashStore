package mx.unam.dgtic.lashstore.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades del motor programado del semáforo de caducidad bajo {@code America/Mexico_City}.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "lashstore.scheduler")
public class LashStoreSchedulerProperties {

    private boolean enabled = true;
    private String semaforoCron = "0 0/15 * * * *";
}
