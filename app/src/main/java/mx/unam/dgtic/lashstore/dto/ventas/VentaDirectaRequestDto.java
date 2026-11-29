package mx.unam.dgtic.lashstore.dto.ventas;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Solicitud de liquidación inmediata de una venta directa en mostrador (RF-13, ADR-003, ADR-007).
 */
public record VentaDirectaRequestDto(
        @NotNull(message = "El identificador del cajero es obligatorio")
        Integer idCajero,

        @NotBlank(message = "El código del método de pago es obligatorio")
        @Size(max = 20, message = "El código del método de pago no debe exceder 20 caracteres")
        String codigoMetodoPago,

        @Size(max = 100, message = "La referencia del cliente no debe exceder 100 caracteres")
        String clienteReferencia,

        @Size(max = 100, message = "La referencia de pago no debe exceder 100 caracteres")
        String referenciaPago,

        @PositiveOrZero(message = "El monto recibido no puede ser negativo")
        BigDecimal montoRecibido,

        @NotEmpty(message = "La venta debe incluir al menos un producto")
        @Valid
        List<LineaVentaDirectaRequestDto> lineas
) {
}
