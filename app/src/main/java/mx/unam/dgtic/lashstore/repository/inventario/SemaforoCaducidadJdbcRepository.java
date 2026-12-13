package mx.unam.dgtic.lashstore.repository.inventario;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Repositorio JDBC dedicado para consultas, bloqueos pesimistas ({@code ADR-007}) y
 * actualizaciones del motor híbrido del semáforo de caducidad.
 */
@Repository
@RequiredArgsConstructor
public class SemaforoCaducidadJdbcRepository {

    private final JdbcClient jdbcClient;
    private final EntityManager entityManager;

    public List<LoteEvaluacionRow> listarCandidatosActivos() {
        return jdbcClient.sql("""
                SELECT lp.id_lote_producto,
                       lp.id_producto,
                       lp.fecha_vencimiento,
                       lp.id_estado_alerta,
                       p.es_perecedero,
                       p.dias_alerta_preventiva,
                       p.dias_advertencia_urgencia
                FROM lote_producto lp
                JOIN producto p ON p.id_producto = lp.id_producto
                WHERE lp.activo = TRUE
                  AND p.es_perecedero = TRUE
                  AND lp.id_estado_alerta <> 4
                ORDER BY lp.id_producto ASC, lp.id_lote_producto ASC
                """)
                .query(SemaforoCaducidadJdbcRepository::mapearEvaluacion)
                .list();
    }

    public List<LoteEvaluacionRow> listarCandidatosPorProductos(List<Integer> idsProductosOrdenados) {
        return jdbcClient.sql("""
                SELECT lp.id_lote_producto,
                       lp.id_producto,
                       lp.fecha_vencimiento,
                       lp.id_estado_alerta,
                       p.es_perecedero,
                       p.dias_alerta_preventiva,
                       p.dias_advertencia_urgencia
                FROM lote_producto lp
                JOIN producto p ON p.id_producto = lp.id_producto
                WHERE lp.id_producto IN (:idsProductos)
                  AND lp.activo = TRUE
                  AND p.es_perecedero = TRUE
                  AND lp.id_estado_alerta <> 4
                ORDER BY lp.id_producto ASC, lp.id_lote_producto ASC
                """)
                .param("idsProductos", idsProductosOrdenados)
                .query(SemaforoCaducidadJdbcRepository::mapearEvaluacion)
                .list();
    }

    public List<ProductoUmbralBloqueado> bloquearProductosPorIds(List<Integer> idsProductosOrdenados) {
        return jdbcClient.sql("""
                SELECT id_producto, es_perecedero, dias_alerta_preventiva, dias_advertencia_urgencia
                FROM producto
                WHERE id_producto IN (:idsProductos)
                ORDER BY id_producto ASC
                FOR UPDATE
                """)
                .param("idsProductos", idsProductosOrdenados)
                .query((rs, rowNum) -> new ProductoUmbralBloqueado(
                        rs.getInt("id_producto"),
                        rs.getBoolean("es_perecedero"),
                        rs.getObject("dias_alerta_preventiva", Integer.class),
                        rs.getObject("dias_advertencia_urgencia", Integer.class)
                ))
                .list();
    }

    public List<LoteBloqueadoRow> bloquearLotesPorIds(List<Integer> idsLotesOrdenados) {
        return jdbcClient.sql("""
                SELECT id_lote_producto, id_producto, codigo_lote, fecha_vencimiento, id_estado_alerta
                FROM lote_producto
                WHERE id_lote_producto IN (:idsLotes)
                  AND activo = TRUE
                  AND id_estado_alerta <> 4
                ORDER BY id_lote_producto ASC
                FOR UPDATE
                """)
                .param("idsLotes", idsLotesOrdenados)
                .query((rs, rowNum) -> {
                    Date fechaSql = rs.getDate("fecha_vencimiento");
                    return new LoteBloqueadoRow(
                            rs.getInt("id_lote_producto"),
                            rs.getInt("id_producto"),
                            rs.getString("codigo_lote"),
                            fechaSql != null ? fechaSql.toLocalDate() : null,
                            rs.getInt("id_estado_alerta")
                    );
                })
                .list();
    }

    public void actualizarEstadoAlerta(int idLoteProducto, int nuevoEstado) {
        jdbcClient.sql("""
                UPDATE lote_producto
                SET id_estado_alerta = :nuevoEstado
                WHERE id_lote_producto = :idLote
                """)
                .param("nuevoEstado", nuevoEstado)
                .param("idLote", idLoteProducto)
                .update();
    }

    public void limpiarContextoPersistencia() {
        entityManager.clear();
    }

    private static LoteEvaluacionRow mapearEvaluacion(ResultSet rs, int rowNum) throws SQLException {
        Date fechaSql = rs.getDate("fecha_vencimiento");
        return new LoteEvaluacionRow(
                rs.getInt("id_lote_producto"),
                rs.getInt("id_producto"),
                fechaSql != null ? fechaSql.toLocalDate() : null,
                rs.getInt("id_estado_alerta"),
                rs.getBoolean("es_perecedero"),
                rs.getObject("dias_alerta_preventiva", Integer.class),
                rs.getObject("dias_advertencia_urgencia", Integer.class)
        );
    }

    public record LoteEvaluacionRow(
            int idLoteProducto,
            int idProducto,
            LocalDate fechaVencimiento,
            int idEstadoAlertaActual,
            boolean esPerecedero,
            Integer diasAlertaPreventivaProducto,
            Integer diasAdvertenciaUrgenciaProducto) {
    }

    public record ProductoUmbralBloqueado(
            int idProducto,
            boolean esPerecedero,
            Integer diasAlertaPreventiva,
            Integer diasAdvertenciaUrgencia) {
    }

    public record LoteBloqueadoRow(
            int idLoteProducto,
            int idProducto,
            String codigoLote,
            LocalDate fechaVencimiento,
            int idEstadoAlertaActual) {
    }
}
