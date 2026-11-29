package mx.unam.dgtic.lashstore.dto.soporte;

import java.time.LocalDateTime;

/**
 * Estado actual y programación del motor {@code @Scheduled} del semáforo de caducidad (RNF-02, RNF-06).
 */
public record SchedulerConfigResponseDto(
        String clave,
        String expresionCron,
        String expresionDefecto,
        String zonaHoraria,
        boolean schedulerHabilitado,
        LocalDateTime proximaEjecucion,
        LocalDateTime ultimaEjecucion
) {
}
