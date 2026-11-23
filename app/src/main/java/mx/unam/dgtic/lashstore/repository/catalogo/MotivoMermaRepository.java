package mx.unam.dgtic.lashstore.repository.catalogo;

import mx.unam.dgtic.lashstore.domain.catalogo.MotivoMerma;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Catálogo de motivos de merma.
 */
public interface MotivoMermaRepository extends JpaRepository<MotivoMerma, Integer> {

    Optional<MotivoMerma> findByCodigo(String codigo);
}
