package mx.unam.dgtic.lashstore.dto.inventario;

import java.math.BigDecimal;
import java.util.List;

/**
 * Proyección de catálogo de producto con separación entre stock físico y stock vendible (BR-05),
 * junto con sus lotes vendibles ordenados según el criterio FEFO o FIFO (ADR-007).
 */
public record ProductoCatalogoDto(
        Integer idProducto,
        String codigoBarras,
        String nombre,
        String imagenUrl,
        Boolean esPerecedero,
        BigDecimal precioVentaSugerido,
        Integer stockMinimo,
        Integer stockFisicoTotal,
        Integer stockVendible,
        Integer stockBloqueadoRetiro,
        Boolean alertaStockVendibleBajo,
        LoteVendibleDto loteSugerido,
        List<LoteVendibleDto> lotesVendibles
) {
    public ProductoCatalogoDto {
        lotesVendibles = lotesVendibles == null ? List.of() : List.copyOf(lotesVendibles);
    }
}
