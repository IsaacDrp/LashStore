package mx.unam.dgtic.lashstore.service.inventario;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.domain.catalogo.Categoria;
import mx.unam.dgtic.lashstore.domain.catalogo.Marca;
import mx.unam.dgtic.lashstore.domain.inventario.Producto;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraRegistroCommand;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.repository.catalogo.CategoriaRepository;
import mx.unam.dgtic.lashstore.repository.catalogo.MarcaRepository;
import mx.unam.dgtic.lashstore.repository.inventario.LoteProductoRepository;
import mx.unam.dgtic.lashstore.repository.inventario.ProductoRepository;
import mx.unam.dgtic.lashstore.service.soporte.BitacoraAuditoriaService;
import mx.unam.dgtic.lashstore.service.soporte.ConfiguracionSistemaService;
import mx.unam.dgtic.lashstore.service.soporte.MultimediaStorageService;
import mx.unam.dgtic.lashstore.service.soporte.ValidadorUsuarioOperativo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementación CRUD de productos con herencia de umbrales globales desde
 * {@code configuracion_sistema}, recálculo del semáforo y auditoría {@code Append-Only} (RF-05, BR-04).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductoServiceImpl implements ProductoService {

    private static final String MODULO_INVENTARIO = "INVENTARIO";
    private static final String ENTIDAD = "producto";
    private static final String CLAVE_DIAS_PREVENTIVA = "DIAS_ALERTA_PREVENTIVA";
    private static final String CLAVE_DIAS_URGENCIA = "DIAS_ADVERTENCIA_URGENCIA";
    private static final int DEFAULT_STOCK_MINIMO = 5;
    private static final int DEFAULT_DIAS_PREVENTIVA = 60;
    private static final int DEFAULT_DIAS_URGENCIA = 30;

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final MarcaRepository marcaRepository;
    private final LoteProductoRepository loteProductoRepository;
    private final ConfiguracionSistemaService configuracionSistemaService;
    private final SemaforoCaducidadService semaforoCaducidadService;
    private final ValidadorUsuarioOperativo validadorUsuarioOperativo;
    private final BitacoraAuditoriaService bitacoraAuditoriaService;
    private final MultimediaStorageService multimediaStorageService;

    @Override
    @Transactional(readOnly = true)
    public List<ProductoResponseDto> obtenerTodosAdmin(boolean soloActivos) {
        List<Producto> lista = soloActivos
                ? productoRepository.findByActivoTrueOrderByIdAsc()
                : productoRepository.findAllByOrderByIdAsc();
        return lista.stream().map(this::aDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductoResponseDto> buscarDetallePorId(Integer idProducto) {
        if (idProducto == null) {
            return Optional.empty();
        }
        return productoRepository.findById(idProducto).map(this::aDto);
    }

    @Override
    @Transactional
    public ProductoResponseDto guardar(ProductoRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "operador");
        Categoria categoria = validarCategoriaActiva(solicitud.idCategoria());
        Marca marca = validarMarcaActiva(solicitud.idMarca());

        String codigoBarras = solicitud.codigoBarras().trim();
        productoRepository.findByCodigoBarrasIgnoreCase(codigoBarras).ifPresent(existente -> {
            throw new ReglaNegocioException(
                    "Ya existe un producto registrado con el código de barras '" + codigoBarras + "'");
        });

        UmbralesResueltos umbrales = resolverYValidarUmbrales(
                solicitud.esPerecedero(),
                solicitud.diasAlertaPreventiva(),
                solicitud.diasAdvertenciaUrgencia()
        );

        Producto entidad = new Producto();
        entidad.setCodigoBarras(codigoBarras);
        entidad.setNombre(solicitud.nombre().trim());
        entidad.setDescripcion(normalizarOpcional(solicitud.descripcion()));
        entidad.setPrecioCompraUltimo(solicitud.precioCompraUltimo().setScale(2, RoundingMode.HALF_UP));
        entidad.setPrecioVentaSugerido(solicitud.precioVentaSugerido().setScale(2, RoundingMode.HALF_UP));
        entidad.setStockTotal(0);
        entidad.setStockMinimo(solicitud.stockMinimo() != null ? solicitud.stockMinimo() : DEFAULT_STOCK_MINIMO);
        entidad.setEsPerecedero(solicitud.esPerecedero());
        entidad.setDiasAlertaPreventiva(umbrales.diasPreventiva());
        entidad.setDiasAdvertenciaUrgencia(umbrales.diasUrgencia());
        entidad.setActivo(Boolean.TRUE);
        entidad.setCategoria(categoria);
        entidad.setMarca(marca);

        Producto guardado = productoRepository.saveAndFlush(entidad);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "CREAR_PRODUCTO",
                ENTIDAD,
                String.valueOf(guardado.getId()),
                null,
                snapshot(guardado),
                usuario.getId(),
                null
        ));

        log.info("Producto creado: id={}, codigoBarras='{}', nombre='{}'",
                guardado.getId(), guardado.getCodigoBarras(), guardado.getNombre());
        return aDto(guardado);
    }

    @Override
    @Transactional
    public ProductoResponseDto actualizar(Integer idProducto, ProductoRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "operador");
        Producto entidad = productoRepository.findById(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        Categoria categoria = validarCategoriaActiva(solicitud.idCategoria());
        Marca marca = validarMarcaActiva(solicitud.idMarca());

        String codigoBarras = solicitud.codigoBarras().trim();
        productoRepository.findByCodigoBarrasIgnoreCase(codigoBarras)
                .filter(existente -> !existente.getId().equals(idProducto))
                .ifPresent(duplicado -> {
                    throw new ReglaNegocioException(
                            "Ya existe otro producto con el código de barras '" + codigoBarras + "'");
                });

        if (!Objects.equals(entidad.getEsPerecedero(), solicitud.esPerecedero())
                && loteProductoRepository.existsByProductoId(idProducto)) {
            throw new ReglaNegocioException(
                    "No se puede cambiar el indicador perecedero de un producto que ya tiene lotes registrados");
        }

        UmbralesResueltos umbrales = resolverYValidarUmbrales(
                solicitud.esPerecedero(),
                solicitud.diasAlertaPreventiva(),
                solicitud.diasAdvertenciaUrgencia()
        );

        Map<String, Object> anterior = snapshot(entidad);
        BigDecimal precioCompraPrevio = entidad.getPrecioCompraUltimo();
        BigDecimal precioVentaPrevio = entidad.getPrecioVentaSugerido();
        Integer preventivaPrevia = entidad.getDiasAlertaPreventiva();
        Integer urgenciaPrevia = entidad.getDiasAdvertenciaUrgencia();

        BigDecimal nuevoPrecioCompra = solicitud.precioCompraUltimo().setScale(2, RoundingMode.HALF_UP);
        BigDecimal nuevoPrecioVenta = solicitud.precioVentaSugerido().setScale(2, RoundingMode.HALF_UP);

        entidad.setCodigoBarras(codigoBarras);
        entidad.setNombre(solicitud.nombre().trim());
        entidad.setDescripcion(normalizarOpcional(solicitud.descripcion()));
        entidad.setPrecioCompraUltimo(nuevoPrecioCompra);
        entidad.setPrecioVentaSugerido(nuevoPrecioVenta);
        if (solicitud.stockMinimo() != null) {
            entidad.setStockMinimo(solicitud.stockMinimo());
        }
        entidad.setEsPerecedero(solicitud.esPerecedero());
        entidad.setDiasAlertaPreventiva(umbrales.diasPreventiva());
        entidad.setDiasAdvertenciaUrgencia(umbrales.diasUrgencia());
        entidad.setCategoria(categoria);
        entidad.setMarca(marca);

        Producto guardado = productoRepository.saveAndFlush(entidad);
        ProductoResponseDto respuesta = aDto(guardado);

        boolean cambioPrecio = precioCompraPrevio.compareTo(nuevoPrecioCompra) != 0
                || precioVentaPrevio.compareTo(nuevoPrecioVenta) != 0;
        String accion = cambioPrecio ? "ACTUALIZAR_PRECIO_PRODUCTO" : "ACTUALIZAR_PRODUCTO";

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                accion,
                ENTIDAD,
                String.valueOf(guardado.getId()),
                anterior,
                snapshot(guardado),
                usuario.getId(),
                null
        ));

        boolean cambiaronUmbrales = !Objects.equals(preventivaPrevia, umbrales.diasPreventiva())
                || !Objects.equals(urgenciaPrevia, umbrales.diasUrgencia());
        if (Boolean.TRUE.equals(guardado.getEsPerecedero()) && cambiaronUmbrales) {
            semaforoCaducidadService.sincronizarLotesPorProductos(List.of(guardado.getId()));
        }

        log.info("Producto actualizado: id={}, accion={}, codigoBarras='{}'",
                guardado.getId(), accion, guardado.getCodigoBarras());
        return respuesta;
    }

    @Override
    @Transactional
    public ProductoResponseDto actualizarImagen(Integer idProducto, MultipartFile archivo, Integer idUsuario) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(idUsuario, "operador");
        Producto entidad = productoRepository.findById(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        Map<String, Object> anterior = snapshot(entidad);
        String llaveAnterior = entidad.getImagenObjectKey();

        String nuevaLlave = multimediaStorageService.subirObjetoImagen(archivo, "productos");
        entidad.setImagenObjectKey(nuevaLlave);
        Producto guardado = productoRepository.saveAndFlush(entidad);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "ACTUALIZAR_IMAGEN_PRODUCTO",
                ENTIDAD,
                String.valueOf(guardado.getId()),
                anterior,
                snapshot(guardado),
                usuario.getId(),
                null
        ));

        if (llaveAnterior != null && !llaveAnterior.equals(nuevaLlave)) {
            multimediaStorageService.eliminarObjetoSilencioso(llaveAnterior);
        }

        log.info("Imagen de producto actualizada: id={}, objectKey='{}'", guardado.getId(), nuevaLlave);
        return aDto(guardado);
    }

    @Override
    @Transactional
    public ProductoResponseDto eliminarImagen(Integer idProducto, Integer idUsuario) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(idUsuario, "operador");
        Producto entidad = productoRepository.findById(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        String llaveAnterior = entidad.getImagenObjectKey();
        if (llaveAnterior == null || llaveAnterior.isBlank()) {
            return aDto(entidad);
        }

        Map<String, Object> anterior = snapshot(entidad);
        entidad.setImagenObjectKey(null);
        Producto guardado = productoRepository.saveAndFlush(entidad);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "ELIMINAR_IMAGEN_PRODUCTO",
                ENTIDAD,
                String.valueOf(guardado.getId()),
                anterior,
                snapshot(guardado),
                usuario.getId(),
                null
        ));

        multimediaStorageService.eliminarObjetoSilencioso(llaveAnterior);
        log.info("Imagen de producto eliminada: id={}", guardado.getId());
        return aDto(guardado);
    }

    @Override
    @Transactional
    public void eliminar(Integer idProducto, Integer idUsuario) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(idUsuario, "operador");
        Producto entidad = productoRepository.findById(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        if (!Boolean.TRUE.equals(entidad.getActivo())) {
            return;
        }

        Map<String, Object> anterior = snapshot(entidad);
        entidad.setActivo(Boolean.FALSE);
        Producto guardado = productoRepository.saveAndFlush(entidad);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "BAJA_LOGICA_PRODUCTO",
                ENTIDAD,
                String.valueOf(guardado.getId()),
                anterior,
                snapshot(guardado),
                usuario.getId(),
                null
        ));

        log.info("Producto dado de baja lógica: id={}, codigoBarras='{}'",
                guardado.getId(), guardado.getCodigoBarras());
    }

    private Categoria validarCategoriaActiva(Integer idCategoria) {
        Categoria categoria = categoriaRepository.findById(idCategoria)
                .orElseThrow(() -> new RecursoNoEncontradoException("Categoría", idCategoria));
        if (!Boolean.TRUE.equals(categoria.getActivo())) {
            throw new ReglaNegocioException("La categoría '" + categoria.getNombre() + "' está inactiva");
        }
        return categoria;
    }

    private Marca validarMarcaActiva(Integer idMarca) {
        Marca marca = marcaRepository.findById(idMarca)
                .orElseThrow(() -> new RecursoNoEncontradoException("Marca", idMarca));
        if (!Boolean.TRUE.equals(marca.getActivo())) {
            throw new ReglaNegocioException("La marca '" + marca.getNombre() + "' está inactiva");
        }
        return marca;
    }

    private UmbralesResueltos resolverYValidarUmbrales(
            boolean esPerecedero,
            Integer diasPreventivaSolicitud,
            Integer diasUrgenciaSolicitud) {
        if (!esPerecedero) {
            return new UmbralesResueltos(0, 0);
        }
        int preventiva = diasPreventivaSolicitud != null
                ? diasPreventivaSolicitud
                : configuracionSistemaService.obtenerEntero(CLAVE_DIAS_PREVENTIVA, DEFAULT_DIAS_PREVENTIVA);
        int urgencia = diasUrgenciaSolicitud != null
                ? diasUrgenciaSolicitud
                : configuracionSistemaService.obtenerEntero(CLAVE_DIAS_URGENCIA, DEFAULT_DIAS_URGENCIA);

        if (urgencia < 1) {
            throw new ReglaNegocioException(
                    "Los días de advertencia de urgencia para un producto perecedero deben ser al menos 1");
        }
        if (preventiva <= urgencia) {
            throw new ReglaNegocioException(
                    "Los días de alerta preventiva (" + preventiva
                            + ") deben ser estrictamente mayores que los días de advertencia de urgencia (" + urgencia + ")");
        }
        return new UmbralesResueltos(preventiva, urgencia);
    }

    private ProductoResponseDto aDto(Producto p) {
        Categoria c = p.getCategoria();
        Marca m = p.getMarca();
        return new ProductoResponseDto(
                p.getId(),
                p.getCodigoBarras(),
                p.getNombre(),
                p.getDescripcion(),
                p.getPrecioCompraUltimo(),
                p.getPrecioVentaSugerido(),
                p.getStockTotal(),
                p.getStockMinimo(),
                p.getEsPerecedero(),
                p.getDiasAlertaPreventiva(),
                p.getDiasAdvertenciaUrgencia(),
                p.getActivo(),
                c.getId(),
                c.getNombre(),
                m.getId(),
                m.getNombre(),
                multimediaStorageService.resolverUrlImagen(p.getImagenObjectKey())
        );
    }

    private static Map<String, Object> snapshot(Producto p) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        mapa.put("codigo_barras", p.getCodigoBarras());
        mapa.put("nombre", p.getNombre());
        mapa.put("precio_compra_ultimo", p.getPrecioCompraUltimo());
        mapa.put("precio_venta_sugerido", p.getPrecioVentaSugerido());
        mapa.put("stock_minimo", p.getStockMinimo());
        mapa.put("es_perecedero", p.getEsPerecedero());
        mapa.put("dias_alerta_preventiva", p.getDiasAlertaPreventiva());
        mapa.put("dias_advertencia_urgencia", p.getDiasAdvertenciaUrgencia());
        mapa.put("imagen_object_key", p.getImagenObjectKey());
        mapa.put("id_categoria", p.getCategoria().getId());
        mapa.put("id_marca", p.getMarca().getId());
        mapa.put("activo", p.getActivo());
        return mapa;
    }

    private static String normalizarOpcional(String texto) {
        return texto == null ? "" : texto.trim();
    }

    private record UmbralesResueltos(int diasPreventiva, int diasUrgencia) {
    }
}
