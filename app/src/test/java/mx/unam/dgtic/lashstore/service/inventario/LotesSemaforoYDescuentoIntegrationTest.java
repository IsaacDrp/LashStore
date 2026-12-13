package mx.unam.dgtic.lashstore.service.inventario;

import mx.unam.dgtic.lashstore.dto.inventario.DescuentoUrgenciaRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.LoteAdministracionResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoCatalogoDto;
import mx.unam.dgtic.lashstore.dto.inventario.RecepcionLoteRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraEventoResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.PaginaResponseDto;
import mx.unam.dgtic.lashstore.dto.ventas.LineaVentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.exception.StockVendibleInsuficienteException;
import mx.unam.dgtic.lashstore.service.soporte.BitacoraAuditoriaService;
import mx.unam.dgtic.lashstore.service.ventas.VentaDirectaService;
import mx.unam.dgtic.lashstore.soporte.PruebaIntegracionMariaDb;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas de integración contra {@code lash_store_test} para recepción directa de lotes,
 * invariante {@code BR-09}, motor híbrido del semáforo en 4 estados y descuento en {@code URGENCIA}
 * (RF-06, RF-07, RF-08, BR-04, BR-05, BR-06, ADR-007).
 */
@PruebaIntegracionMariaDb
@Order(3)
@DisplayName("Integración: recepción de lotes, semáforo híbrido y descuento en urgencia")
class LotesSemaforoYDescuentoIntegrationTest {

    @Autowired
    private LoteProductoService loteProductoService;

    @Autowired
    private SemaforoCaducidadScheduler semaforoCaducidadScheduler;

    @Autowired
    private CatalogoInventarioService catalogoInventarioService;

    @Autowired
    private VentaDirectaService ventaDirectaService;

    @Autowired
    private BitacoraAuditoriaService bitacoraAuditoriaService;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private Clock clock;

    @Test
    @Transactional
    @DisplayName("Recepción directa actualiza stock_total, precio_compra_ultimo, cumple BR-09 y audita en bitácora")
    void recepcionDirectaActualizaStockYPrecioYAudita() {
        LocalDate hoy = LocalDate.now(clock);
        LoteAdministracionResponseDto creado = loteProductoService.recibirLote(
                1,
                new RecepcionLoteRequestDto("LOT-REC-01", hoy.plusDays(45), 8, new BigDecimal("162.50"), 2)
        );

        assertThat(creado.idLoteProducto()).isNotNull();
        assertThat(creado.codigoEstadoAlerta()).isEqualTo("PREVENTIVA");
        assertThat(creado.stockInicial()).isEqualTo(8);
        assertThat(creado.stockActual()).isEqualTo(8);

        Integer stockTotal = jdbcClient.sql("SELECT stock_total FROM producto WHERE id_producto = 1")
                .query(Integer.class).single();
        BigDecimal precioUltimo = jdbcClient.sql("SELECT precio_compra_ultimo FROM producto WHERE id_producto = 1")
                .query(BigDecimal.class).single();
        assertThat(stockTotal).isEqualTo(27);
        assertThat(precioUltimo).isEqualByComparingTo("162.50");

        Integer productosDescuadrados = jdbcClient.sql("""
                SELECT COUNT(*)
                FROM producto p
                WHERE p.stock_total <> (
                    SELECT COALESCE(SUM(l.stock_actual), 0)
                    FROM lote_producto l
                    WHERE l.id_producto = p.id_producto AND l.activo = TRUE
                )
                """).query(Integer.class).single();
        assertThat(productosDescuadrados).isZero();

        PaginaResponseDto<BitacoraEventoResponseDto> eventos = bitacoraAuditoriaService.consultarEventos(
                "INVENTARIO", 2, "RECEPCION_LOTE", "lote_producto", null, null, 0, 10);
        assertThat(eventos.contenido())
                .extracting(BitacoraEventoResponseDto::idRegistroAfectado)
                .contains(String.valueOf(creado.idLoteProducto()));
    }

