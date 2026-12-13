package mx.unam.dgtic.lashstore.repository.ventas;

import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.ventas.DetalleVentaResponseDto;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio JDBC dedicado para el flujo transaccional de venta directa en mostrador
 * (bloqueos {@code ADR-007}, descuento atómico de existencias, registro de venta y caja).
 */
@Repository
@RequiredArgsConstructor
public class VentaDirectaJdbcRepository {

    private final JdbcClient jdbcClient;

    public Optional<UsuarioEstado> buscarEstadoUsuario(Integer idCajero) {
        return jdbcClient.sql("""
                SELECT id_usuario, activo
                FROM usuario
                WHERE id_usuario = :idCajero
                """)
                .param("idCajero", idCajero)
                .query((rs, rowNum) -> new UsuarioEstado(
                        rs.getObject("id_usuario", Integer.class),
                        rs.getBoolean("activo")
                ))
                .optional();
    }

    public Optional<MetodoPagoInfo> buscarMetodoPagoPorCodigo(String codigoNormalizado) {
        return jdbcClient.sql("""
                SELECT id_metodo_pago, codigo, requiere_referencia_bancaria, activo
                FROM metodo_pago
                WHERE codigo = :codigo
                """)
                .param("codigo", codigoNormalizado)
                .query((rs, rowNum) -> new MetodoPagoInfo(
                        rs.getObject("id_metodo_pago", Integer.class),
                        rs.getString("codigo"),
                        rs.getBoolean("requiere_referencia_bancaria"),
                        rs.getBoolean("activo")
                ))
                .optional();
    }

    public Optional<CajaSesionBloqueada> bloquearSesionCajaAbierta(Integer idCajero) {
        return jdbcClient.sql("""
                SELECT id_caja_sesion, id_estado_caja
                FROM caja_sesion
                WHERE cajero_abierto_uq = :idCajero
                FOR UPDATE
                """)
                .param("idCajero", idCajero)
                .query((rs, rowNum) -> new CajaSesionBloqueada(
                        rs.getObject("id_caja_sesion", Integer.class),
                        rs.getObject("id_estado_caja", Integer.class)
                ))
                .optional();
    }

    public List<ProductoBloqueado> bloquearProductosPorIds(List<Integer> idsProductosOrdenados) {
        return jdbcClient.sql("""
                SELECT id_producto, nombre, precio_venta_sugerido, es_perecedero, stock_total, activo
                FROM producto
                WHERE id_producto IN (:idsProductos)
                ORDER BY id_producto ASC
                FOR UPDATE
                """)
                .param("idsProductos", idsProductosOrdenados)
                .query((rs, rowNum) -> new ProductoBloqueado(
                        rs.getObject("id_producto", Integer.class),
                        rs.getString("nombre"),
                        rs.getBigDecimal("precio_venta_sugerido"),
                        rs.getBoolean("es_perecedero"),
                        rs.getInt("stock_total"),
                        rs.getBoolean("activo")
                ))
                .list();
    }

    public List<LoteBloqueado> bloquearLotesCandidatosVendibles(List<Integer> idsProductos, LocalDate hoy) {
        return jdbcClient.sql("""
                SELECT id_lote_producto, id_producto, codigo_lote, fecha_vencimiento,
                       fecha_ingreso, stock_actual, costo_compra_unitario,
                       porcentaje_descuento_urgencia, id_estado_alerta
                FROM lote_producto
                WHERE id_producto IN (:idsProductos)
                  AND activo = TRUE
                  AND stock_actual > 0
                  AND id_estado_alerta <> 4
                  AND (fecha_vencimiento IS NULL OR fecha_vencimiento > :hoy)
                ORDER BY id_lote_producto ASC
                FOR UPDATE
                """)
                .param("idsProductos", idsProductos)
                .param("hoy", Date.valueOf(hoy))
                .query((rs, rowNum) -> {
                    Date fechaVencSql = rs.getDate("fecha_vencimiento");
                    Timestamp fechaIngTs = rs.getTimestamp("fecha_ingreso");
                    return new LoteBloqueado(
                            rs.getObject("id_lote_producto", Integer.class),
                            rs.getObject("id_producto", Integer.class),
                            rs.getString("codigo_lote"),
                            fechaVencSql != null ? fechaVencSql.toLocalDate() : null,
                            fechaIngTs != null ? fechaIngTs.toLocalDateTime() : null,
                            rs.getInt("stock_actual"),
                            rs.getBigDecimal("costo_compra_unitario"),
                            rs.getBigDecimal("porcentaje_descuento_urgencia"),
                            rs.getInt("id_estado_alerta")
                    );
                })
                .list();
    }

