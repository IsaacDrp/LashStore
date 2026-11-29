package mx.unam.dgtic.lashstore.dto.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Representación administrativa completa de un lote (incluyendo agotados y en estado {@code RETIRO})
 * para recepción, seguimiento de caducidad y configuración de descuentos (RF-06, RF-07, RF-08).
 */
public record LoteAdministracionResponseDto(
        Integer idLoteProducto,
        Integer idProducto,
        String nombreProducto,
        Boolean esPerecedero,
        String codigoLote,
        LocalDateTime fechaIngreso,
        LocalDate fechaVencimiento,
        Long diasRestantes,
        Integer stockInicial,
        Integer stockActual,
        BigDecimal costoCompraUnitario,
        String codigoEstadoAlerta,
        BigDecimal porcentajeDescuentoUrgencia,
        Integer idUsuarioAutorizaDescuento,
        Boolean activo
) {
}
