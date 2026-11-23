package mx.unam.dgtic.lashstore.repository.catalogo;

import mx.unam.dgtic.lashstore.domain.catalogo.CanalVenta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Catálogo de canales de venta.
 */
public interface CanalVentaRepository extends JpaRepository<CanalVenta, Integer> {

    Optional<CanalVenta> findByCodigo(String codigo);
}