    public void descontarStockLote(Integer idLoteProducto, int cantidad) {
        jdbcClient.sql("""
                UPDATE lote_producto
                SET stock_actual = stock_actual - :cantidad
                WHERE id_lote_producto = :idLote
                """)
                .param("cantidad", cantidad)
                .param("idLote", idLoteProducto)
                .update();
    }

    public void descontarStockTotalProducto(Integer idProducto, int cantidadTotal) {
        jdbcClient.sql("""
                UPDATE producto
                SET stock_total = stock_total - :cantidadTotal
                WHERE id_producto = :idProducto
                """)
                .param("cantidadTotal", cantidadTotal)
                .param("idProducto", idProducto)
                .update();
    }

    public Integer insertarVenta(NuevaVentaCommand cmd) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcClient.sql("""
                INSERT INTO venta (
                    folio, id_canal_venta, id_estado_venta, id_metodo_pago,
                    cliente_referencia, referencia_pago,
                    subtotal, impuesto, descuento, total, monto_recibido, cambio_devuelto,
                    fecha_creacion, fecha_pago, id_asesor, id_cajero, id_caja_sesion
                ) VALUES (
                    :folio, :idCanalVenta, :idEstadoVenta, :idMetodoPago,
                    :clienteReferencia, :referenciaPago,
                    :subtotal, :impuesto, :descuento, :total, :montoRecibido, :cambioDevuelto,
                    :fechaCreacion, :fechaPago, :idAsesor, :idCajero, :idCajaSesion
                )
                """)
                .param("folio", cmd.folio())
                .param("idCanalVenta", cmd.idCanalVenta())
                .param("idEstadoVenta", cmd.idEstadoVenta())
                .param("idMetodoPago", cmd.idMetodoPago())
                .param("clienteReferencia", cmd.clienteReferencia())
                .param("referenciaPago", cmd.referenciaPago(), Types.VARCHAR)
                .param("subtotal", cmd.subtotal())
                .param("impuesto", cmd.impuesto())
                .param("descuento", cmd.descuento())
                .param("total", cmd.total())
                .param("montoRecibido", cmd.montoRecibido())
                .param("cambioDevuelto", cmd.cambioDevuelto())
                .param("fechaCreacion", Timestamp.valueOf(cmd.fechaOperacion()))
                .param("fechaPago", Timestamp.valueOf(cmd.fechaOperacion()))
                .param("idAsesor", cmd.idCajero())
                .param("idCajero", cmd.idCajero())
                .param("idCajaSesion", cmd.idCajaSesion())
                .update(keyHolder, "id_venta");

