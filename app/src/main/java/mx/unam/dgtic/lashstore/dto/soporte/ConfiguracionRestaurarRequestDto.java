package mx.unam.dgtic.lashstore.dto.soporte;

import jakarta.validation.constraints.NotNull;

/**
 * Solicitud para restaurar un parámetro de configuración a su valor por defecto (RF-03, BR-01).
 */
public record ConfiguracionRestaurarRequestDto(
        @NotNull(message = "El identificador del usuario es obligatorio")
        Integer idUsuario
) {
}
