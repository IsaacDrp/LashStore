package mx.unam.dgtic.lashstore.repository.seguridad;

import mx.unam.dgtic.lashstore.domain.seguridad.Rol;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Roles operativos.
 */
public interface RolRepository extends JpaRepository<Rol, Integer> {

    Optional<Rol> findByCodigo(String codigo);
}
