package mx.unam.dgtic.lashstore.dto.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Lote de inventario vendible expuesto para consulta de catálogo y selección sugerida en POS,
 * incluyendo el cálculo del descuento unitario por urgencia cuando corresponde (BR-04, BR-06).
 */
public record LoteVendibleDto(
        Integer idLoteProducto,
        String codigoLote,
        LocalDateTime fechaIngreso,
        LocalDate fechaVencimiento,
        Integer stockActual,
        String codigoEstadoAlerta,
        BigDecimal porcentajeDescuentoUrgencia,
        BigDecimal precioBrutoUnitario,
        BigDecimal descuentoUnitario,
        BigDecimal precioNetoUnitario
) {
}
