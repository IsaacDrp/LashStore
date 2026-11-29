package mx.unam.dgtic.lashstore.dto.ventas;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Representación de respuesta de una venta registrada y sus líneas de detalle por lote.
 */
public record VentaResponseDto(
        Integer idVenta,
        String folio,
        String codigoCanalVenta,
        String codigoEstadoVenta,
        String codigoMetodoPago,
        String clienteReferencia,
        String referenciaPago,
        BigDecimal subtotal,
        BigDecimal impuesto,
        BigDecimal descuento,
        BigDecimal total,
        BigDecimal montoRecibido,
        BigDecimal cambioDevuelto,
        LocalDateTime fechaPago,
        Integer idAsesor,
        Integer idCajero,
        Integer idCajaSesion,
        List<DetalleVentaResponseDto> detalles
) {
}
