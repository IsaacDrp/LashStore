package mx.unam.dgtic.lashstore.dto.soporte;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Solicitud administrativa para actualizar la expresión cron del semáforo de caducidad (RNF-02).
 */
public record SchedulerConfigActualizarRequestDto(
        @NotBlank(message = "La expresión cron es obligatoria")
        @Size(max = 100, message = "La expresión cron no puede exceder 100 caracteres")
        String expresionCron,

        @NotNull(message = "El identificador del usuario es obligatorio")
        Integer idUsuario
) {
}