        return extraerClaveGenerada(keyHolder, "venta");
    }

    public Integer insertarDetalleVenta(NuevoDetalleVentaCommand cmd) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcClient.sql("""
                INSERT INTO detalle_venta (
                    cantidad, precio_venta_unitario, descuento_unitario, costo_compra_unitario,
                    subtotal_linea, id_venta, id_producto, id_lote_producto
                ) VALUES (
                    :cantidad, :precioVentaUnitario, :descuentoUnitario, :costoCompraUnitario,
                    :subtotalLinea, :idVenta, :idProducto, :idLoteProducto
                )
                """)
                .param("cantidad", cmd.cantidad())
                .param("precioVentaUnitario", cmd.precioVentaUnitario())
                .param("descuentoUnitario", cmd.descuentoUnitario())
                .param("costoCompraUnitario", cmd.costoCompraUnitario())
                .param("subtotalLinea", cmd.subtotalLinea())
                .param("idVenta", cmd.idVenta())
                .param("idProducto", cmd.idProducto())
                .param("idLoteProducto", cmd.idLoteProducto())
                .update(keyHolder, "id_detalle_venta");

        return extraerClaveGenerada(keyHolder, "detalle_venta");
    }

    public void actualizarAcumuladosCajaSesion(
            Integer idCajaSesion,
            BigDecimal incrementoEfectivo,
            BigDecimal incrementoTransferencia,
            BigDecimal incrementoTarjeta,
            BigDecimal incrementoIngresosBrutos,
            BigDecimal incrementoGananciaNeta) {
        jdbcClient.sql("""
                UPDATE caja_sesion
                SET total_ventas_efectivo = total_ventas_efectivo + :incrementoEfectivo,
                    total_ventas_transferencia = total_ventas_transferencia + :incrementoTransferencia,
                    total_ventas_tarjeta = total_ventas_tarjeta + :incrementoTarjeta,
                    total_ingresos_brutos = total_ingresos_brutos + :incrementoIngresosBrutos,
                    total_ganancia_neta = total_ganancia_neta + :incrementoGananciaNeta
                WHERE id_caja_sesion = :idCajaSesion
                """)
                .param("incrementoEfectivo", incrementoEfectivo)
                .param("incrementoTransferencia", incrementoTransferencia)
                .param("incrementoTarjeta", incrementoTarjeta)
                .param("incrementoIngresosBrutos", incrementoIngresosBrutos)
                .param("incrementoGananciaNeta", incrementoGananciaNeta)
                .param("idCajaSesion", idCajaSesion)
                .update();
    }

    public Optional<VentaCabeceraRow> buscarCabeceraPorFolio(String folioNormalizado) {
        return jdbcClient.sql("""
                SELECT
                    v.id_venta,
                    v.folio,
                    cv.codigo AS codigo_canal_venta,
                    ev.codigo AS codigo_estado_venta,
                    mp.codigo AS codigo_metodo_pago,
                    v.cliente_referencia,
                    v.referencia_pago,
                    v.subtotal,
                    v.impuesto,
                    v.descuento,
                    v.total,
                    v.monto_recibido,
                    v.cambio_devuelto,
                    v.fecha_pago,
                    v.id_asesor,
                    v.id_cajero,
                    v.id_caja_sesion
                FROM venta v
                JOIN canal_venta cv ON cv.id_canal_venta = v.id_canal_venta
                JOIN estado_venta ev ON ev.id_estado_venta = v.id_estado_venta
                LEFT JOIN metodo_pago mp ON mp.id_metodo_pago = v.id_metodo_pago
                WHERE v.folio = :folio
                """)
                .param("folio", folioNormalizado)
                .query((rs, rowNum) -> {
                    Timestamp fechaPagoTs = rs.getTimestamp("fecha_pago");
                    return new VentaCabeceraRow(
                            rs.getObject("id_venta", Integer.class),
                            rs.getString("folio"),
                            rs.getString("codigo_canal_venta"),
                            rs.getString("codigo_estado_venta"),
                            rs.getString("codigo_metodo_pago"),
                            rs.getString("cliente_referencia"),
                            rs.getString("referencia_pago"),
                            rs.getBigDecimal("subtotal"),
                            rs.getBigDecimal("impuesto"),
                            rs.getBigDecimal("descuento"),
                            rs.getBigDecimal("total"),
                            rs.getBigDecimal("monto_recibido"),
                            rs.getBigDecimal("cambio_devuelto"),
                            fechaPagoTs != null ? fechaPagoTs.toLocalDateTime() : null,
                            rs.getObject("id_asesor", Integer.class),
                            rs.getObject("id_cajero", Integer.class),
                            rs.getObject("id_caja_sesion", Integer.class)
                    );
                })
                .optional();
    }

    public List<DetalleVentaResponseDto> listarDetallesPorVenta(Integer idVenta) {
        return jdbcClient.sql("""
                SELECT
                    dv.id_detalle_venta,
                    dv.id_producto,
                    p.nombre AS nombre_producto,
                    dv.id_lote_producto,
                    lp.codigo_lote,
                    dv.cantidad,
                    dv.precio_venta_unitario,
                    dv.descuento_unitario,
                    dv.costo_compra_unitario,
                    dv.subtotal_linea
                FROM detalle_venta dv
                JOIN producto p ON p.id_producto = dv.id_producto
                JOIN lote_producto lp ON lp.id_lote_producto = dv.id_lote_producto
                WHERE dv.id_venta = :idVenta
                ORDER BY dv.id_detalle_venta ASC
                """)
                .param("idVenta", idVenta)
                .query((rs, rowNum) -> new DetalleVentaResponseDto(
                        rs.getObject("id_detalle_venta", Integer.class),
                        rs.getObject("id_producto", Integer.class),
                        rs.getString("nombre_producto"),
                        rs.getObject("id_lote_producto", Integer.class),
                        rs.getString("codigo_lote"),
                        rs.getObject("cantidad", Integer.class),
                        rs.getBigDecimal("precio_venta_unitario"),
                        rs.getBigDecimal("descuento_unitario"),
                        rs.getBigDecimal("costo_compra_unitario"),
                        rs.getBigDecimal("subtotal_linea")
                ))
                .list();
    }

    private static Integer extraerClaveGenerada(KeyHolder keyHolder, String entidad) {
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("No se pudo obtener la clave generada para " + entidad);
        }
        return key.intValue();
    }

    public record UsuarioEstado(Integer idUsuario, boolean activo) {
    }

    public record MetodoPagoInfo(
            Integer idMetodoPago,
            String codigo,
            boolean requiereReferenciaBancaria,
            boolean activo) {
    }

    public record CajaSesionBloqueada(Integer idCajaSesion, Integer idEstadoCaja) {
    }

    public record ProductoBloqueado(
            Integer idProducto,
            String nombre,
            BigDecimal precioVentaSugerido,
            boolean esPerecedero,
            int stockTotal,
            boolean activo) {
    }

    public record LoteBloqueado(
            Integer idLoteProducto,
            Integer idProducto,
            String codigoLote,
            LocalDate fechaVencimiento,
            LocalDateTime fechaIngreso,
            int stockActual,
            BigDecimal costoCompraUnitario,
            BigDecimal porcentajeDescuentoUrgencia,
            int idEstadoAlerta) {
    }

    public record VentaCabeceraRow(
            Integer idVenta,
            String folio,
            String codigoCanalVenta,
            String codigoEstadoVenta,
            String codigoMetodoPago,
            String clienteReferencia,
            String referenciaPago,
            BigDecimal subtotal,
            BigDecimal impuesto,
            BigDecimal descuento,
            BigDecimal total,
            BigDecimal montoRecibido,
            BigDecimal cambioDevuelto,
            LocalDateTime fechaPago,
            Integer idAsesor,
            Integer idCajero,
            Integer idCajaSesion) {
    }

    public record NuevaVentaCommand(
            String folio,
            int idCanalVenta,
            int idEstadoVenta,
            Integer idMetodoPago,
            String clienteReferencia,
            String referenciaPago,
            BigDecimal subtotal,
            BigDecimal impuesto,
            BigDecimal descuento,
            BigDecimal total,
            BigDecimal montoRecibido,
            BigDecimal cambioDevuelto,
            LocalDateTime fechaOperacion,
            Integer idCajero,
            Integer idCajaSesion) {
    }

    public record NuevoDetalleVentaCommand(
            Integer idVenta,
            Integer idProducto,
            Integer idLoteProducto,
            int cantidad,
            BigDecimal precioVentaUnitario,
            BigDecimal descuentoUnitario,
            BigDecimal costoCompraUnitario,
            BigDecimal subtotalLinea) {
    }
}
