package mx.unam.dgtic.lashstore.service.inventario;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.dto.inventario.DescuentoUrgenciaRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.LoteAdministracionResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.RecepcionLoteRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraRegistroCommand;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.service.soporte.BitacoraAuditoriaService;
import mx.unam.dgtic.lashstore.service.soporte.ConfiguracionSistemaService;
import mx.unam.dgtic.lashstore.service.soporte.ValidadorUsuarioOperativo;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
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
 * Implementación JDBC + JPA transaccional para recepción directa de lotes y descuentos de urgencia
 * bajo el protocolo único de bloqueo pesimista {@code ADR-007} ({@code producto -> lote_producto}).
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

    private final JdbcClient jdbcClient;
    private final EntityManager entityManager;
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
        ProductoBloqueado producto = jdbcClient.sql("""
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
                .optional()
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        if (!producto.activo()) {
            throw new ReglaNegocioException(
                    "No se pueden recibir lotes para el producto inactivo '" + producto.nombre() + "'");
        }

        String codigoLote = solicitud.codigoLote().trim();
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
        if (duplicados != null && duplicados > 0) {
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
                .param("descuento", CERO)
                .param("idEstadoAlerta", idEstadoAlerta)
                .param("idProducto", idProducto)
                .update(keyHolder, "id_lote_producto");

        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("No se pudo obtener la clave generada para lote_producto");
        }
        int idLote = key.intValue();
        int nuevoStockTotal = producto.stockTotal() + stockInicial;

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

        entityManager.clear();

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

        return consultarLotePorIdInterno(idLote, hoy)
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
        Boolean esPerecedero = jdbcClient.sql("SELECT es_perecedero FROM producto WHERE id_producto = :idProducto")
                .param("idProducto", idProducto)
                .query(Boolean.class)
                .optional()
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", idProducto));

        String estadoFiltro = normalizarFiltroEstado(estadoAlerta);

        // Lazy Evaluation previa para clasificar lotes que hayan cambiado de umbral o vencido hoy
        semaforoCaducidadService.sincronizarLotesPorProductos(List.of(idProducto));

        LocalDate hoy = LocalDate.now(clock);
        List<LoteAdministracionResponseDto> lotes = jdbcClient.sql("""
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
        Optional<Integer> idProductoOpt = jdbcClient.sql(
                "SELECT id_producto FROM lote_producto WHERE id_lote_producto = :idLote")
                .param("idLote", idLoteProducto)
                .query(Integer.class)
                .optional();
        if (idProductoOpt.isEmpty()) {
            return Optional.empty();
        }
        semaforoCaducidadService.sincronizarLotesPorProductos(List.of(idProductoOpt.get()));
        return consultarLotePorIdInterno(idLoteProducto, LocalDate.now(clock));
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

        Integer idProducto = jdbcClient.sql(
                "SELECT id_producto FROM lote_producto WHERE id_lote_producto = :idLote")
                .param("idLote", idLoteProducto)
                .query(Integer.class)
                .optional()
                .orElseThrow(() -> new RecursoNoEncontradoException("Lote", idLoteProducto));

        // Paso 1 ADR-007: Bloquear producto por PK
        ProductoBloqueado producto = jdbcClient.sql("""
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
                .single();

        // Paso 2 ADR-007: Bloquear lote_producto por PK
        LoteBloqueado lote = jdbcClient.sql("""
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
                jdbcClient.sql("UPDATE lote_producto SET id_estado_alerta = :estado WHERE id_lote_producto = :idLote")
                        .param("estado", estadoVigente)
                        .param("idLote", idLoteProducto)
                        .update();
            }
        }

        if (estadoVigente != SemaforoCaducidadService.ESTADO_URGENCIA) {
            throw new ReglaNegocioException(
                    "Solo se permite asignar o modificar descuento de liquidación en lotes en estado URGENCIA (BR-06)");
        }

        BigDecimal nuevoPorcentaje = solicitud.porcentajeDescuento().setScale(2, RoundingMode.HALF_UP);
        Integer nuevoAutorizador = nuevoPorcentaje.compareTo(BigDecimal.ZERO) > 0 ? usuario.getId() : null;

        jdbcClient.sql("""
                UPDATE lote_producto
                SET porcentaje_descuento_urgencia = :porcentaje,
                    id_usuario_autoriza_descuento = :idAutorizador
                WHERE id_lote_producto = :idLote
                """)
                .param("porcentaje", nuevoPorcentaje)
                .param("idAutorizador", nuevoAutorizador, Types.INTEGER)
                .param("idLote", idLoteProducto)
                .update();

        entityManager.clear();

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

        return consultarLotePorIdInterno(idLoteProducto, hoy)
                .orElseThrow(() -> new RecursoNoEncontradoException("Lote", idLoteProducto));
    }

    private Optional<LoteAdministracionResponseDto> consultarLotePorIdInterno(Integer idLoteProducto, LocalDate hoy) {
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

    private int resolverUmbral(Integer umbralProducto, String claveGlobal, int respaldoGlobal) {
        if (umbralProducto != null && umbralProducto > 0) {
            return umbralProducto;
        }
        return configuracionSistemaService.obtenerEntero(claveGlobal, respaldoGlobal);
    }

    private static LoteAdministracionResponseDto mapearLoteDto(java.sql.ResultSet rs, LocalDate hoy)
            throws java.sql.SQLException {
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

    private record ProductoBloqueado(
            int idProducto,
            String nombre,
            boolean esPerecedero,
            Integer diasAlertaPreventiva,
            Integer diasAdvertenciaUrgencia,
            int stockTotal,
            BigDecimal precioCompraUltimo,
            boolean activo) {
    }

    private record LoteBloqueado(
            int idLoteProducto,
            String codigoLote,
            LocalDate fechaVencimiento,
            BigDecimal porcentajeDescuentoUrgencia,
            Integer idUsuarioAutorizaDescuento,
            int idEstadoAlerta,
            boolean activo) {
    }
}
