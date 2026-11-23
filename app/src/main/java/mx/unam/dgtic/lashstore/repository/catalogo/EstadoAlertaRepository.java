package mx.unam.dgtic.lashstore.repository.catalogo;

import mx.unam.dgtic.lashstore.domain.catalogo.EstadoAlerta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Catálogo del semáforo de caducidad.
 */
public interface EstadoAlertaRepository extends JpaRepository<EstadoAlerta, Integer> {

    Optional<EstadoAlerta> findByCodigo(String codigo);
}
