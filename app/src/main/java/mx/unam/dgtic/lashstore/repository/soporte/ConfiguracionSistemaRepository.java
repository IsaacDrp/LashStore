package mx.unam.dgtic.lashstore.repository.soporte;

import mx.unam.dgtic.lashstore.domain.soporte.ConfiguracionSistema;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Parámetros configurables.
 */
public interface ConfiguracionSistemaRepository extends JpaRepository<ConfiguracionSistema, Integer> {

    Optional<ConfiguracionSistema> findByClave(String clave);

    List<ConfiguracionSistema> findByModuloSistemaCodigo(String codigoModulo);

    List<ConfiguracionSistema> findByModuloSistemaCodigoOrderByIdAsc(String codigoModulo);
}
