package mx.unam.dgtic.lashstore.dto.inventario;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Solicitud de recepción directa de lote de mercancía sin módulo de compras (RF-06, ADR-004).
 */
public record RecepcionLoteRequestDto(
        @NotBlank(message = "El código de lote es obligatorio")
        @Size(max = 50, message = "El código de lote no puede exceder 50 caracteres")
        String codigoLote,

        LocalDate fechaVencimiento,

        @NotNull(message = "El stock inicial es obligatorio")
        @Min(value = 1, message = "El stock inicial debe ser mayor que cero")
        Integer stockInicial,

        @NotNull(message = "El costo unitario de compra es obligatorio")
        @DecimalMin(value = "0.00", message = "El costo unitario no puede ser negativo")
        @Digits(integer = 8, fraction = 2, message = "El costo unitario debe tener máximo 8 enteros y 2 decimales")
        BigDecimal costoCompraUnitario,

        @NotNull(message = "El identificador del usuario es obligatorio")
        Integer idUsuario
) {
}
