package mx.unam.dgtic.lashstore.repository.ventas;

import mx.unam.dgtic.lashstore.domain.ventas.Venta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Ventas y carritos.
 */
public interface VentaRepository extends JpaRepository<Venta, Integer> {

    Optional<Venta> findByFolio(String folio);
}
