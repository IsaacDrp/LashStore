package mx.unam.dgtic.lashstore.repository.ventas;

import mx.unam.dgtic.lashstore.domain.ventas.DetalleDevolucion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Líneas de devolución.
 */
public interface DetalleDevolucionRepository extends JpaRepository<DetalleDevolucion, Integer> {

    List<DetalleDevolucion> findByDevolucionVentaId(Integer idDevolucionVenta);
}
