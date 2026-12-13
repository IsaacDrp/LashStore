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
import mx.unam.dgtic.lashstore.repository.ventas.VentaDirectaJdbcRepository;
import mx.unam.dgtic.lashstore.repository.ventas.VentaDirectaJdbcRepository.CajaSesionBloqueada;
import mx.unam.dgtic.lashstore.repository.ventas.VentaDirectaJdbcRepository.LoteBloqueado;
import mx.unam.dgtic.lashstore.repository.ventas.VentaDirectaJdbcRepository.MetodoPagoInfo;
import mx.unam.dgtic.lashstore.repository.ventas.VentaDirectaJdbcRepository.NuevaVentaCommand;
import mx.unam.dgtic.lashstore.repository.ventas.VentaDirectaJdbcRepository.NuevoDetalleVentaCommand;
import mx.unam.dgtic.lashstore.repository.ventas.VentaDirectaJdbcRepository.ProductoBloqueado;
import mx.unam.dgtic.lashstore.repository.ventas.VentaDirectaJdbcRepository.UsuarioEstado;
import mx.unam.dgtic.lashstore.repository.ventas.VentaDirectaJdbcRepository.VentaCabeceraRow;
import mx.unam.dgtic.lashstore.service.inventario.SemaforoCaducidadService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
 * Implementación transaccional del flujo de venta directa en mostrador (RF-13, BR-07, BR-08, BR-09, ADR-007),
 * delegando el acceso SQL al repositorio {@link VentaDirectaJdbcRepository}.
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

    private final VentaDirectaJdbcRepository ventaJdbcRepository;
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
        List<LoteBloqueado> lotesCandidatos = ventaJdbcRepository.bloquearLotesCandidatosVendibles(idsProductos, hoy);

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

        Integer idVenta = ventaJdbcRepository.insertarVenta(new NuevaVentaCommand(
                folio,
                CANAL_VENTA_MOSTRADOR_ID,
                ESTADO_VENTA_PAGADO_ID,
                metodoPago.idMetodoPago(),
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
                cajaSesion.idCajaSesion()
        ));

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

        Optional<VentaCabeceraRow> cabeceraOpt = ventaJdbcRepository.buscarCabeceraPorFolio(folioNormalizado);
        if (cabeceraOpt.isEmpty()) {
            return Optional.empty();
        }

        VentaCabeceraRow cabecera = cabeceraOpt.get();
        List<DetalleVentaResponseDto> detalles = ventaJdbcRepository.listarDetallesPorVenta(cabecera.idVenta());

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
        UsuarioEstado cajero = ventaJdbcRepository.buscarEstadoUsuario(idCajero)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario cajero", idCajero));

        if (!cajero.activo()) {
            throw new ReglaNegocioException("El usuario cajero está inactivo");
        }
    }

    private MetodoPagoInfo validarMetodoPago(String codigoRaw, String referenciaPago) {
        String codigoNormalizado = codigoRaw.trim().toUpperCase(Locale.ROOT);
        MetodoPagoInfo metodoPago = ventaJdbcRepository.buscarMetodoPagoPorCodigo(codigoNormalizado)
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
        CajaSesionBloqueada cajaSesion = ventaJdbcRepository.bloquearSesionCajaAbierta(idCajero)
                .orElse(null);

        if (cajaSesion == null || !Integer.valueOf(ESTADO_CAJA_ABIERTA).equals(cajaSesion.idEstadoCaja())) {
            throw new CajaSinSesionAbiertaException("El cajero " + idCajero + " no tiene una sesión de caja abierta");
        }
        return cajaSesion;
    }

    private Map<Integer, ProductoBloqueado> bloquearProductos(List<Integer> idsProductos) {
        List<ProductoBloqueado> productos = ventaJdbcRepository.bloquearProductosPorIds(idsProductos);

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
            ventaJdbcRepository.descontarStockLote(linea.idLoteProducto(), linea.cantidad());
        }

        for (Map.Entry<Integer, Integer> entrada : cantidadesPorProducto.entrySet()) {
            ventaJdbcRepository.descontarStockTotalProducto(entrada.getKey(), entrada.getValue());
        }
    }

    private List<DetalleVentaResponseDto> insertarDetalles(Integer idVenta, List<LineaPlanificada> lineasPlanificadas) {
        List<DetalleVentaResponseDto> detalles = new ArrayList<>(lineasPlanificadas.size());
        for (LineaPlanificada linea : lineasPlanificadas) {
            Integer idDetalleVenta = ventaJdbcRepository.insertarDetalleVenta(new NuevoDetalleVentaCommand(
                    idVenta,
                    linea.idProducto(),
                    linea.idLoteProducto(),
                    linea.cantidad(),
                    linea.precioVentaUnitario(),
                    linea.descuentoUnitario(),
                    linea.costoCompraUnitario(),
                    linea.subtotalLinea()
            ));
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

        ventaJdbcRepository.actualizarAcumuladosCajaSesion(
                idCajaSesion,
                incrementoEfectivo,
                incrementoTransferencia,
                incrementoTarjeta,
                totalVenta,
                gananciaNetaVenta
        );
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
}
