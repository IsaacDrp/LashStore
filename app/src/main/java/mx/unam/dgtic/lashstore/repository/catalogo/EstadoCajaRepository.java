package mx.unam.dgtic.lashstore.repository.catalogo;

import mx.unam.dgtic.lashstore.domain.catalogo.EstadoCaja;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Catálogo de estados de caja.
 */
public interface EstadoCajaRepository extends JpaRepository<EstadoCaja, Integer> {

    Optional<EstadoCaja> findByCodigo(String codigo);
}
