package mx.unam.dgtic.lashstore.dto.catalogo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Solicitud de alta o actualización de categoría cosmética (RF-05).
 */
public record CategoriaRequestDto(
        @NotBlank(message = "El nombre de la categoría es obligatorio")
        @Size(max = 50, message = "El nombre de la categoría no puede exceder 50 caracteres")
        String nombre,

        @Size(max = 250, message = "La descripción de la categoría no puede exceder 250 caracteres")
        String descripcion,

        @NotNull(message = "El identificador del usuario es obligatorio")
        Integer idUsuario
) {
}
