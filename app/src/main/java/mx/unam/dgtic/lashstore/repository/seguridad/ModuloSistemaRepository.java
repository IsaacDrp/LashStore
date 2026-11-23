package mx.unam.dgtic.lashstore.repository.seguridad;

import mx.unam.dgtic.lashstore.domain.seguridad.ModuloSistema;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Módulos / vistas administrables.
 */
public interface ModuloSistemaRepository extends JpaRepository<ModuloSistema, Integer> {

    Optional<ModuloSistema> findByCodigo(String codigo);
}
