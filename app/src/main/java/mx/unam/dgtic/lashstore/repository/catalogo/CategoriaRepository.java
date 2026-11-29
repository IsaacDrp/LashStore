package mx.unam.dgtic.lashstore.repository.catalogo;

import mx.unam.dgtic.lashstore.domain.catalogo.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Categorías de producto.
 */
public interface CategoriaRepository extends JpaRepository<Categoria, Integer> {

    Optional<Categoria> findByNombre(String nombre);

    Optional<Categoria> findByNombreIgnoreCase(String nombre);

    List<Categoria> findByActivoTrueOrderByIdAsc();

    List<Categoria> findAllByOrderByIdAsc();
}