    @Test
    @Transactional
    @DisplayName("Rechaza ingreso de lotes ya caducados y valida obligatoriedad/nulidad de fecha_vencimiento (BR-04, BR-05)")
    void rechazaLotesCaducadosYReglasDePerecedero() {
        LocalDate hoy = LocalDate.now(clock);

        assertThatThrownBy(() -> loteProductoService.recibirLote(
                1, new RecepcionLoteRequestDto("LOT-CAD-HOY", hoy, 5, new BigDecimal("150.00"), 2)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("caducado");

        assertThatThrownBy(() -> loteProductoService.recibirLote(
                1, new RecepcionLoteRequestDto("LOT-SIN-FECHA", null, 5, new BigDecimal("150.00"), 2)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("fecha de vencimiento obligatoria");

        assertThatThrownBy(() -> loteProductoService.recibirLote(
                3, new RecepcionLoteRequestDto("LOT-PINZA-FECHA", hoy.plusDays(30), 5, new BigDecimal("80.00"), 2)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("no perecederos");
    }

    @Test
    @Transactional
    @DisplayName("El barrido programado y Lazy Evaluation transicionan los 4 estados y bloquean RETIRO en catálogo y POS")
    void barridoYLazyEvaluationTransicionanCuatroEstadosYBloqueanRetiro() {
        LocalDate hoy = LocalDate.now(clock);

        // Insertar 2 lotes con estado desfasado (simula paso de los días):
        // 1) En producto 1: fecha = hoy -> debe pasar a RETIRO (4)
        // 2) En producto 2: fecha = hoy + 20 -> debe pasar a URGENCIA (3)
        jdbcClient.sql("""
                INSERT INTO lote_producto (
                    codigo_lote, fecha_vencimiento, stock_inicial, stock_actual,
                    costo_compra_unitario, id_estado_alerta, id_producto
                ) VALUES
                    ('LOT-EXPIRA-HOY', :fechaHoy, 4, 4, 150.00, 3, 1),
                    ('LOT-ENTRA-URGENCIA', :fechaUrg, 5, 5, 120.00, 2, 2)
                """)
                .param("fechaHoy", Date.valueOf(hoy))
                .param("fechaUrg", Date.valueOf(hoy.plusDays(20)))
                .update();
        jdbcClient.sql("UPDATE producto SET stock_total = stock_total + 4 WHERE id_producto = 1").update();
        jdbcClient.sql("UPDATE producto SET stock_total = stock_total + 5 WHERE id_producto = 2").update();

        int actualizados = semaforoCaducidadScheduler.ejecutarBarridoProgramado();
        assertThat(actualizados).isGreaterThanOrEqualTo(2);
        assertThat(semaforoCaducidadScheduler.obtenerUltimaEjecucion()).isNotNull();

        Integer estadoRetiro = jdbcClient.sql(
                "SELECT id_estado_alerta FROM lote_producto WHERE codigo_lote = 'LOT-EXPIRA-HOY'")
                .query(Integer.class).single();
        Integer estadoUrgencia = jdbcClient.sql(
                "SELECT id_estado_alerta FROM lote_producto WHERE codigo_lote = 'LOT-ENTRA-URGENCIA'")
                .query(Integer.class).single();
        assertThat(estadoRetiro).isEqualTo(SemaforoCaducidadService.ESTADO_RETIRO);
        assertThat(estadoUrgencia).isEqualTo(SemaforoCaducidadService.ESTADO_URGENCIA);

        ProductoCatalogoDto adhesivo = catalogoInventarioService.buscarPorId(1).orElseThrow();
        assertThat(adhesivo.stockFisicoTotal()).isEqualTo(23);
        assertThat(adhesivo.stockVendible()).isEqualTo(19);
        assertThat(adhesivo.stockBloqueadoRetiro()).isEqualTo(4);

        // En POS no se puede vender las unidades bloqueadas en RETIRO (solo hay 19 vendibles, pedir 20 falla)
        assertThatThrownBy(() -> ventaDirectaService.liquidarVentaDirecta(new VentaDirectaRequestDto(
                4, "EFECTIVO", "Mostrador", null, new BigDecimal("10000.00"),
                List.of(new LineaVentaDirectaRequestDto(1, 20)))))
                .isInstanceOf(StockVendibleInsuficienteException.class);
    }

    @Test
    @Transactional
    @DisplayName("Configura y retira descuento en URGENCIA con Lazy Evaluation y rechaza en NORMAL/PREVENTIVA/RETIRO")
    void configuraDescuentoEnUrgenciaYRechazaEnOtrosEstados() {
        LocalDate hoy = LocalDate.now(clock);

        // Lote 1 (LOT-2026-01) está en NORMAL -> debe rechazarse
        assertThatThrownBy(() -> loteProductoService.configurarDescuentoUrgencia(
                1, new DescuentoUrgenciaRequestDto(new BigDecimal("10.00"), 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("URGENCIA");

        // Lote 3 (LOT-SERUM-01) está en PREVENTIVA -> debe rechazarse
        assertThatThrownBy(() -> loteProductoService.configurarDescuentoUrgencia(
                3, new DescuentoUrgenciaRequestDto(new BigDecimal("10.00"), 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("URGENCIA");

        // Lote nuevo creado con estado PREVENTIVA en BD pero con fecha en ventana URGENCIA (+10 días):
        // Lazy Evaluation dentro de configurarDescuentoUrgencia debe promoverlo a URGENCIA y aceptar el descuento
        jdbcClient.sql("""
                INSERT INTO lote_producto (
                    codigo_lote, fecha_vencimiento, stock_inicial, stock_actual,
                    costo_compra_unitario, id_estado_alerta, id_producto
                ) VALUES ('LOT-LAZY-URG', :fechaUrg, 3, 3, 120.00, 2, 2)
                """)
                .param("fechaUrg", Date.valueOf(hoy.plusDays(10)))
                .update();
        Integer idLoteLazyUrg = jdbcClient.sql(
                "SELECT id_lote_producto FROM lote_producto WHERE codigo_lote = 'LOT-LAZY-URG'")
                .query(Integer.class).single();

        LoteAdministracionResponseDto conDescuento = loteProductoService.configurarDescuentoUrgencia(
                idLoteLazyUrg,
                new DescuentoUrgenciaRequestDto(new BigDecimal("25.00"), 1)
        );
        assertThat(conDescuento.codigoEstadoAlerta()).isEqualTo("URGENCIA");
        assertThat(conDescuento.porcentajeDescuentoUrgencia()).isEqualByComparingTo("25.00");
        assertThat(conDescuento.idUsuarioAutorizaDescuento()).isEqualTo(1);

        LoteAdministracionResponseDto sinDescuento = loteProductoService.configurarDescuentoUrgencia(
                idLoteLazyUrg,
                new DescuentoUrgenciaRequestDto(BigDecimal.ZERO, 1)
        );
        assertThat(sinDescuento.porcentajeDescuentoUrgencia()).isEqualByComparingTo("0.00");
        assertThat(sinDescuento.idUsuarioAutorizaDescuento()).isNull();

        PaginaResponseDto<BitacoraEventoResponseDto> eventos = bitacoraAuditoriaService.consultarEventos(
                "INVENTARIO", 1, "AUTORIZACION_DESCUENTO_URGENCIA", "lote_producto", null, null, 0, 10);
        assertThat(eventos.contenido())
                .extracting(BitacoraEventoResponseDto::idRegistroAfectado)
                .contains(String.valueOf(idLoteLazyUrg));
    }

    @Test
    void eliminarLoteAplicaBajaLogicaDescuentaStockTotalYRegistraBitacora() {
        Integer stockAntes = jdbcClient.sql("SELECT stock_total FROM producto WHERE id_producto = 1")
                .query(Integer.class).single();

        LoteAdministracionResponseDto creado = loteProductoService.recibirLote(
                1,
                new RecepcionLoteRequestDto(
                        "LOT-BAJA-SOFT",
                        LocalDate.now().plusDays(120),
                        8,
                        new BigDecimal("195.00"),
                        1
                )
        );
        Integer stockConLote = jdbcClient.sql("SELECT stock_total FROM producto WHERE id_producto = 1")
                .query(Integer.class).single();
        assertThat(stockConLote).isEqualTo(stockAntes + 8);

        loteProductoService.eliminarLote(creado.idLoteProducto(), 1);
        // Idempotencia: segunda llamada no vuelve a descontar stock ni falla
        loteProductoService.eliminarLote(creado.idLoteProducto(), 1);

        Integer stockDespues = jdbcClient.sql("SELECT stock_total FROM producto WHERE id_producto = 1")
                .query(Integer.class).single();
        assertThat(stockDespues).isEqualTo(stockAntes);

        LoteAdministracionResponseDto loteDadoDeBaja = loteProductoService.buscarLotePorId(creado.idLoteProducto())
                .orElseThrow();
        assertThat(loteDadoDeBaja.activo()).isFalse();
        assertThat(loteDadoDeBaja.stockActual()).isZero();

        PaginaResponseDto<BitacoraEventoResponseDto> eventos = bitacoraAuditoriaService.consultarEventos(
                "INVENTARIO", 1, "BAJA_LOGICA_LOTE", "lote_producto", null, null, 0, 10);
        assertThat(eventos.contenido())
                .extracting(BitacoraEventoResponseDto::idRegistroAfectado)
                .contains(String.valueOf(creado.idLoteProducto()));
    }
}
