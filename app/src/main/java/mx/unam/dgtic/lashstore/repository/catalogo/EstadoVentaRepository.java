package mx.unam.dgtic.lashstore.repository.catalogo;

import mx.unam.dgtic.lashstore.domain.catalogo.EstadoVenta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Catálogo de estados de venta.
 */
public interface EstadoVentaRepository extends JpaRepository<EstadoVenta, Integer> {

    Optional<EstadoVenta> findByCodigo(String codigo);
}
