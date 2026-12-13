package mx.unam.dgtic.lashstore.repository.inventario;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.inventario.LoteAdministracionResponseDto;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio JDBC dedicado para recepción directa de lotes, consultas administrativas,
 * descuentos de urgencia y baja lógica bajo bloqueo pesimista {@code ADR-007}.
 */
@Repository
@RequiredArgsConstructor
public class LoteProductoJdbcRepository {

    private final JdbcClient jdbcClient;
    private final EntityManager entityManager;

    public Optional<ProductoBloqueado> bloquearProductoPorId(Integer idProducto) {
        return jdbcClient.sql("""
                SELECT id_producto,
                       nombre,
                       es_perecedero,
                       dias_alerta_preventiva,
                       dias_advertencia_urgencia,
                       stock_total,
                       precio_compra_ultimo,
                       activo
                FROM producto
                WHERE id_producto = :idProducto
                FOR UPDATE
                """)
                .param("idProducto", idProducto)
                .query((rs, rowNum) -> new ProductoBloqueado(
                        rs.getInt("id_producto"),
                        rs.getString("nombre"),
                        rs.getBoolean("es_perecedero"),
                        rs.getObject("dias_alerta_preventiva", Integer.class),
                        rs.getObject("dias_advertencia_urgencia", Integer.class),
                        rs.getInt("stock_total"),
                        rs.getBigDecimal("precio_compra_ultimo"),
                        rs.getBoolean("activo")
                ))
                .optional();
    }

    public boolean existeCodigoLoteDuplicado(Integer idProducto, String codigoLote) {
        Integer duplicados = jdbcClient.sql("""
                SELECT COUNT(*)
                FROM lote_producto
                WHERE id_producto = :idProducto
                  AND LOWER(codigo_lote) = LOWER(:codigoLote)
                """)
                .param("idProducto", idProducto)
                .param("codigoLote", codigoLote)
                .query(Integer.class)
                .single();
        return duplicados != null && duplicados > 0;
    }

