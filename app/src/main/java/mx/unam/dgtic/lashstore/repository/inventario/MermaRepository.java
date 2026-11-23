package mx.unam.dgtic.lashstore.repository.inventario;

import mx.unam.dgtic.lashstore.domain.inventario.Merma;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Mermas.
 */
public interface MermaRepository extends JpaRepository<Merma, Integer> {

    List<Merma> findByLoteProductoId(Integer idLoteProducto);
}
