package mx.unam.dgtic.lashstore.service.inventario;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.domain.inventario.InventarioStockVendible;
import mx.unam.dgtic.lashstore.domain.inventario.LoteProducto;
import mx.unam.dgtic.lashstore.domain.inventario.Producto;
import mx.unam.dgtic.lashstore.dto.inventario.LoteVendibleDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoCatalogoDto;
import mx.unam.dgtic.lashstore.repository.inventario.InventarioStockVendibleRepository;
import mx.unam.dgtic.lashstore.repository.inventario.LoteProductoRepository;
import mx.unam.dgtic.lashstore.repository.inventario.ProductoRepository;
import mx.unam.dgtic.lashstore.service.soporte.MultimediaStorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementación de consulta del catálogo de inventario vendible con evaluación reactiva
 * ({@code Lazy Evaluation}) del semáforo de caducidad (BR-05, RNF-02).
 * <p>Ordena los lotes en memoria según {@code ADR-007} (FEFO para perecederos y FIFO para no
 * perecederos) y calcula el descuento unitario cuando el lote está en alerta {@code URGENCIA}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class CatalogoInventarioServiceImpl implements CatalogoInventarioService {

    private static final String CODIGO_ALERTA_URGENCIA = "URGENCIA";
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal CERO_ESCALA_2 = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private static final Comparator<LoteProducto> COMPARADOR_FEFO = Comparator
            .comparing(LoteProducto::getFechaVencimiento, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(LoteProducto::getId);

    private static final Comparator<LoteProducto> COMPARADOR_FIFO = Comparator
            .comparing(LoteProducto::getFechaIngreso, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(LoteProducto::getId);

    private final InventarioStockVendibleRepository inventarioStockVendibleRepository;
    private final LoteProductoRepository loteProductoRepository;
    private final ProductoRepository productoRepository;
    private final SemaforoCaducidadService semaforoCaducidadService;
    private final MultimediaStorageService multimediaStorageService;
    private final Clock clock;

    @Override
    public List<ProductoCatalogoDto> obtenerTodos() {
        List<Producto> activos = productoRepository.findByActivoTrueOrderByIdAsc();
        if (activos.isEmpty()) {
            log.debug("Catálogo de inventario sin productos activos registrados");
            return List.of();
        }

        List<Integer> idsActivos = activos.stream()
                .map(Producto::getId)
                .toList();
        Set<Integer> conjuntoActivos = new LinkedHashSet<>(idsActivos);

        semaforoCaducidadService.sincronizarLotesPorProductos(idsActivos);

        List<InventarioStockVendible> productos = inventarioStockVendibleRepository.findAll().stream()
                .filter(p -> conjuntoActivos.contains(p.getIdProducto()))
                .toList();
        if (productos.isEmpty()) {
            return List.of();
        }

        LocalDate hoy = LocalDate.now(clock);
        Map<Integer, List<LoteProducto>> lotesPorProducto = loteProductoRepository
                .buscarLotesVendiblesPorProductos(idsActivos, hoy)
                .stream()
                .collect(Collectors.groupingBy(lote -> lote.getProducto().getId()));

        return productos.stream()
                .map(producto -> construirProductoCatalogo(
                        producto,
                        lotesPorProducto.getOrDefault(producto.getIdProducto(), List.of())))
                .toList();
    }

    @Override
    public Optional<ProductoCatalogoDto> buscarPorId(Integer idProducto) {
        if (idProducto == null || !productoRepository.existsByIdAndActivoTrue(idProducto)) {
            return Optional.empty();
        }
        semaforoCaducidadService.sincronizarLotesPorProductos(List.of(idProducto));
        return inventarioStockVendibleRepository.findById(idProducto)
                .map(this::cargarYConstruirProductoCatalogo);
    }

    @Override
    public Optional<ProductoCatalogoDto> buscarPorCodigoBarras(String codigoBarras) {
        if (codigoBarras == null || codigoBarras.isBlank()) {
            return Optional.empty();
        }
        Optional<Producto> productoOpt = productoRepository.findByCodigoBarras(codigoBarras.trim());
        if (productoOpt.isEmpty() || !Boolean.TRUE.equals(productoOpt.get().getActivo())) {
            return Optional.empty();
        }
        Integer idProducto = productoOpt.get().getId();
        semaforoCaducidadService.sincronizarLotesPorProductos(List.of(idProducto));
        return inventarioStockVendibleRepository.findById(idProducto)
                .map(this::cargarYConstruirProductoCatalogo);
    }

    private ProductoCatalogoDto cargarYConstruirProductoCatalogo(InventarioStockVendible producto) {
        LocalDate hoy = LocalDate.now(clock);
        List<LoteProducto> lotes = loteProductoRepository.buscarLotesVendiblesPorProductos(
                List.of(producto.getIdProducto()),
                hoy);
        return construirProductoCatalogo(producto, lotes);
    }

    private ProductoCatalogoDto construirProductoCatalogo(
            InventarioStockVendible producto,
            List<LoteProducto> lotes) {
        Comparator<LoteProducto> comparador = Boolean.TRUE.equals(producto.getEsPerecedero())
                ? COMPARADOR_FEFO
                : COMPARADOR_FIFO;

        BigDecimal precioBruto = producto.getPrecioVentaSugerido() != null
                ? producto.getPrecioVentaSugerido()
                : CERO_ESCALA_2;

        List<LoteVendibleDto> lotesVendibles = lotes.stream()
                .sorted(comparador)
                .map(lote -> construirLoteVendible(lote, precioBruto))
                .toList();

        LoteVendibleDto loteSugerido = lotesVendibles.isEmpty() ? null : lotesVendibles.getFirst();

        return new ProductoCatalogoDto(
                producto.getIdProducto(),
                producto.getCodigoBarras(),
                producto.getNombre(),
                multimediaStorageService.resolverUrlImagen(producto.getImagenObjectKey()),
                producto.getEsPerecedero(),
                producto.getPrecioVentaSugerido(),
                producto.getStockMinimo(),
                producto.getStockFisicoTotal(),
                convertirEnteroSeguro(producto.getStockVendible()),
                convertirEnteroSeguro(producto.getStockBloqueadoRetiro()),
                producto.getAlertaStockVendibleBajo(),
                loteSugerido,
                lotesVendibles
        );
    }

    private LoteVendibleDto construirLoteVendible(LoteProducto lote, BigDecimal precioBruto) {
        String codigoEstadoAlerta = lote.getEstadoAlerta() != null
                ? lote.getEstadoAlerta().getCodigo()
                : null;
        BigDecimal porcentaje = lote.getPorcentajeDescuentoUrgencia() != null
                ? lote.getPorcentajeDescuentoUrgencia()
                : BigDecimal.ZERO;

        BigDecimal descuentoUnitario = (CODIGO_ALERTA_URGENCIA.equals(codigoEstadoAlerta)
                && porcentaje.compareTo(BigDecimal.ZERO) > 0)
                ? precioBruto.multiply(porcentaje).divide(CIEN, 2, RoundingMode.HALF_UP)
                : CERO_ESCALA_2;

        BigDecimal precioNetoUnitario = precioBruto.subtract(descuentoUnitario);

        return new LoteVendibleDto(
                lote.getId(),
                lote.getCodigoLote(),
                lote.getFechaIngreso(),
                lote.getFechaVencimiento(),
                lote.getStockActual(),
                codigoEstadoAlerta,
                porcentaje,
                precioBruto,
                descuentoUnitario,
                precioNetoUnitario
        );
    }

    private static Integer convertirEnteroSeguro(BigDecimal valor) {
        return valor != null ? valor.intValueExact() : 0;
    }
}