    public int insertarLote(
            Integer idProducto,
            String codigoLote,
            LocalDateTime fechaIngreso,
            LocalDate fechaVencimiento,
            int stockInicial,
            BigDecimal costoUnitario,
            BigDecimal descuento,
            int idEstadoAlerta) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcClient.sql("""
                INSERT INTO lote_producto (
                    codigo_lote, fecha_ingreso, fecha_vencimiento,
                    stock_inicial, stock_actual, costo_compra_unitario,
                    porcentaje_descuento_urgencia, id_usuario_autoriza_descuento,
                    id_estado_alerta, activo, id_producto
                ) VALUES (
                    :codigoLote, :fechaIngreso, :fechaVencimiento,
                    :stockInicial, :stockActual, :costoUnitario,
                    :descuento, NULL,
                    :idEstadoAlerta, TRUE, :idProducto
                )
                """)
                .param("codigoLote", codigoLote)
                .param("fechaIngreso", Timestamp.valueOf(fechaIngreso))
                .param("fechaVencimiento", fechaVencimiento != null ? Date.valueOf(fechaVencimiento) : null, Types.DATE)
                .param("stockInicial", stockInicial)
                .param("stockActual", stockInicial)
                .param("costoUnitario", costoUnitario)
                .param("descuento", descuento)
                .param("idEstadoAlerta", idEstadoAlerta)
                .param("idProducto", idProducto)
                .update(keyHolder, "id_lote_producto");

        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("No se pudo obtener la clave generada para lote_producto");
        }
        return key.intValue();
    }

    public void actualizarStockYCostoProducto(Integer idProducto, int nuevoStockTotal, BigDecimal costoUnitario) {
        jdbcClient.sql("""
                UPDATE producto
                SET stock_total = :nuevoStockTotal,
                    precio_compra_ultimo = :costoUnitario
                WHERE id_producto = :idProducto
                """)
                .param("nuevoStockTotal", nuevoStockTotal)
                .param("costoUnitario", costoUnitario)
                .param("idProducto", idProducto)
                .update();
    }

    public Optional<Boolean> buscarEsPerecederoProducto(Integer idProducto) {
        return jdbcClient.sql("SELECT es_perecedero FROM producto WHERE id_producto = :idProducto")
                .param("idProducto", idProducto)
                .query(Boolean.class)
                .optional();
    }

    public List<LoteAdministracionResponseDto> listarLotesPorProducto(
            Integer idProducto,
            String estadoFiltro,
            boolean incluirAgotados,
            boolean soloActivos,
            LocalDate hoy) {
        return jdbcClient.sql("""
                SELECT lp.id_lote_producto,
                       lp.id_producto,
                       p.nombre AS nombre_producto,
                       p.es_perecedero,
                       lp.codigo_lote,
                       lp.fecha_ingreso,
                       lp.fecha_vencimiento,
                       lp.stock_inicial,
                       lp.stock_actual,
                       lp.costo_compra_unitario,
                       ea.codigo AS codigo_estado_alerta,
                       lp.porcentaje_descuento_urgencia,
                       lp.id_usuario_autoriza_descuento,
                       lp.activo
                FROM lote_producto lp
                JOIN producto p ON p.id_producto = lp.id_producto
                JOIN estado_alerta ea ON ea.id_estado_alerta = lp.id_estado_alerta
                WHERE lp.id_producto = :idProducto
                  AND (:estadoFiltro IS NULL OR ea.codigo = :estadoFiltro)
                  AND (:incluirAgotados = TRUE OR lp.stock_actual > 0)
                  AND (:soloActivos = FALSE OR lp.activo = TRUE)
                """)
                .param("idProducto", idProducto)
                .param("estadoFiltro", estadoFiltro, Types.VARCHAR)
                .param("incluirAgotados", incluirAgotados)
                .param("soloActivos", soloActivos)
                .query((rs, rowNum) -> mapearLoteDto(rs, hoy))
                .list();
    }

    public Optional<Integer> buscarIdProductoPorLote(Integer idLoteProducto) {
        return jdbcClient.sql("SELECT id_producto FROM lote_producto WHERE id_lote_producto = :idLote")
                .param("idLote", idLoteProducto)
                .query(Integer.class)
                .optional();
    }

    public Optional<LoteAdministracionResponseDto> buscarLoteAdministracionPorId(
            Integer idLoteProducto,
            LocalDate hoy) {
        return jdbcClient.sql("""
                SELECT lp.id_lote_producto,
                       lp.id_producto,
                       p.nombre AS nombre_producto,
                       p.es_perecedero,
                       lp.codigo_lote,
                       lp.fecha_ingreso,
                       lp.fecha_vencimiento,
                       lp.stock_inicial,
                       lp.stock_actual,
                       lp.costo_compra_unitario,
                       ea.codigo AS codigo_estado_alerta,
                       lp.porcentaje_descuento_urgencia,
                       lp.id_usuario_autoriza_descuento,
                       lp.activo
                FROM lote_producto lp
                JOIN producto p ON p.id_producto = lp.id_producto
                JOIN estado_alerta ea ON ea.id_estado_alerta = lp.id_estado_alerta
                WHERE lp.id_lote_producto = :idLote
                """)
                .param("idLote", idLoteProducto)
                .query((rs, rowNum) -> mapearLoteDto(rs, hoy))
                .optional();
    }

    public LoteBloqueado bloquearLoteParaDescuento(Integer idLoteProducto) {
        return jdbcClient.sql("""
                SELECT id_lote_producto,
                       codigo_lote,
                       fecha_vencimiento,
                       porcentaje_descuento_urgencia,
                       id_usuario_autoriza_descuento,
                       id_estado_alerta,
                       activo
                FROM lote_producto
                WHERE id_lote_producto = :idLote
                FOR UPDATE
                """)
                .param("idLote", idLoteProducto)
                .query((rs, rowNum) -> {
                    Date fechaSql = rs.getDate("fecha_vencimiento");
                    return new LoteBloqueado(
                            rs.getInt("id_lote_producto"),
                            rs.getString("codigo_lote"),
                            fechaSql != null ? fechaSql.toLocalDate() : null,
                            rs.getBigDecimal("porcentaje_descuento_urgencia"),
                            rs.getObject("id_usuario_autoriza_descuento", Integer.class),
                            rs.getInt("id_estado_alerta"),
                            rs.getBoolean("activo")
                    );
                })
                .single();
    }

    public void actualizarEstadoAlertaLote(Integer idLoteProducto, int estadoAlerta) {
        jdbcClient.sql("UPDATE lote_producto SET id_estado_alerta = :estado WHERE id_lote_producto = :idLote")
                .param("estado", estadoAlerta)
                .param("idLote", idLoteProducto)
                .update();
    }

    public void actualizarDescuentoUrgencia(
            Integer idLoteProducto,
            BigDecimal porcentaje,
            Integer idAutorizador) {
        jdbcClient.sql("""
                UPDATE lote_producto
                SET porcentaje_descuento_urgencia = :porcentaje,
                    id_usuario_autoriza_descuento = :idAutorizador
                WHERE id_lote_producto = :idLote
                """)
                .param("porcentaje", porcentaje)
                .param("idAutorizador", idAutorizador, Types.INTEGER)
                .param("idLote", idLoteProducto)
                .update();
    }

    public LoteBajaBloqueado bloquearLoteParaBaja(Integer idLoteProducto) {
        return jdbcClient.sql("""
                SELECT id_lote_producto,
                       codigo_lote,
                       stock_actual,
                       activo
                FROM lote_producto
                WHERE id_lote_producto = :idLote
                FOR UPDATE
                """)
                .param("idLote", idLoteProducto)
                .query((rs, rowNum) -> new LoteBajaBloqueado(
                        rs.getInt("id_lote_producto"),
                        rs.getString("codigo_lote"),
                        rs.getInt("stock_actual"),
                        rs.getBoolean("activo")
                ))
                .single();
    }

    public void marcarLoteInactivoSinStock(Integer idLoteProducto) {
        jdbcClient.sql("""
                UPDATE lote_producto
                SET activo = FALSE,
                    stock_actual = 0
                WHERE id_lote_producto = :idLote
                """)
                .param("idLote", idLoteProducto)
                .update();
    }

    public void actualizarStockTotalProducto(Integer idProducto, int nuevoStockTotal) {
        jdbcClient.sql("""
                UPDATE producto
                SET stock_total = :nuevoStockTotal
                WHERE id_producto = :idProducto
                """)
                .param("nuevoStockTotal", nuevoStockTotal)
                .param("idProducto", idProducto)
                .update();
    }

    public void limpiarContextoPersistencia() {
        entityManager.clear();
    }

    private static LoteAdministracionResponseDto mapearLoteDto(ResultSet rs, LocalDate hoy)
            throws SQLException {
        Timestamp fechaIngresoTs = rs.getTimestamp("fecha_ingreso");
        Date fechaVencSql = rs.getDate("fecha_vencimiento");
        LocalDate fechaVencimiento = fechaVencSql != null ? fechaVencSql.toLocalDate() : null;
        Long diasRestantes = fechaVencimiento != null ? ChronoUnit.DAYS.between(hoy, fechaVencimiento) : null;

        return new LoteAdministracionResponseDto(
                rs.getInt("id_lote_producto"),
                rs.getInt("id_producto"),
                rs.getString("nombre_producto"),
                rs.getBoolean("es_perecedero"),
                rs.getString("codigo_lote"),
                fechaIngresoTs != null ? fechaIngresoTs.toLocalDateTime() : null,
                fechaVencimiento,
                diasRestantes,
                rs.getInt("stock_inicial"),
                rs.getInt("stock_actual"),
                rs.getBigDecimal("costo_compra_unitario"),
                rs.getString("codigo_estado_alerta"),
                rs.getBigDecimal("porcentaje_descuento_urgencia"),
                rs.getObject("id_usuario_autoriza_descuento", Integer.class),
                rs.getBoolean("activo")
        );
    }

    public record ProductoBloqueado(
            int idProducto,
            String nombre,
            boolean esPerecedero,
            Integer diasAlertaPreventiva,
            Integer diasAdvertenciaUrgencia,
            int stockTotal,
            BigDecimal precioCompraUltimo,
            boolean activo) {
    }

    public record LoteBloqueado(
            int idLoteProducto,
            String codigoLote,
            LocalDate fechaVencimiento,
            BigDecimal porcentajeDescuentoUrgencia,
            Integer idUsuarioAutorizaDescuento,
            int idEstadoAlerta,
            boolean activo) {
    }

    public record LoteBajaBloqueado(
            int idLoteProducto,
            String codigoLote,
            int stockActual,
            boolean activo) {
    }
}
