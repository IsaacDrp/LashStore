package mx.unam.dgtic.lashstore.repository.ventas;

import mx.unam.dgtic.lashstore.domain.ventas.DetalleVenta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Líneas de venta.
 */
public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Integer> {

    List<DetalleVenta> findByVentaId(Integer idVenta);
}
