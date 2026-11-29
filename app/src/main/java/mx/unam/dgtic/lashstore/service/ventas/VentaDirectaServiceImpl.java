package mx.unam.dgtic.lashstore.service.ventas;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.dto.ventas.DetalleVentaResponseDto;
import mx.unam.dgtic.lashstore.dto.ventas.LineaVentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaResponseDto;
import mx.unam.dgtic.lashstore.exception.CajaSinSesionAbiertaException;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.exception.StockVendibleInsuficienteException;
import mx.unam.dgtic.lashstore.service.inventario.SemaforoCaducidadService;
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
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implementación JDBC transaccional del flujo de venta directa en mostrador (RF-13, BR-07, BR-08, BR-09, ADR-007).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VentaDirectaServiceImpl implements VentaDirectaService {

    private static final DateTimeFormatter FORMATO_FOLIO = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final int ESTADO_CAJA_ABIERTA = 1;
    private static final int ESTADO_ALERTA_URGENCIA = 3;
    private static final int CANAL_VENTA_MOSTRADOR_ID = 1;
    private static final int ESTADO_VENTA_PAGADO_ID = 2;

    private static final String CODIGO_CANAL_MOSTRADOR = "MOSTRADOR";
    private static final String CODIGO_ESTADO_PAGADO = "PAGADO";
    private static final String METODO_EFECTIVO = "EFECTIVO";
    private static final String METODO_TRANSFERENCIA = "TRANSFERENCIA";
    private static final String METODO_TARJETA_DEBITO = "TARJETA_DEBITO";
    private static final String METODO_TARJETA_CREDITO = "TARJETA_CREDITO";

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal CERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final JdbcClient jdbcClient;
    private final SemaforoCaducidadService semaforoCaducidadService;
    private final Clock clock;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public VentaResponseDto liquidarVentaDirecta(VentaDirectaRequestDto solicitud) {
        if (solicitud == null || solicitud.lineas() == null || solicitud.lineas().isEmpty()) {
            throw new ReglaNegocioException("La venta debe incluir al menos un producto");
        }
        if (solicitud.idCajero() == null) {
            throw new ReglaNegocioException("El identificador del cajero es obligatorio");
        }
        if (solicitud.codigoMetodoPago() == null || solicitud.codigoMetodoPago().isBlank()) {
            throw new ReglaNegocioException("El código del método de pago es obligatorio");
        }

        // 1. Consolidar productos en TreeMap para sumar líneas repetidas y fijar orden ascendente de PK
        Map<Integer, Integer> cantidadesPorProducto = consolidarLineas(solicitud.lineas());
        List<Integer> idsProductos = List.copyOf(cantidadesPorProducto.keySet());

        // 2. Validar cajero activo
        validarCajero(solicitud.idCajero());

        // 3. Validar método de pago y referencia bancaria si aplica
        String referenciaPago = normalizarTextoOpcional(solicitud.referenciaPago());
        MetodoPagoInfo metodoPago = validarMetodoPago(solicitud.codigoMetodoPago(), referenciaPago);

        // 4. Bloquear sesión de caja abierta del cajero (cajero_abierto_uq = id_cajero si ABIERTA)
        CajaSesionBloqueada cajaSesion = bloquearSesionCajaAbierta(solicitud.idCajero());

        // 5. Paso 1 ADR-007: Bloquear producto en orden ascendente de PK y sincronizar semáforo (Lazy Evaluation)
        Map<Integer, ProductoBloqueado> productosPorId = bloquearProductos(idsProductos);
        semaforoCaducidadService.sincronizarLotesPorProductos(idsProductos);

        // 6. Paso 2 ADR-007: Bloquear lotes candidatos vendibles en orden ascendente de PK
        LocalDate hoy = LocalDate.now(clock);
        List<LoteBloqueado> lotesCandidatos = bloquearLotesCandidatos(idsProductos, hoy);

        // 7. Paso 3 ADR-007: Ordenamiento FEFO/FIFO en memoria y partición Split-Batch
        PlanVenta planVenta = planificarSplitBatch(cantidadesPorProducto, productosPorId, lotesCandidatos);

        // 8. Validar pago y calcular cambio
        MontosPago montosPago = calcularMontosPago(metodoPago.codigo(), solicitud.montoRecibido(), planVenta.total());

        // 9. Descuento atómico de existencias en lote_producto y producto (BR-09)
        descontarExistencias(planVenta.lineas(), cantidadesPorProducto);

        // 10. Registrar venta, detalle_venta y acumulados de caja_sesion
        LocalDateTime ahora = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        String folio = generarFolio(ahora);
        String clienteReferencia = solicitud.clienteReferencia() != null
                ? solicitud.clienteReferencia().trim()
                : "";

        Integer idVenta = insertarVenta(
                folio,
                metodoPago.idMetodoPago(),
                clienteReferencia,
                referenciaPago,
                planVenta,
                montosPago,
                ahora,
                solicitud.idCajero(),
                cajaSesion.idCajaSesion()
        );

        List<DetalleVentaResponseDto> detalles = insertarDetalles(idVenta, planVenta.lineas());
        actualizarCajaSesion(cajaSesion.idCajaSesion(), metodoPago.codigo(), planVenta.total(), planVenta.gananciaNeta());

        log.info(
                "Venta directa liquidada: folio={}, idVenta={}, idCajero={}, idCajaSesion={}, metodo={}, total={}",
                folio,
                idVenta,
                solicitud.idCajero(),
                cajaSesion.idCajaSesion(),
                metodoPago.codigo(),
                planVenta.total()
        );

        return new VentaResponseDto(
                idVenta,
                folio,
                CODIGO_CANAL_MOSTRADOR,
                CODIGO_ESTADO_PAGADO,
                metodoPago.codigo(),
                clienteReferencia,
                referenciaPago,
                planVenta.subtotal(),
                CERO,
                planVenta.descuento(),
                planVenta.total(),
                montosPago.montoRecibido(),
                montosPago.cambioDevuelto(),
                ahora,
                solicitud.idCajero(),
                solicitud.idCajero(),
                cajaSesion.idCajaSesion(),
                List.copyOf(detalles)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VentaResponseDto> buscarPorFolio(String folio) {
        if (folio == null || folio.isBlank()) {
            return Optional.empty();
        }
        String folioNormalizado = folio.trim();

        Optional<VentaCabeceraRow> cabeceraOpt = jdbcClient.sql("""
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

        if (cabeceraOpt.isEmpty()) {
            return Optional.empty();
        }

        VentaCabeceraRow cabecera = cabeceraOpt.get();
        List<DetalleVentaResponseDto> detalles = jdbcClient.sql("""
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
                .param("idVenta", cabecera.idVenta())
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

        return Optional.of(new VentaResponseDto(
                cabecera.idVenta(),
                cabecera.folio(),
                cabecera.codigoCanalVenta(),
                cabecera.codigoEstadoVenta(),
                cabecera.codigoMetodoPago(),
                cabecera.clienteReferencia(),
                cabecera.referenciaPago(),
                cabecera.subtotal(),
                cabecera.impuesto(),
                cabecera.descuento(),
                cabecera.total(),
                cabecera.montoRecibido(),
                cabecera.cambioDevuelto(),
                cabecera.fechaPago(),
                cabecera.idAsesor(),
                cabecera.idCajero(),
                cabecera.idCajaSesion(),
                List.copyOf(detalles)
        ));
    }

    private Map<Integer, Integer> consolidarLineas(List<LineaVentaDirectaRequestDto> lineas) {
        Map<Integer, Integer> cantidadesPorProducto = new TreeMap<>();
        for (LineaVentaDirectaRequestDto linea : lineas) {
            if (linea.idProducto() == null) {
                throw new ReglaNegocioException("El identificador del producto es obligatorio");
            }
            if (linea.cantidad() == null || linea.cantidad() <= 0) {
                throw new ReglaNegocioException("La cantidad debe ser mayor que cero");
            }
            cantidadesPorProducto.merge(linea.idProducto(), linea.cantidad(), Math::addExact);
        }
        return cantidadesPorProducto;
    }

    private void validarCajero(Integer idCajero) {
        UsuarioEstado cajero = jdbcClient.sql("""
                SELECT id_usuario, activo
                FROM usuario
                WHERE id_usuario = :idCajero
                """)
                .param("idCajero", idCajero)
                .query((rs, rowNum) -> new UsuarioEstado(
                        rs.getObject("id_usuario", Integer.class),
                        rs.getBoolean("activo")
                ))
                .optional()
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario cajero", idCajero));

        if (!cajero.activo()) {
            throw new ReglaNegocioException("El usuario cajero está inactivo");
        }
    }

    private MetodoPagoInfo validarMetodoPago(String codigoRaw, String referenciaPago) {
        String codigoNormalizado = codigoRaw.trim().toUpperCase(Locale.ROOT);
        MetodoPagoInfo metodoPago = jdbcClient.sql("""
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
                .optional()
                .orElseThrow(() -> new ReglaNegocioException("El método de pago '" + codigoNormalizado + "' no existe"));

        if (!metodoPago.activo()) {
            throw new ReglaNegocioException("El método de pago '" + codigoNormalizado + "' está inactivo");
        }
        if (metodoPago.requiereReferenciaBancaria() && referenciaPago == null) {
            throw new ReglaNegocioException("El método de pago seleccionado exige capturar la referencia bancaria");
        }
        if (!METODO_EFECTIVO.equals(metodoPago.codigo())
                && !METODO_TRANSFERENCIA.equals(metodoPago.codigo())
                && !METODO_TARJETA_DEBITO.equals(metodoPago.codigo())
                && !METODO_TARJETA_CREDITO.equals(metodoPago.codigo())) {
            throw new ReglaNegocioException("Método de pago no soportado para liquidación en caja: " + metodoPago.codigo());
        }
        return metodoPago;
    }

    private CajaSesionBloqueada bloquearSesionCajaAbierta(Integer idCajero) {
        CajaSesionBloqueada cajaSesion = jdbcClient.sql("""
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
                .optional()
                .orElse(null);

        if (cajaSesion == null || !Integer.valueOf(ESTADO_CAJA_ABIERTA).equals(cajaSesion.idEstadoCaja())) {
            throw new CajaSinSesionAbiertaException("El cajero " + idCajero + " no tiene una sesión de caja abierta");
        }
        return cajaSesion;
    }

    private Map<Integer, ProductoBloqueado> bloquearProductos(List<Integer> idsProductos) {
        List<ProductoBloqueado> productos = jdbcClient.sql("""
                SELECT id_producto, nombre, precio_venta_sugerido, es_perecedero, stock_total, activo
                FROM producto
                WHERE id_producto IN (:idsProductos)
                ORDER BY id_producto ASC
                FOR UPDATE
                """)
                .param("idsProductos", idsProductos)
                .query((rs, rowNum) -> new ProductoBloqueado(
                        rs.getObject("id_producto", Integer.class),
                        rs.getString("nombre"),
                        rs.getBigDecimal("precio_venta_sugerido"),
                        rs.getBoolean("es_perecedero"),
                        rs.getInt("stock_total"),
                        rs.getBoolean("activo")
                ))
                .list();

        Map<Integer, ProductoBloqueado> productosPorId = new LinkedHashMap<>();
        for (ProductoBloqueado producto : productos) {
            productosPorId.put(producto.idProducto(), producto);
        }

        for (Integer idProducto : idsProductos) {
            ProductoBloqueado producto = productosPorId.get(idProducto);
            if (producto == null) {
                throw new RecursoNoEncontradoException("Producto", idProducto);
            }
            if (!producto.activo()) {
                throw new ReglaNegocioException("El producto '" + producto.nombre() + "' está inactivo");
            }
        }
        return productosPorId;
    }

    private List<LoteBloqueado> bloquearLotesCandidatos(List<Integer> idsProductos, LocalDate hoy) {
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

    private PlanVenta planificarSplitBatch(
            Map<Integer, Integer> cantidadesPorProducto,
            Map<Integer, ProductoBloqueado> productosPorId,
            List<LoteBloqueado> lotesCandidatos) {

        Map<Integer, List<LoteBloqueado>> lotesPorProducto = lotesCandidatos.stream()
                .collect(Collectors.groupingBy(LoteBloqueado::idProducto));

        List<LineaPlanificada> lineasPlanificadas = new ArrayList<>();
        BigDecimal subtotalVenta = CERO;
        BigDecimal descuentoVenta = CERO;
        BigDecimal totalVenta = CERO;
        BigDecimal gananciaNetaVenta = CERO;

        for (Map.Entry<Integer, Integer> entrada : cantidadesPorProducto.entrySet()) {
            Integer idProducto = entrada.getKey();
            int cantidadSolicitada = entrada.getValue();
            ProductoBloqueado producto = productosPorId.get(idProducto);

            List<LoteBloqueado> lotesProducto = new ArrayList<>(lotesPorProducto.getOrDefault(idProducto, List.of()));
            long disponibleLong = lotesProducto.stream().mapToLong(LoteBloqueado::stockActual).sum();
            if (disponibleLong < cantidadSolicitada) {
                int disponible = (int) Math.min(disponibleLong, Integer.MAX_VALUE);
                throw new StockVendibleInsuficienteException(idProducto, cantidadSolicitada, disponible);
            }

            Comparator<LoteBloqueado> comparador = producto.esPerecedero()
                    ? Comparator.comparing(LoteBloqueado::fechaVencimiento, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(LoteBloqueado::idLoteProducto)
                    : Comparator.comparing(LoteBloqueado::fechaIngreso, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(LoteBloqueado::idLoteProducto);
            lotesProducto.sort(comparador);

            BigDecimal precioBruto = producto.precioVentaSugerido().setScale(2, RoundingMode.HALF_UP);
            int restante = cantidadSolicitada;

            for (LoteBloqueado lote : lotesProducto) {
                if (restante == 0) {
                    break;
                }
                int tomado = Math.min(restante, lote.stockActual());
                BigDecimal porcentaje = lote.porcentajeDescuentoUrgencia();
                BigDecimal descuentoUnitario = (lote.idEstadoAlerta() == ESTADO_ALERTA_URGENCIA
                        && porcentaje != null
                        && porcentaje.compareTo(BigDecimal.ZERO) > 0)
                        ? precioBruto.multiply(porcentaje).divide(CIEN, 2, RoundingMode.HALF_UP)
                        : CERO;
                BigDecimal netoUnitario = precioBruto.subtract(descuentoUnitario).setScale(2, RoundingMode.HALF_UP);
                BigDecimal costoUnitario = lote.costoCompraUnitario().setScale(2, RoundingMode.HALF_UP);
                BigDecimal tomadoBd = BigDecimal.valueOf(tomado);
                BigDecimal subtotalLinea = netoUnitario.multiply(tomadoBd).setScale(2, RoundingMode.HALF_UP);

                subtotalVenta = subtotalVenta.add(precioBruto.multiply(tomadoBd)).setScale(2, RoundingMode.HALF_UP);
                descuentoVenta = descuentoVenta.add(descuentoUnitario.multiply(tomadoBd)).setScale(2, RoundingMode.HALF_UP);
                totalVenta = totalVenta.add(subtotalLinea).setScale(2, RoundingMode.HALF_UP);
                gananciaNetaVenta = gananciaNetaVenta
                        .add(netoUnitario.subtract(costoUnitario).multiply(tomadoBd))
                        .setScale(2, RoundingMode.HALF_UP);

                lineasPlanificadas.add(new LineaPlanificada(
                        idProducto,
                        producto.nombre(),
                        lote.idLoteProducto(),
                        lote.codigoLote(),
                        tomado,
                        precioBruto,
                        descuentoUnitario,
                        costoUnitario,
                        subtotalLinea
                ));
                restante -= tomado;
            }
        }

        return new PlanVenta(lineasPlanificadas, subtotalVenta, descuentoVenta, totalVenta, gananciaNetaVenta);
    }

    private MontosPago calcularMontosPago(String codigoMetodoPago, BigDecimal montoRecibidoSolicitud, BigDecimal totalVenta) {
        if (METODO_EFECTIVO.equals(codigoMetodoPago)) {
            if (montoRecibidoSolicitud == null || montoRecibidoSolicitud.compareTo(totalVenta) < 0) {
                throw new ReglaNegocioException(
                        "El monto recibido en efectivo es insuficiente para cubrir el total de la venta"
                );
            }
            BigDecimal recibido = montoRecibidoSolicitud.setScale(2, RoundingMode.HALF_UP);
            BigDecimal cambio = recibido.subtract(totalVenta).setScale(2, RoundingMode.HALF_UP);
            return new MontosPago(recibido, cambio);
        }
        return new MontosPago(totalVenta, CERO);
    }

    private void descontarExistencias(List<LineaPlanificada> lineasPlanificadas, Map<Integer, Integer> cantidadesPorProducto) {
        for (LineaPlanificada linea : lineasPlanificadas) {
            jdbcClient.sql("""
                    UPDATE lote_producto
                    SET stock_actual = stock_actual - :cantidad
                    WHERE id_lote_producto = :idLote
                    """)
                    .param("cantidad", linea.cantidad())
                    .param("idLote", linea.idLoteProducto())
                    .update();
        }

        for (Map.Entry<Integer, Integer> entrada : cantidadesPorProducto.entrySet()) {
            jdbcClient.sql("""
                    UPDATE producto
                    SET stock_total = stock_total - :cantidadTotal
                    WHERE id_producto = :idProducto
                    """)
                    .param("cantidadTotal", entrada.getValue())
                    .param("idProducto", entrada.getKey())
                    .update();
        }
    }

    private Integer insertarVenta(
            String folio,
            Integer idMetodoPago,
            String clienteReferencia,
            String referenciaPago,
            PlanVenta planVenta,
            MontosPago montosPago,
            LocalDateTime ahora,
            Integer idCajero,
            Integer idCajaSesion) {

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
                .param("folio", folio)
                .param("idCanalVenta", CANAL_VENTA_MOSTRADOR_ID)
                .param("idEstadoVenta", ESTADO_VENTA_PAGADO_ID)
                .param("idMetodoPago", idMetodoPago)
                .param("clienteReferencia", clienteReferencia)
                .param("referenciaPago", referenciaPago, Types.VARCHAR)
                .param("subtotal", planVenta.subtotal())
                .param("impuesto", CERO)
                .param("descuento", planVenta.descuento())
                .param("total", planVenta.total())
                .param("montoRecibido", montosPago.montoRecibido())
                .param("cambioDevuelto", montosPago.cambioDevuelto())
                .param("fechaCreacion", Timestamp.valueOf(ahora))
                .param("fechaPago", Timestamp.valueOf(ahora))
                .param("idAsesor", idCajero)
                .param("idCajero", idCajero)
                .param("idCajaSesion", idCajaSesion)
                .update(keyHolder, "id_venta");

        return extraerClaveGenerada(keyHolder, "venta");
    }

    private List<DetalleVentaResponseDto> insertarDetalles(Integer idVenta, List<LineaPlanificada> lineasPlanificadas) {
        List<DetalleVentaResponseDto> detalles = new ArrayList<>(lineasPlanificadas.size());
        for (LineaPlanificada linea : lineasPlanificadas) {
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
                    .param("cantidad", linea.cantidad())
                    .param("precioVentaUnitario", linea.precioVentaUnitario())
                    .param("descuentoUnitario", linea.descuentoUnitario())
                    .param("costoCompraUnitario", linea.costoCompraUnitario())
                    .param("subtotalLinea", linea.subtotalLinea())
                    .param("idVenta", idVenta)
                    .param("idProducto", linea.idProducto())
                    .param("idLoteProducto", linea.idLoteProducto())
                    .update(keyHolder, "id_detalle_venta");

            Integer idDetalleVenta = extraerClaveGenerada(keyHolder, "detalle_venta");
            detalles.add(new DetalleVentaResponseDto(
                    idDetalleVenta,
                    linea.idProducto(),
                    linea.nombreProducto(),
                    linea.idLoteProducto(),
                    linea.codigoLote(),
                    linea.cantidad(),
                    linea.precioVentaUnitario(),
                    linea.descuentoUnitario(),
                    linea.costoCompraUnitario(),
                    linea.subtotalLinea()
            ));
        }
        return detalles;
    }

    private void actualizarCajaSesion(
            Integer idCajaSesion,
            String codigoMetodoPago,
            BigDecimal totalVenta,
            BigDecimal gananciaNetaVenta) {

        BigDecimal incrementoEfectivo = METODO_EFECTIVO.equals(codigoMetodoPago) ? totalVenta : CERO;
        BigDecimal incrementoTransferencia = METODO_TRANSFERENCIA.equals(codigoMetodoPago) ? totalVenta : CERO;
        BigDecimal incrementoTarjeta = (METODO_TARJETA_DEBITO.equals(codigoMetodoPago)
                || METODO_TARJETA_CREDITO.equals(codigoMetodoPago)) ? totalVenta : CERO;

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
                .param("incrementoIngresosBrutos", totalVenta)
                .param("incrementoGananciaNeta", gananciaNetaVenta)
                .param("idCajaSesion", idCajaSesion)
                .update();
    }

    private static String generarFolio(LocalDateTime ahora) {
        String sufijo = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
        return "VTA-" + ahora.format(FORMATO_FOLIO) + "-" + sufijo;
    }

    private static String normalizarTextoOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }

    private static Integer extraerClaveGenerada(KeyHolder keyHolder, String entidad) {
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("No se pudo obtener la clave generada para " + entidad);
        }
        return key.intValue();
    }

    private record UsuarioEstado(Integer idUsuario, boolean activo) {
    }

    private record MetodoPagoInfo(
            Integer idMetodoPago,
            String codigo,
            boolean requiereReferenciaBancaria,
            boolean activo) {
    }

    private record CajaSesionBloqueada(Integer idCajaSesion, Integer idEstadoCaja) {
    }

    private record ProductoBloqueado(
            Integer idProducto,
            String nombre,
            BigDecimal precioVentaSugerido,
            boolean esPerecedero,
            int stockTotal,
            boolean activo) {
    }

    private record LoteBloqueado(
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

    private record LineaPlanificada(
            Integer idProducto,
            String nombreProducto,
            Integer idLoteProducto,
            String codigoLote,
            int cantidad,
            BigDecimal precioVentaUnitario,
            BigDecimal descuentoUnitario,
            BigDecimal costoCompraUnitario,
            BigDecimal subtotalLinea) {
    }

    private record PlanVenta(
            List<LineaPlanificada> lineas,
            BigDecimal subtotal,
            BigDecimal descuento,
            BigDecimal total,
            BigDecimal gananciaNeta) {
    }

    private record MontosPago(BigDecimal montoRecibido, BigDecimal cambioDevuelto) {
    }

    private record VentaCabeceraRow(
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
}
