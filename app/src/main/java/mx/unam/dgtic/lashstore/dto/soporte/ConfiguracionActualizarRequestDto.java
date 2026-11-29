package mx.unam.dgtic.lashstore.dto.soporte;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Solicitud para actualizar un parámetro de {@code configuracion_sistema} (RF-03, BR-01).
 */
public record ConfiguracionActualizarRequestDto(
        @NotNull(message = "El valor del parámetro es obligatorio")
        @Size(max = 250, message = "El valor del parámetro no puede exceder 250 caracteres")
        String valor,

        @NotNull(message = "El identificador del usuario es obligatorio")
        Integer idUsuario
) {
}
