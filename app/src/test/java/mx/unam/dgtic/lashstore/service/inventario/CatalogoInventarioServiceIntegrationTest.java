package mx.unam.dgtic.lashstore.service.inventario;

import jakarta.persistence.EntityManager;
import mx.unam.dgtic.lashstore.domain.inventario.LoteProducto;
import mx.unam.dgtic.lashstore.dto.inventario.LoteVendibleDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoCatalogoDto;
import mx.unam.dgtic.lashstore.repository.catalogo.EstadoAlertaRepository;
import mx.unam.dgtic.lashstore.repository.inventario.LoteProductoRepository;
import mx.unam.dgtic.lashstore.repository.inventario.ProductoRepository;
import mx.unam.dgtic.lashstore.soporte.PruebaIntegracionMariaDb;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas de integración contra {@code lash_store_test} para la lectura del catálogo
 * con stock vendible separado y ordenamiento de lotes FEFO/FIFO.
 */
@PruebaIntegracionMariaDb
@Order(3)
@DisplayName("Integración: catálogo con stock vendible y lote FEFO/FIFO")
class CatalogoInventarioServiceIntegrationTest {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");

    @Autowired
    private CatalogoInventarioService catalogoInventarioService;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private LoteProductoRepository loteProductoRepository;

    @Autowired
    private EstadoAlertaRepository estadoAlertaRepository;

    @Autowired
    private EntityManager em;

    @Test
    @DisplayName("obtenerTodos() devuelve los 3 productos semilla con lote sugerido FEFO/FIFO y descuento de urgencia")
    void obtenerTodosDevuelveProductosSemillaOrdenadosFefoYFifo() {
        List<ProductoCatalogoDto> catalogo = catalogoInventarioService.obtenerTodos();

        assertThat(catalogo).hasSize(3);

        ProductoCatalogoDto adhesivo = catalogo.stream()
                .filter(p -> Integer.valueOf(1).equals(p.idProducto()))
                .findFirst()
                .orElseThrow();
        assertThat(adhesivo.stockFisicoTotal()).isEqualTo(19);
        assertThat(adhesivo.stockVendible()).isEqualTo(19);
        assertThat(adhesivo.stockBloqueadoRetiro()).isZero();
        assertThat(adhesivo.loteSugerido()).isNotNull();
        assertThat(adhesivo.loteSugerido().codigoLote()).isEqualTo("LOT-2026-02");
        assertThat(adhesivo.loteSugerido().codigoEstadoAlerta()).isEqualTo("URGENCIA");
        assertThat(adhesivo.loteSugerido().precioBrutoUnitario()).isEqualByComparingTo("350.00");
        assertThat(adhesivo.loteSugerido().descuentoUnitario()).isEqualByComparingTo("52.50");
        assertThat(adhesivo.loteSugerido().precioNetoUnitario()).isEqualByComparingTo("297.50");

        assertThat(adhesivo.lotesVendibles())
                .extracting(LoteVendibleDto::codigoLote)
                .containsExactly("LOT-2026-02", "LOT-2026-01");
        LoteVendibleDto loteNormal = adhesivo.lotesVendibles().get(1);
        assertThat(loteNormal.codigoEstadoAlerta()).isEqualTo("NORMAL");
        assertThat(loteNormal.descuentoUnitario()).isEqualByComparingTo("0.00");
        assertThat(loteNormal.precioNetoUnitario()).isEqualByComparingTo("350.00");

        ProductoCatalogoDto pinza = catalogo.stream()
                .filter(p -> Integer.valueOf(3).equals(p.idProducto()))
                .findFirst()
                .orElseThrow();
        assertThat(pinza.esPerecedero()).isFalse();
        assertThat(pinza.stockVendible()).isEqualTo(10);
        assertThat(pinza.loteSugerido()).isNotNull();
        assertThat(pinza.loteSugerido().codigoLote()).isEqualTo("LOT-PINZA-01");
        assertThat(pinza.loteSugerido().fechaVencimiento()).isNull();
        assertThat(pinza.loteSugerido().precioNetoUnitario()).isEqualByComparingTo("190.00");
    }

