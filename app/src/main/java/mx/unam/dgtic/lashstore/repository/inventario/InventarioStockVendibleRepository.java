package mx.unam.dgtic.lashstore.repository.inventario;

import mx.unam.dgtic.lashstore.domain.inventario.InventarioStockVendible;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Lecturas de la vista {@code v_inventario_stock_vendible} (solo lectura).
 */
public interface InventarioStockVendibleRepository extends Repository<InventarioStockVendible, Integer> {

    Optional<InventarioStockVendible> findById(Integer idProducto);

    Optional<InventarioStockVendible> findByCodigoBarras(String codigoBarras);

    List<InventarioStockVendible> findAll();

    List<InventarioStockVendible> findByAlertaStockVendibleBajoTrue();
}
