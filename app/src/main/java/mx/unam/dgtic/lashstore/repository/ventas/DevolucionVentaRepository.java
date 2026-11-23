package mx.unam.dgtic.lashstore.repository.ventas;

import mx.unam.dgtic.lashstore.domain.ventas.DevolucionVenta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Devoluciones.
 */
public interface DevolucionVentaRepository extends JpaRepository<DevolucionVenta, Integer> {

    Optional<DevolucionVenta> findByFolioDevolucion(String folioDevolucion);
}
