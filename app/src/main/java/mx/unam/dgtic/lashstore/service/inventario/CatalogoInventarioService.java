package mx.unam.dgtic.lashstore.service.inventario;

import mx.unam.dgtic.lashstore.dto.inventario.ProductoCatalogoDto;

import java.util.List;
import java.util.Optional;

/**
 * Servicio de solo lectura para consultar productos del catálogo con su disponibilidad vendible
 * y sus lotes ordenados por FEFO o FIFO.
 */
public interface CatalogoInventarioService {

    List<ProductoCatalogoDto> obtenerTodos();

    Optional<ProductoCatalogoDto> buscarPorId(Integer idProducto);

    Optional<ProductoCatalogoDto> buscarPorCodigoBarras(String codigoBarras);
}
