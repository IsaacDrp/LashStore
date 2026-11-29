package mx.unam.dgtic.lashstore.repository.soporte;

import mx.unam.dgtic.lashstore.domain.soporte.EvidenciaArchivo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Metadatos de evidencias en Garage.
 */
public interface EvidenciaArchivoRepository extends JpaRepository<EvidenciaArchivo, Integer> {

    Optional<EvidenciaArchivo> findByObjectKey(String objectKey);
}
