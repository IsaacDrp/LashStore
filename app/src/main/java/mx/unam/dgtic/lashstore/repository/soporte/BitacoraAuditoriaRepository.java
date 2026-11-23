package mx.unam.dgtic.lashstore.repository.soporte;

import mx.unam.dgtic.lashstore.domain.soporte.BitacoraAuditoria;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.Optional;

/**
 * Bitácora Append-Only (BR-15, RNF-07): el repositorio solo expone inserción y lectura; no hay métodos de
 * borrado y la entidad es {@code @Immutable}. Los triggers de BD rechazan además cualquier UPDATE o DELETE.
 */
public interface BitacoraAuditoriaRepository extends Repository<BitacoraAuditoria, Long> {

    BitacoraAuditoria save(BitacoraAuditoria evento);

    Optional<BitacoraAuditoria> findById(Long id);

    Page<BitacoraAuditoria> findAll(Pageable pageable);

    long count();
}
