package mx.unam.dgtic.lashstore.service.inventario;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.dto.inventario.DescuentoUrgenciaRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.LoteAdministracionResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.RecepcionLoteRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraRegistroCommand;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.repository.inventario.LoteProductoJdbcRepository;
import mx.unam.dgtic.lashstore.repository.inventario.LoteProductoJdbcRepository.LoteBajaBloqueado;
import mx.unam.dgtic.lashstore.repository.inventario.LoteProductoJdbcRepository.LoteBloqueado;
import mx.unam.dgtic.lashstore.repository.inventario.LoteProductoJdbcRepository.ProductoBloqueado;
import mx.unam.dgtic.lashstore.service.soporte.BitacoraAuditoriaService;
import mx.unam.dgtic.lashstore.service.soporte.ConfiguracionSistemaService;
import mx.unam.dgtic.lashstore.service.soporte.ValidadorUsuarioOperativo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Implementación transaccional para recepción directa de lotes, descuentos de urgencia y baja lógica
 * delegando el acceso SQL al repositorio {@link LoteProductoJdbcRepository} bajo {@code ADR-007}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoteProductoServiceImpl implements LoteProductoService {

    private static final String MODULO_INVENTARIO = "INVENTARIO";
    private static final String ENTIDAD_LOTE = "lote_producto";
    private static final String CLAVE_DIAS_PREVENTIVA = "DIAS_ALERTA_PREVENTIVA";
    private static final String CLAVE_DIAS_URGENCIA = "DIAS_ADVERTENCIA_URGENCIA";
    private static final int DEFAULT_DIAS_PREVENTIVA = 60;
    private static final int DEFAULT_DIAS_URGENCIA = 30;
    private static final BigDecimal CERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final Set<String> ESTADOS_VALIDOS = Set.of("NORMAL", "PREVENTIVA", "URGENCIA", "RETIRO");

    private static final Comparator<LoteAdministracionResponseDto> COMPARADOR_FEFO = Comparator
            .comparing(LoteAdministracionResponseDto::fechaVencimiento, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(LoteAdministracionResponseDto::idLoteProducto);

    private static final Comparator<LoteAdministracionResponseDto> COMPARADOR_FIFO = Comparator
            .comparing(LoteAdministracionResponseDto::fechaIngreso, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(LoteAdministracionResponseDto::idLoteProducto);

    private final LoteProductoJdbcRepository loteJdbcRepository;
    private final SemaforoCaducidadService semaforoCaducidadService;
    private final ConfiguracionSistemaService configuracionSistemaService;
    private final ValidadorUsuarioOperativo validadorUsuarioOperativo;
    private final BitacoraAuditoriaService bitacoraAuditoriaService;
    private final Clock clock;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LoteAdministracionResponseDto recibirLote(Integer idProducto, RecepcionLoteRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "operador");
        if (idProducto == null) {
            throw new IllegalArgumentException("El identificador del producto es obligatorio");
        }

        // Paso 1 ADR-007: Bloquear fila de producto por PK antes de insertar lote y actualizar stock_total
        ProductoBloqueado producto = loteJdbcRepository.bloquearProductoPorId(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        if (!producto.activo()) {
            throw new ReglaNegocioException(
                    "No se pueden recibir lotes para el producto inactivo '" + producto.nombre() + "'");
        }

        String codigoLote = solicitud.codigoLote().trim();
        if (loteJdbcRepository.existeCodigoLoteDuplicado(idProducto, codigoLote)) {
            throw new ReglaNegocioException(
                    "Ya existe el lote '" + codigoLote + "' registrado para el producto " + idProducto);
        }

        LocalDate hoy = LocalDate.now(clock);
        LocalDate fechaVencimiento = solicitud.fechaVencimiento();
        if (producto.esPerecedero()) {
            if (fechaVencimiento == null) {
                throw new ReglaNegocioException(
                        "Los productos perecederos exigen fecha de vencimiento obligatoria (BR-04)");
            }
            if (!fechaVencimiento.isAfter(hoy)) {
                throw new ReglaNegocioException(
                        "Operación rechazada (BR-05): No se permite ingresar un lote caducado o con vencimiento hoy");
            }
        } else if (fechaVencimiento != null) {
            throw new ReglaNegocioException(
                    "Los productos no perecederos no deben capturar fecha de vencimiento (BR-04)");
        }

        int preventivaEfectiva = resolverUmbral(producto.diasAlertaPreventiva(), CLAVE_DIAS_PREVENTIVA, DEFAULT_DIAS_PREVENTIVA);
        int urgenciaEfectiva = resolverUmbral(producto.diasAdvertenciaUrgencia(), CLAVE_DIAS_URGENCIA, DEFAULT_DIAS_URGENCIA);
        int idEstadoAlerta = semaforoCaducidadService.calcularIdEstadoAlerta(
                producto.esPerecedero(),
                fechaVencimiento,
                hoy,
                preventivaEfectiva,
                urgenciaEfectiva
        );

        LocalDateTime fechaIngreso = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        BigDecimal costoUnitario = solicitud.costoCompraUnitario().setScale(2, RoundingMode.HALF_UP);
        int stockInicial = solicitud.stockInicial();

        int idLote = loteJdbcRepository.insertarLote(
                idProducto,
                codigoLote,
                fechaIngreso,
                fechaVencimiento,
                stockInicial,
                costoUnitario,
                CERO,
                idEstadoAlerta
        );
        int nuevoStockTotal = producto.stockTotal() + stockInicial;
        loteJdbcRepository.actualizarStockYCostoProducto(idProducto, nuevoStockTotal, costoUnitario);
        loteJdbcRepository.limpiarContextoPersistencia();

        Map<String, Object> valorAnterior = new LinkedHashMap<>();
        valorAnterior.put("id_producto", idProducto);
        valorAnterior.put("stock_total", producto.stockTotal());
        valorAnterior.put("precio_compra_ultimo", producto.precioCompraUltimo());

        Map<String, Object> valorNuevo = new LinkedHashMap<>();
        valorNuevo.put("id_lote_producto", idLote);
        valorNuevo.put("codigo_lote", codigoLote);
        valorNuevo.put("stock_inicial", stockInicial);
        valorNuevo.put("costo_compra_unitario", costoUnitario);
        valorNuevo.put("fecha_vencimiento", fechaVencimiento != null ? fechaVencimiento.toString() : null);
        valorNuevo.put("estado_alerta", semaforoCaducidadService.obtenerCodigoPorId(idEstadoAlerta));
        valorNuevo.put("stock_total", nuevoStockTotal);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "RECEPCION_LOTE",
                ENTIDAD_LOTE,
                String.valueOf(idLote),
                valorAnterior,
                valorNuevo,
                usuario.getId(),
                null
        ));

        log.info("Lote recibido: idLote={}, codigoLote='{}', producto={}, stockInicial={}, estadoAlerta={}",
                idLote, codigoLote, idProducto, stockInicial, semaforoCaducidadService.obtenerCodigoPorId(idEstadoAlerta));

        return loteJdbcRepository.buscarLoteAdministracionPorId(idLote, hoy)
                .orElseThrow(() -> new IllegalStateException("El lote recién creado no pudo consultarse: " + idLote));
    }

    @Override
    @Transactional
    public List<LoteAdministracionResponseDto> listarLotesPorProducto(
            Integer idProducto,
            String estadoAlerta,
            boolean incluirAgotados,
            boolean soloActivos) {
        if (idProducto == null) {
            throw new IllegalArgumentException("El identificador del producto es obligatorio");
        }
        Boolean esPerecedero = loteJdbcRepository.buscarEsPerecederoProducto(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        String estadoFiltro = normalizarFiltroEstado(estadoAlerta);

        // Lazy Evaluation previa para clasificar lotes que hayan cambiado de umbral o vencido hoy
        semaforoCaducidadService.sincronizarLotesPorProductos(List.of(idProducto));

        LocalDate hoy = LocalDate.now(clock);
        List<LoteAdministracionResponseDto> lotes = loteJdbcRepository.listarLotesPorProducto(
                idProducto, estadoFiltro, incluirAgotados, soloActivos, hoy);

        Comparator<LoteAdministracionResponseDto> comparador = Boolean.TRUE.equals(esPerecedero)
                ? COMPARADOR_FEFO
                : COMPARADOR_FIFO;
        return lotes.stream().sorted(comparador).toList();
    }

    @Override
    @Transactional
    public Optional<LoteAdministracionResponseDto> buscarLotePorId(Integer idLoteProducto) {
        if (idLoteProducto == null) {
            return Optional.empty();
        }
        Optional<Integer> idProductoOpt = loteJdbcRepository.buscarIdProductoPorLote(idLoteProducto);
        if (idProductoOpt.isEmpty()) {
            return Optional.empty();
        }
        semaforoCaducidadService.sincronizarLotesPorProductos(List.of(idProductoOpt.get()));
        return loteJdbcRepository.buscarLoteAdministracionPorId(idLoteProducto, LocalDate.now(clock));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LoteAdministracionResponseDto configurarDescuentoUrgencia(
            Integer idLoteProducto,
            DescuentoUrgenciaRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "autorizador");
        if (idLoteProducto == null) {
            throw new IllegalArgumentException("El identificador del lote es obligatorio");
        }

        Integer idProducto = loteJdbcRepository.buscarIdProductoPorLote(idLoteProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Lote", idLoteProducto));

        // Paso 1 ADR-007: Bloquear producto por PK
        ProductoBloqueado producto = loteJdbcRepository.bloquearProductoPorId(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        // Paso 2 ADR-007: Bloquear lote_producto por PK
        LoteBloqueado lote = loteJdbcRepository.bloquearLoteParaDescuento(idLoteProducto);

        if (!lote.activo()) {
            throw new ReglaNegocioException("No se puede configurar descuento sobre un lote inactivo");
        }

        LocalDate hoy = LocalDate.now(clock);
        int estadoVigente = lote.idEstadoAlerta();
        if (producto.esPerecedero() && estadoVigente != SemaforoCaducidadService.ESTADO_RETIRO) {
            int preventivaEfectiva = resolverUmbral(
                    producto.diasAlertaPreventiva(), CLAVE_DIAS_PREVENTIVA, DEFAULT_DIAS_PREVENTIVA);
            int urgenciaEfectiva = resolverUmbral(
                    producto.diasAdvertenciaUrgencia(), CLAVE_DIAS_URGENCIA, DEFAULT_DIAS_URGENCIA);
            estadoVigente = semaforoCaducidadService.calcularIdEstadoAlerta(
                    true,
                    lote.fechaVencimiento(),
                    hoy,
                    preventivaEfectiva,
                    urgenciaEfectiva
            );
            if (estadoVigente != lote.idEstadoAlerta()) {
                loteJdbcRepository.actualizarEstadoAlertaLote(idLoteProducto, estadoVigente);
            }
        }

        if (estadoVigente != SemaforoCaducidadService.ESTADO_URGENCIA) {
            throw new ReglaNegocioException(
                    "Solo se permite asignar o modificar descuento de liquidación en lotes en estado URGENCIA (BR-06)");
        }

        BigDecimal nuevoPorcentaje = solicitud.porcentajeDescuento().setScale(2, RoundingMode.HALF_UP);
        Integer nuevoAutorizador = nuevoPorcentaje.compareTo(BigDecimal.ZERO) > 0 ? usuario.getId() : null;

        loteJdbcRepository.actualizarDescuentoUrgencia(idLoteProducto, nuevoPorcentaje, nuevoAutorizador);
        loteJdbcRepository.limpiarContextoPersistencia();

        Map<String, Object> valorAnterior = new LinkedHashMap<>();
        valorAnterior.put("porcentaje_descuento_urgencia", lote.porcentajeDescuentoUrgencia());
        valorAnterior.put("id_usuario_autoriza_descuento", lote.idUsuarioAutorizaDescuento());

        Map<String, Object> valorNuevo = new LinkedHashMap<>();
        valorNuevo.put("codigo_lote", lote.codigoLote());
        valorNuevo.put("porcentaje_descuento_urgencia", nuevoPorcentaje);
        valorNuevo.put("id_usuario_autoriza_descuento", nuevoAutorizador);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "AUTORIZACION_DESCUENTO_URGENCIA",
                ENTIDAD_LOTE,
                String.valueOf(idLoteProducto),
                valorAnterior,
                valorNuevo,
                usuario.getId(),
                usuario.getId()
        ));

        log.info("Descuento de urgencia actualizado: lote={} ('{}'), porcentaje={}%, autorizador={}",
                idLoteProducto, lote.codigoLote(), nuevoPorcentaje, usuario.getId());

        return loteJdbcRepository.buscarLoteAdministracionPorId(idLoteProducto, hoy)
                .orElseThrow(() -> new RecursoNoEncontradoException("Lote", idLoteProducto));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void eliminarLote(Integer idLoteProducto, Integer idUsuario) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(idUsuario, "operador");
        if (idLoteProducto == null) {
            throw new IllegalArgumentException("El identificador del lote es obligatorio");
        }

        Integer idProducto = loteJdbcRepository.buscarIdProductoPorLote(idLoteProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Lote", idLoteProducto));

        // Paso 1 ADR-007: Bloquear fila de producto por PK antes de tocar el lote
        ProductoBloqueado producto = loteJdbcRepository.bloquearProductoPorId(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        // Paso 2 ADR-007: Bloquear fila de lote_producto por PK
        LoteBajaBloqueado lote = loteJdbcRepository.bloquearLoteParaBaja(idLoteProducto);

        if (!lote.activo()) {
            return;
        }

        int stockPrevioLote = lote.stockActual();
        int nuevoStockTotal = Math.max(0, producto.stockTotal() - stockPrevioLote);

        loteJdbcRepository.marcarLoteInactivoSinStock(idLoteProducto);
        if (stockPrevioLote > 0) {
            loteJdbcRepository.actualizarStockTotalProducto(idProducto, nuevoStockTotal);
        }
        loteJdbcRepository.limpiarContextoPersistencia();

        Map<String, Object> valorAnterior = new LinkedHashMap<>();
        valorAnterior.put("codigo_lote", lote.codigoLote());
        valorAnterior.put("activo", Boolean.TRUE);
        valorAnterior.put("stock_actual", stockPrevioLote);
        valorAnterior.put("stock_total_producto", producto.stockTotal());

        Map<String, Object> valorNuevo = new LinkedHashMap<>();
        valorNuevo.put("codigo_lote", lote.codigoLote());
        valorNuevo.put("activo", Boolean.FALSE);
        valorNuevo.put("stock_actual", 0);
        valorNuevo.put("stock_total_producto", nuevoStockTotal);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "BAJA_LOGICA_LOTE",
                ENTIDAD_LOTE,
                String.valueOf(idLoteProducto),
                valorAnterior,
                valorNuevo,
                usuario.getId(),
                null
        ));

        log.info("Lote dado de baja lógica: id={}, codigo='{}', stockDescontado={}, stockTotalProducto={}",
                idLoteProducto, lote.codigoLote(), stockPrevioLote, nuevoStockTotal);
    }

    private int resolverUmbral(Integer umbralProducto, String claveGlobal, int respaldoGlobal) {
        if (umbralProducto != null && umbralProducto > 0) {
            return umbralProducto;
        }
        return configuracionSistemaService.obtenerEntero(claveGlobal, respaldoGlobal);
    }

    private static String normalizarFiltroEstado(String estadoAlerta) {
        if (estadoAlerta == null || estadoAlerta.isBlank()) {
            return null;
        }
        String normalizado = estadoAlerta.trim().toUpperCase(Locale.ROOT);
        if (!ESTADOS_VALIDOS.contains(normalizado)) {
            throw new IllegalArgumentException(
                    "Estado de alerta inválido '" + estadoAlerta + "'; valores permitidos: NORMAL, PREVENTIVA, URGENCIA, RETIRO");
        }
        return normalizado;
    }
}