    @Test
    @Transactional
    @DisplayName("Producto no perecedero sugiere lotes por FIFO según fechaIngreso ascendente")
    void productoNoPerecederoOrdenaLotesPorFifo() {
        var pinza = productoRepository.findById(3).orElseThrow();
        var loteBase = loteProductoRepository.findByProductoIdAndCodigoLote(3, "LOT-PINZA-01").orElseThrow();

        var lotePosterior = new LoteProducto();
        lotePosterior.setCodigoLote("LOT-PINZA-02");
        lotePosterior.setFechaIngreso(loteBase.getFechaIngreso().plusMinutes(10));
        lotePosterior.setFechaVencimiento(null);
        lotePosterior.setStockInicial(5);
        lotePosterior.setStockActual(5);
        lotePosterior.setCostoCompraUnitario(new BigDecimal("82.00"));
        lotePosterior.setEstadoAlerta(estadoAlertaRepository.getReferenceById(1));
        lotePosterior.setProducto(pinza);
        loteProductoRepository.save(lotePosterior);

        pinza.setStockTotal(pinza.getStockTotal() + 5);
        em.flush();
        em.clear();

        ProductoCatalogoDto resultado = catalogoInventarioService.buscarPorId(3).orElseThrow();

        assertThat(resultado.stockVendible()).isEqualTo(15);
        assertThat(resultado.loteSugerido()).isNotNull();
        assertThat(resultado.loteSugerido().codigoLote()).isEqualTo("LOT-PINZA-01");
        assertThat(resultado.lotesVendibles())
                .extracting(LoteVendibleDto::codigoLote)
                .containsExactly("LOT-PINZA-01", "LOT-PINZA-02");
    }

    @Test
    @Transactional
    @DisplayName("Excluye lotes caducados y lotes en estado RETIRO de lotesVendibles y stockVendible")
    void excluyeLotesCaducadosYLotesEnRetiro() {
        LocalDate hoy = LocalDate.now(ZONA_MEXICO);
        var adhesivo = productoRepository.findById(1).orElseThrow();

        var loteCaducado = new LoteProducto();
        loteCaducado.setCodigoLote("LOT-CADUCADO-TEST");
        loteCaducado.setFechaVencimiento(hoy.minusDays(1));
        loteCaducado.setStockInicial(4);
        loteCaducado.setStockActual(4);
        loteCaducado.setCostoCompraUnitario(new BigDecimal("150.00"));
        loteCaducado.setEstadoAlerta(estadoAlertaRepository.getReferenceById(3));
        loteCaducado.setProducto(adhesivo);
        loteProductoRepository.save(loteCaducado);

        var loteRetiro = new LoteProducto();
        loteRetiro.setCodigoLote("LOT-RETIRO-TEST");
        loteRetiro.setFechaVencimiento(hoy.plusDays(20));
        loteRetiro.setStockInicial(3);
        loteRetiro.setStockActual(3);
        loteRetiro.setCostoCompraUnitario(new BigDecimal("150.00"));
        loteRetiro.setEstadoAlerta(estadoAlertaRepository.getReferenceById(4));
        loteRetiro.setProducto(adhesivo);
        loteProductoRepository.save(loteRetiro);

        adhesivo.setStockTotal(adhesivo.getStockTotal() + 7);
        em.flush();
        em.clear();

        ProductoCatalogoDto resultado = catalogoInventarioService.buscarPorId(1).orElseThrow();

        assertThat(resultado.stockFisicoTotal()).isEqualTo(26);
        assertThat(resultado.stockVendible()).isEqualTo(19);
        assertThat(resultado.stockBloqueadoRetiro()).isEqualTo(7);
        assertThat(resultado.lotesVendibles())
                .extracting(LoteVendibleDto::codigoLote)
                .containsExactly("LOT-2026-02", "LOT-2026-01")
                .doesNotContain("LOT-CADUCADO-TEST", "LOT-RETIRO-TEST");
    }
}
