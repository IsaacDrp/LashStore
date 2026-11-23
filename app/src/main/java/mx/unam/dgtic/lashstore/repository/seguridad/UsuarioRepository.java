package mx.unam.dgtic.lashstore.repository.seguridad;

import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Usuarios del sistema.
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    /** Carga el usuario junto con sus roles (base para la autenticación de RF-01). */
    @EntityGraph(attributePaths = "roles")
    Optional<Usuario> findByUsername(String username);
}
