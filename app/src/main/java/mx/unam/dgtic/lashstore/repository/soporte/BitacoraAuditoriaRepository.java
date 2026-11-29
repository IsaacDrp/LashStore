package mx.unam.dgtic.lashstore.repository.soporte;

import mx.unam.dgtic.lashstore.domain.soporte.BitacoraAuditoria;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Bitácora Append-Only (BR-15, RNF-07): el repositorio solo expone inserción y lectura; no hay métodos de
 * borrado y la entidad es {@code @Immutable}. Los triggers de BD rechazan además cualquier UPDATE o DELETE.
 */
public interface BitacoraAuditoriaRepository extends Repository<BitacoraAuditoria, Long> {

    BitacoraAuditoria save(BitacoraAuditoria evento);

    Optional<BitacoraAuditoria> findById(Long id);

    Page<BitacoraAuditoria> findAll(Pageable pageable);

    @Query(
            value = """
                    SELECT b
                    FROM BitacoraAuditoria b
                    JOIN FETCH b.moduloSistema m
                    JOIN FETCH b.usuario u
                    LEFT JOIN FETCH b.usuarioAutorizador ua
                    WHERE (:codigoModulo IS NULL OR m.codigo = :codigoModulo)
                      AND (:idUsuario IS NULL OR u.id = :idUsuario)
                      AND (:accion IS NULL OR b.accion = :accion)
                      AND (:entidadAfectada IS NULL OR b.entidadAfectada = :entidadAfectada)
                      AND (:fechaDesde IS NULL OR b.fechaEvento >= :fechaDesde)
                      AND (:fechaHasta IS NULL OR b.fechaEvento <= :fechaHasta)
                    """,
            countQuery = """
                    SELECT COUNT(b)
                    FROM BitacoraAuditoria b
                    JOIN b.moduloSistema m
                    JOIN b.usuario u
                    WHERE (:codigoModulo IS NULL OR m.codigo = :codigoModulo)
                      AND (:idUsuario IS NULL OR u.id = :idUsuario)
                      AND (:accion IS NULL OR b.accion = :accion)
                      AND (:entidadAfectada IS NULL OR b.entidadAfectada = :entidadAfectada)
                      AND (:fechaDesde IS NULL OR b.fechaEvento >= :fechaDesde)
                      AND (:fechaHasta IS NULL OR b.fechaEvento <= :fechaHasta)
                    """
    )
    Page<BitacoraAuditoria> buscarConFiltros(
            @Param("codigoModulo") String codigoModulo,
            @Param("idUsuario") Integer idUsuario,
            @Param("accion") String accion,
            @Param("entidadAfectada") String entidadAfectada,
            @Param("fechaDesde") LocalDateTime fechaDesde,
            @Param("fechaHasta") LocalDateTime fechaHasta,
            Pageable pageable);

    long count();
}
