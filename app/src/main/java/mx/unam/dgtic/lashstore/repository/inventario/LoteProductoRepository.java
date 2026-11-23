package mx.unam.dgtic.lashstore.repository.inventario;

import mx.unam.dgtic.lashstore.domain.inventario.LoteProducto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Lotes de producto.
 * <p>Las consultas con bloqueo pesimista {@code SELECT ... FOR UPDATE} por PK (ADR-007) se
 * agregarán con los servicios transaccionales; aquí solo hay lecturas sin bloqueo.
 */
public interface LoteProductoRepository extends JpaRepository<LoteProducto, Integer> {

    Optional<LoteProducto> findByProductoIdAndCodigoLote(Integer idProducto, String codigoLote);

    List<LoteProducto> findByProductoIdOrderByIdAsc(Integer idProducto);
}
