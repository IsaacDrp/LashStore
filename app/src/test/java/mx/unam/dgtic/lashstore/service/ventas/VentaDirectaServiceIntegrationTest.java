package mx.unam.dgtic.lashstore.service.ventas;

import mx.unam.dgtic.lashstore.dto.ventas.DetalleVentaResponseDto;
import mx.unam.dgtic.lashstore.dto.ventas.LineaVentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaResponseDto;
import mx.unam.dgtic.lashstore.exception.CajaSinSesionAbiertaException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.exception.StockVendibleInsuficienteException;
import mx.unam.dgtic.lashstore.soporte.PruebaIntegracionMariaDb;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas de integración contra {@code lash_store_test} para la liquidación de ventas directas
 * con bloqueo pesimista {@code ADR-007}, partición {@code Split-Batch FEFO/FIFO} e invariante {@code BR-09}.
 */
@PruebaIntegracionMariaDb
@Order(3)
@DisplayName("Integración: liquidación de venta directa con bloqueo ADR-007")
class VentaDirectaServiceIntegrationTest {

    @Autowired
    private VentaDirectaService ventaDirectaService;

    @Autowired
    private JdbcClient jdbcClient;

    private CajaTotalesSnapshot consultarCajaAbierta(Integer idCajero) {
        return jdbcClient.sql("""
                SELECT id_caja_sesion,
                       total_ventas_efectivo,
                       total_ventas_transferencia,
                       total_ingresos_brutos,
                       total_ganancia_neta
                FROM caja_sesion
                WHERE cajero_abierto_uq = :idCajero
                """)
                .param("idCajero", idCajero)
                .query((rs, rowNum) -> new CajaTotalesSnapshot(
                        rs.getInt("id_caja_sesion"),
                        rs.getBigDecimal("total_ventas_efectivo"),
                        rs.getBigDecimal("total_ventas_transferencia"),
                        rs.getBigDecimal("total_ingresos_brutos"),
                        rs.getBigDecimal("total_ganancia_neta")
                ))
                .single();
    }

    private int consultarStockLote(Integer idLoteProducto) {
        return jdbcClient.sql("SELECT stock_actual FROM lote_producto WHERE id_lote_producto = :idLote")
                .param("idLote", idLoteProducto)
                .query(Integer.class)
                .single();
    }

    private int consultarStockProducto(Integer idProducto) {
        return jdbcClient.sql("SELECT stock_total FROM producto WHERE id_producto = :idProducto")
                .param("idProducto", idProducto)
                .query(Integer.class)
                .single();
    }

    private void verificarInvarianteBr09() {
        Integer productosDescuadrados = jdbcClient.sql("""
                SELECT COUNT(*)
                FROM producto p
                WHERE p.stock_total <> (
                    SELECT COALESCE(SUM(l.stock_actual), 0)
                    FROM lote_producto l
                    WHERE l.id_producto = p.id_producto AND l.activo = TRUE
                )
                """)
                .query(Integer.class)
                .single();

        Integer lotesDescuadrados = jdbcClient.sql("""
                SELECT COUNT(*)
                FROM lote_producto l
                WHERE l.stock_actual <> l.stock_inicial
                  - COALESCE((
                      SELECT SUM(d.cantidad)
                      FROM detalle_venta d
                      JOIN venta v USING (id_venta)
                      WHERE d.id_lote_producto = l.id_lote_producto
                        AND v.id_estado_venta = 2
                  ), 0)
                  - COALESCE((
                      SELECT SUM(m.cantidad)
                      FROM merma m
                      WHERE m.id_lote_producto = l.id_lote_producto
                  ), 0)
                """)
                .query(Integer.class)
                .single();

        assertThat(productosDescuadrados).as("BR-09 productos descuadrados").isZero();
        assertThat(lotesDescuadrados).as("BR-09 lotes descuadrados").isZero();
    }

