package mx.unam.dgtic.lashstore.dto.catalogo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Solicitud de alta o actualización de marca / fabricante con contacto directo (RF-05, ADR-004).
 */
public record MarcaRequestDto(
        @NotBlank(message = "El nombre de la marca es obligatorio")
        @Size(max = 50, message = "El nombre de la marca no puede exceder 50 caracteres")
        String nombre,

        @Size(max = 100, message = "El contacto de la marca no puede exceder 100 caracteres")
        String contacto,

        @Size(max = 20, message = "El teléfono no puede exceder 20 caracteres")
        @Pattern(regexp = "^$|^[0-9+\\-\\s()]{7,20}$", message = "El teléfono tiene un formato inválido")
        String telefono,

        @NotNull(message = "El identificador del usuario es obligatorio")
        Integer idUsuario
) {
}
