package mx.unam.dgtic.lashstore.dto.inventario;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Solicitud de alta o actualización administrativa de un producto del catálogo (RF-05).
 */
public record ProductoRequestDto(
        @NotBlank(message = "El código de barras es obligatorio")
        @Size(max = 50, message = "El código de barras no puede exceder 50 caracteres")
        String codigoBarras,

        @NotBlank(message = "El nombre del producto es obligatorio")
        @Size(max = 100, message = "El nombre del producto no puede exceder 100 caracteres")
        String nombre,

        @Size(max = 250, message = "La descripción del producto no puede exceder 250 caracteres")
        String descripcion,

        @NotNull(message = "El último precio de compra es obligatorio")
        @DecimalMin(value = "0.00", message = "El precio de compra no puede ser negativo")
        @Digits(integer = 8, fraction = 2, message = "El precio de compra debe tener máximo 8 enteros y 2 decimales")
        BigDecimal precioCompraUltimo,

        @NotNull(message = "El precio de venta sugerido es obligatorio")
        @DecimalMin(value = "0.00", message = "El precio de venta no puede ser negativo")
        @Digits(integer = 8, fraction = 2, message = "El precio de venta debe tener máximo 8 enteros y 2 decimales")
        BigDecimal precioVentaSugerido,

        @Min(value = 0, message = "El stock mínimo no puede ser negativo")
        Integer stockMinimo,

        @NotNull(message = "El indicador de producto perecedero es obligatorio")
        Boolean esPerecedero,

        @Min(value = 0, message = "Los días de alerta preventiva no pueden ser negativos")
        Integer diasAlertaPreventiva,

        @Min(value = 0, message = "Los días de advertencia de urgencia no pueden ser negativos")
        Integer diasAdvertenciaUrgencia,

        @NotNull(message = "La categoría del producto es obligatoria")
        Integer idCategoria,

        @NotNull(message = "La marca del producto es obligatoria")
        Integer idMarca,

        @NotNull(message = "El identificador del usuario es obligatorio")
        Integer idUsuario
) {
}