    @Test
    @Transactional
    @DisplayName("Venta en efectivo de 2 unidades del producto 1 descuenta de LOT-2026-02, actualiza caja y cumple BR-09")
    void ventaEfectivoDescuentaFefoYActualizaCajaYBr09() {
        CajaTotalesSnapshot cajaAntes = consultarCajaAbierta(4);
        int stockLoteAntes = consultarStockLote(2);
        int stockProductoAntes = consultarStockProducto(1);

        var solicitud = new VentaDirectaRequestDto(
                4,
                "EFECTIVO",
                "Mostrador - Prueba",
                null,
                new BigDecimal("600.00"),
                List.of(new LineaVentaDirectaRequestDto(1, 2))
        );

        VentaResponseDto respuesta = ventaDirectaService.liquidarVentaDirecta(solicitud);

        assertThat(respuesta.idVenta()).isNotNull();
        assertThat(respuesta.folio()).startsWith("VTA-");
        assertThat(respuesta.codigoCanalVenta()).isEqualTo("MOSTRADOR");
        assertThat(respuesta.codigoEstadoVenta()).isEqualTo("PAGADO");
        assertThat(respuesta.codigoMetodoPago()).isEqualTo("EFECTIVO");
        assertThat(respuesta.subtotal()).isEqualByComparingTo("700.00");
        assertThat(respuesta.descuento()).isEqualByComparingTo("105.00");
        assertThat(respuesta.total()).isEqualByComparingTo("595.00");
        assertThat(respuesta.montoRecibido()).isEqualByComparingTo("600.00");
        assertThat(respuesta.cambioDevuelto()).isEqualByComparingTo("5.00");
        assertThat(respuesta.idCajaSesion()).isEqualTo(cajaAntes.idCajaSesion());
        assertThat(respuesta.detalles()).hasSize(1);
        assertThat(respuesta.detalles().getFirst().codigoLote()).isEqualTo("LOT-2026-02");
        assertThat(respuesta.detalles().getFirst().cantidad()).isEqualTo(2);

        assertThat(consultarStockLote(2)).isEqualTo(stockLoteAntes - 2);
        assertThat(consultarStockProducto(1)).isEqualTo(stockProductoAntes - 2);

        CajaTotalesSnapshot cajaDespues = consultarCajaAbierta(4);
        assertThat(cajaDespues.totalVentasEfectivo())
                .isEqualByComparingTo(cajaAntes.totalVentasEfectivo().add(new BigDecimal("595.00")));
        assertThat(cajaDespues.totalIngresosBrutos())
                .isEqualByComparingTo(cajaAntes.totalIngresosBrutos().add(new BigDecimal("595.00")));
        // (297.50 - 150.00) * 2 = 295.00
        assertThat(cajaDespues.totalGananciaNeta())
                .isEqualByComparingTo(cajaAntes.totalGananciaNeta().add(new BigDecimal("295.00")));

        verificarInvarianteBr09();
    }

    @Test
    @Transactional
    @DisplayName("Venta Split-Batch FEFO de 11 unidades reparte 9 de LOT-2026-02 (15% desc.) y 2 de LOT-2026-01")
    void ventaSplitBatchFefoReparteEntreDosLotes() {
        var solicitud = new VentaDirectaRequestDto(
                4,
                "EFECTIVO",
                "Mostrador - Split Batch",
                null,
                new BigDecimal("3500.00"),
                List.of(new LineaVentaDirectaRequestDto(1, 11))
        );

        VentaResponseDto respuesta = ventaDirectaService.liquidarVentaDirecta(solicitud);

        assertThat(respuesta.subtotal()).isEqualByComparingTo("3850.00");
        assertThat(respuesta.descuento()).isEqualByComparingTo("472.50");
        assertThat(respuesta.total()).isEqualByComparingTo("3377.50");
        assertThat(respuesta.cambioDevuelto()).isEqualByComparingTo("122.50");

        assertThat(respuesta.detalles()).hasSize(2);
        DetalleVentaResponseDto lineaUrgencia = respuesta.detalles().get(0);
        assertThat(lineaUrgencia.codigoLote()).isEqualTo("LOT-2026-02");
        assertThat(lineaUrgencia.cantidad()).isEqualTo(9);
        assertThat(lineaUrgencia.descuentoUnitario()).isEqualByComparingTo("52.50");
        assertThat(lineaUrgencia.subtotalLinea()).isEqualByComparingTo("2677.50");

        DetalleVentaResponseDto lineaNormal = respuesta.detalles().get(1);
        assertThat(lineaNormal.codigoLote()).isEqualTo("LOT-2026-01");
        assertThat(lineaNormal.cantidad()).isEqualTo(2);
        assertThat(lineaNormal.descuentoUnitario()).isEqualByComparingTo("0.00");
        assertThat(lineaNormal.subtotalLinea()).isEqualByComparingTo("700.00");

        Integer filasDetalle = jdbcClient.sql("SELECT COUNT(*) FROM detalle_venta WHERE id_venta = :idVenta")
                .param("idVenta", respuesta.idVenta())
                .query(Integer.class)
                .single();
        assertThat(filasDetalle).isEqualTo(2);

        assertThat(consultarStockLote(2)).isZero();
        assertThat(consultarStockLote(1)).isEqualTo(8);
        assertThat(consultarStockProducto(1)).isEqualTo(8);

        verificarInvarianteBr09();
    }

