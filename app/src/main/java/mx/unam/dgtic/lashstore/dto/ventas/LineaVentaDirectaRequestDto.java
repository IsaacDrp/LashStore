package mx.unam.dgtic.lashstore.dto.ventas;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Línea de producto y cantidad solicitada en una venta directa en mostrador.
 */
public record LineaVentaDirectaRequestDto(
        @NotNull(message = "El identificador del producto es obligatorio")
        Integer idProducto,

        @NotNull(message = "La cantidad es obligatoria")
        @Positive(message = "La cantidad debe ser mayor que cero")
        Integer cantidad
) {
}
