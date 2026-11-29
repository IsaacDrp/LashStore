package mx.unam.dgtic.lashstore.dto.ventas;

import java.math.BigDecimal;

/**
 * Detalle por lote asignado mediante Split-Batch FEFO/FIFO dentro de una venta (BR-08).
 */
public record DetalleVentaResponseDto(
        Integer idDetalleVenta,
        Integer idProducto,
        String nombreProducto,
        Integer idLoteProducto,
        String codigoLote,
        Integer cantidad,
        BigDecimal precioVentaUnitario,
        BigDecimal descuentoUnitario,
        BigDecimal costoCompraUnitario,
        BigDecimal subtotalLinea
) {
}