    @Test
    @Transactional
    @DisplayName("Rechaza con StockVendibleInsuficienteException cuando se piden 50 unidades del producto 1")
    void rechazaCuandoStockVendibleEsInsuficiente() {
        var solicitud = new VentaDirectaRequestDto(
                4,
                "EFECTIVO",
                "Mostrador",
                null,
                new BigDecimal("20000.00"),
                List.of(new LineaVentaDirectaRequestDto(1, 50))
        );

        assertThatThrownBy(() -> ventaDirectaService.liquidarVentaDirecta(solicitud))
                .isInstanceOf(StockVendibleInsuficienteException.class)
                .satisfies(ex -> {
                    var stockEx = (StockVendibleInsuficienteException) ex;
                    assertThat(stockEx.getIdProducto()).isEqualTo(1);
                    assertThat(stockEx.getSolicitado()).isEqualTo(50);
                    assertThat(stockEx.getDisponible()).isEqualTo(19);
                });
    }

    @Test
    @Transactional
    @DisplayName("Rechaza con ReglaNegocioException una venta por TRANSFERENCIA sin referenciaPago")
    void rechazaTransferenciaSinReferenciaPago() {
        var solicitud = new VentaDirectaRequestDto(
                4,
                "TRANSFERENCIA",
                "Mostrador",
                null,
                null,
                List.of(new LineaVentaDirectaRequestDto(1, 1))
        );

        assertThatThrownBy(() -> ventaDirectaService.liquidarVentaDirecta(solicitud))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("referencia bancaria");
    }

    @Test
    @Transactional
    @DisplayName("Liquida venta por TRANSFERENCIA con referenciaPago SPEI-998877 y acumula en caja")
    void aceptaTransferenciaConReferenciaPago() {
        CajaTotalesSnapshot cajaAntes = consultarCajaAbierta(4);

        var solicitud = new VentaDirectaRequestDto(
                4,
                "TRANSFERENCIA",
                "Mostrador - Transferencia",
                "SPEI-998877",
                null,
                List.of(new LineaVentaDirectaRequestDto(1, 1))
        );

        VentaResponseDto respuesta = ventaDirectaService.liquidarVentaDirecta(solicitud);

        assertThat(respuesta.codigoMetodoPago()).isEqualTo("TRANSFERENCIA");
        assertThat(respuesta.referenciaPago()).isEqualTo("SPEI-998877");
        assertThat(respuesta.total()).isEqualByComparingTo("297.50");
        assertThat(respuesta.montoRecibido()).isEqualByComparingTo("297.50");
        assertThat(respuesta.cambioDevuelto()).isEqualByComparingTo("0.00");

        CajaTotalesSnapshot cajaDespues = consultarCajaAbierta(4);
        assertThat(cajaDespues.totalVentasTransferencia())
                .isEqualByComparingTo(cajaAntes.totalVentasTransferencia().add(new BigDecimal("297.50")));

        verificarInvarianteBr09();
    }

    @Test
    @Transactional
    @DisplayName("Rechaza con CajaSinSesionAbiertaException cuando el usuario no tiene sesión de caja abierta")
    void rechazaCuandoCajeroNoTieneSesionAbierta() {
        var solicitud = new VentaDirectaRequestDto(
                3,
                "EFECTIVO",
                "Mostrador",
                null,
                new BigDecimal("500.00"),
                List.of(new LineaVentaDirectaRequestDto(1, 1))
        );

        assertThatThrownBy(() -> ventaDirectaService.liquidarVentaDirecta(solicitud))
                .isInstanceOf(CajaSinSesionAbiertaException.class)
                .hasMessageContaining("sesión de caja abierta");
    }

    private record CajaTotalesSnapshot(
            int idCajaSesion,
            BigDecimal totalVentasEfectivo,
            BigDecimal totalVentasTransferencia,
            BigDecimal totalIngresosBrutos,
            BigDecimal totalGananciaNeta) {
    }
}
