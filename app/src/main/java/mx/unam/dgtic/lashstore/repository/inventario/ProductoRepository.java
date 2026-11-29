package mx.unam.dgtic.lashstore.repository.inventario;

import mx.unam.dgtic.lashstore.domain.inventario.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Productos.
 */
public interface ProductoRepository extends JpaRepository<Producto, Integer> {

    Optional<Producto> findByCodigoBarras(String codigoBarras);

    Optional<Producto> findByCodigoBarrasIgnoreCase(String codigoBarras);

    List<Producto> findByActivoTrueOrderByIdAsc();

    List<Producto> findAllByOrderByIdAsc();

    boolean existsByIdAndActivoTrue(Integer id);
}
