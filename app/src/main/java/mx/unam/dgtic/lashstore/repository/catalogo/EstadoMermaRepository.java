package mx.unam.dgtic.lashstore.repository.catalogo;

import mx.unam.dgtic.lashstore.domain.catalogo.EstadoMerma;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Catálogo de estados de merma.
 */
public interface EstadoMermaRepository extends JpaRepository<EstadoMerma, Integer> {

    Optional<EstadoMerma> findByCodigo(String codigo);
}
