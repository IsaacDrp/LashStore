package mx.unam.dgtic.lashstore.repository.catalogo;

import mx.unam.dgtic.lashstore.domain.catalogo.Marca;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Marcas / fabricantes.
 */
public interface MarcaRepository extends JpaRepository<Marca, Integer> {

    Optional<Marca> findByNombre(String nombre);

    Optional<Marca> findByNombreIgnoreCase(String nombre);

    List<Marca> findByActivoTrueOrderByIdAsc();

    List<Marca> findAllByOrderByIdAsc();
}
