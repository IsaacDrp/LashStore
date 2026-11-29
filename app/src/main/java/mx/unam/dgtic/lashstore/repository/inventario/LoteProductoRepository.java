package mx.unam.dgtic.lashstore.repository.inventario;

import mx.unam.dgtic.lashstore.domain.inventario.LoteProducto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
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

    boolean existsByProductoId(Integer idProducto);

    @Query("""
            SELECT lp
            FROM LoteProducto lp
            JOIN FETCH lp.estadoAlerta ea
            JOIN FETCH lp.producto p
            WHERE p.id IN :idsProductos
              AND lp.activo = true
              AND lp.stockActual > 0
              AND ea.id <> 4
              AND (p.esPerecedero = false OR lp.fechaVencimiento > :hoy)
            ORDER BY lp.id ASC
            """)
    List<LoteProducto> buscarLotesVendiblesPorProductos(
            @Param("idsProductos") Collection<Integer> idsProductos,
            @Param("hoy") LocalDate hoy);
}
