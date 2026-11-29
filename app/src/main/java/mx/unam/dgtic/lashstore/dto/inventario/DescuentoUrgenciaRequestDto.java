package mx.unam.dgtic.lashstore.dto.inventario;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Solicitud para asignar o modificar el porcentaje de descuento de liquidación en un lote
 * en estado {@code URGENCIA} (RF-08, BR-06).
 */
public record DescuentoUrgenciaRequestDto(
        @NotNull(message = "El porcentaje de descuento es obligatorio")
        @DecimalMin(value = "0.00", message = "El porcentaje de descuento no puede ser menor a 0.00")
        @DecimalMax(value = "90.00", message = "El porcentaje de descuento no puede superar 90.00")
        @Digits(integer = 2, fraction = 2, message = "El porcentaje de descuento debe tener máximo 2 enteros y 2 decimales")
        BigDecimal porcentajeDescuento,

        @NotNull(message = "El identificador del usuario autorizador es obligatorio")
        Integer idUsuario
) {
}
