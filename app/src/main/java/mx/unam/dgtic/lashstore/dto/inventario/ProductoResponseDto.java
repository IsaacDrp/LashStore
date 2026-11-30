package mx.unam.dgtic.lashstore.dto.inventario;

import java.math.BigDecimal;

/**
 * Detalle administrativo completo de un producto del catálogo (RF-05).
 */
public record ProductoResponseDto(
        Integer idProducto,
        String codigoBarras,
        String nombre,
        String descripcion,
        BigDecimal precioCompraUltimo,
        BigDecimal precioVentaSugerido,
        Integer stockTotal,
        Integer stockMinimo,
        Boolean esPerecedero,
        Integer diasAlertaPreventiva,
        Integer diasAdvertenciaUrgencia,
        Boolean activo,
        Integer idCategoria,
        String nombreCategoria,
        Integer idMarca,
        String nombreMarca,
        String imagenUrl
) {
}
