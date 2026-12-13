package mx.unam.dgtic.lashstore.service.ventas;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias puras y de frontera/mutación para {@link VentaDirectaServiceImpl}
 * (Split-Batch FEFO/FIFO, descuentos en URGENCIA, pagos, caja y protocolo ADR-007).
 */
@Order(0)
@DisplayName("Unitaria: liquidación de venta directa, Split-Batch FEFO/FIFO y reglas de caja")
class VentaDirectaServiceUnitTest {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");
    private final Clock clockFijo = Clock.fixed(Instant.parse("2026-11-29T18:00:00Z"), ZONA_MEXICO);
    private final LocalDate hoy = LocalDate.now(clockFijo);

    private VentaDirectaJdbcRepository ventaJdbcRepository;
    private SemaforoCaducidadService semaforoCaducidadService;
    private VentaDirectaServiceImpl service;

    @BeforeEach
    void setUp() {
        ventaJdbcRepository = mock(VentaDirectaJdbcRepository.class);
        semaforoCaducidadService = mock(SemaforoCaducidadService.class);
        service = new VentaDirectaServiceImpl(ventaJdbcRepository, semaforoCaducidadService, clockFijo);
    }

    @Test
    @DisplayName("Split-Batch FEFO consolida líneas repetidas, aplica descuento solo en URGENCIA y calcula cambio/ganancia exactos")
    void splitBatchFefoConDescuentoUrgenciaYEfectivo() {
        when(ventaJdbcRepository.buscarEstadoUsuario(1)).thenReturn(Optional.of(new UsuarioEstado(1, true)));
        when(ventaJdbcRepository.buscarMetodoPagoPorCodigo("EFECTIVO"))
                .thenReturn(Optional.of(new MetodoPagoInfo(1, "EFECTIVO", false, true)));
        when(ventaJdbcRepository.bloquearSesionCajaAbierta(1))
                .thenReturn(Optional.of(new CajaSesionBloqueada(10, 1)));

        // Producto 1: $100.00 perecedero. Solicitamos 2 + 3 = 5 unidades en líneas separadas
        ProductoBloqueado prod = new ProductoBloqueado(1, "Adhesivo", new BigDecimal("100.00"), true, 10, true);
        when(ventaJdbcRepository.bloquearProductosPorIds(List.of(1))).thenReturn(List.of(prod));

        // Lote 20 vence antes (URGENCIA 20% desc -> neto $80, costo $50, stock 2)
        // Lote 10 vence después (NORMAL -> neto $100, costo $55, stock 5; aunque tenga porcentaje, NORMAL no aplica descuento)
        LoteBloqueado loteNormal = new LoteBloqueado(
                10, 1, "LOT-NORM", hoy.plusDays(90), LocalDateTime.now(clockFijo),
                5, new BigDecimal("55.00"), new BigDecimal("15.00"), SemaforoCaducidadService.ESTADO_NORMAL);
        LoteBloqueado loteUrgencia = new LoteBloqueado(
                20, 1, "LOT-URG", hoy.plusDays(10), LocalDateTime.now(clockFijo),
                2, new BigDecimal("50.00"), new BigDecimal("20.00"), SemaforoCaducidadService.ESTADO_URGENCIA);

        when(ventaJdbcRepository.bloquearLotesCandidatosVendibles(List.of(1), hoy))
                .thenReturn(List.of(loteNormal, loteUrgencia));
        when(ventaJdbcRepository.insertarVenta(any(NuevaVentaCommand.class))).thenReturn(500);
        when(ventaJdbcRepository.insertarDetalleVenta(any(NuevoDetalleVentaCommand.class))).thenReturn(501, 502);

        VentaDirectaRequestDto req = new VentaDirectaRequestDto(
                1,
                " efectivo ",
                " Cliente VIP ",
                null,
                new BigDecimal("500.00"),
                List.of(
                        new LineaVentaDirectaRequestDto(1, 2),
                        new LineaVentaDirectaRequestDto(1, 3)
                )
        );

        VentaResponseDto resp = service.liquidarVentaDirecta(req);

        // Subtotal = 5 * 100 = 500.00; Descuento = 2 * 20 = 40.00; Total = 460.00; Cambio = 40.00
        // Ganancia neta = 2*(80-50) + 3*(100-55) = 60 + 135 = 195.00
        assertThat(resp.idVenta()).isEqualTo(500);
        assertThat(resp.folio()).startsWith("VTA-20261129120000-");
        assertThat(resp.subtotal()).isEqualByComparingTo("500.00");
        assertThat(resp.descuento()).isEqualByComparingTo("40.00");
        assertThat(resp.total()).isEqualByComparingTo("460.00");
        assertThat(resp.montoRecibido()).isEqualByComparingTo("500.00");
        assertThat(resp.cambioDevuelto()).isEqualByComparingTo("40.00");
        assertThat(resp.detalles()).hasSize(2);
        assertThat(resp.detalles().get(0).codigoLote()).isEqualTo("LOT-URG");
        assertThat(resp.detalles().get(0).cantidad()).isEqualTo(2);
        assertThat(resp.detalles().get(1).codigoLote()).isEqualTo("LOT-NORM");
        assertThat(resp.detalles().get(1).cantidad()).isEqualTo(3);

        // Verificar protocolo ADR-007: caja -> productos -> semáforo -> lotes -> descuentos -> caja acumulados
        InOrder orden = inOrder(ventaJdbcRepository, semaforoCaducidadService);
        orden.verify(ventaJdbcRepository).bloquearSesionCajaAbierta(1);
        orden.verify(ventaJdbcRepository).bloquearProductosPorIds(List.of(1));
        orden.verify(semaforoCaducidadService).sincronizarLotesPorProductos(List.of(1));
        orden.verify(ventaJdbcRepository).bloquearLotesCandidatosVendibles(List.of(1), hoy);
        orden.verify(ventaJdbcRepository).descontarStockLote(20, 2);
        orden.verify(ventaJdbcRepository).descontarStockLote(10, 3);
        orden.verify(ventaJdbcRepository).descontarStockTotalProducto(1, 5);
        orden.verify(ventaJdbcRepository).actualizarAcumuladosCajaSesion(
                eq(10),
                eq(new BigDecimal("460.00")),
                eq(new BigDecimal("0.00")),
                eq(new BigDecimal("0.00")),
                eq(new BigDecimal("460.00")),
                eq(new BigDecimal("195.00"))
        );
    }

    @Test
    @DisplayName("Pago con TARJETA_CREDITO exige referencia, registra monto exacto con cambio 0 y acumula en tarjeta")
    void pagoTarjetaAcumulaEnColumnaTarjetaSinCambio() {
        when(ventaJdbcRepository.buscarEstadoUsuario(1)).thenReturn(Optional.of(new UsuarioEstado(1, true)));
        when(ventaJdbcRepository.buscarMetodoPagoPorCodigo("TARJETA_CREDITO"))
                .thenReturn(Optional.of(new MetodoPagoInfo(4, "TARJETA_CREDITO", true, true)));
        when(ventaJdbcRepository.bloquearSesionCajaAbierta(1))
                .thenReturn(Optional.of(new CajaSesionBloqueada(10, 1)));
        when(ventaJdbcRepository.bloquearProductosPorIds(List.of(2)))
                .thenReturn(List.of(new ProductoBloqueado(2, "Pinzas", new BigDecimal("200.00"), false, 5, true)));
        when(ventaJdbcRepository.bloquearLotesCandidatosVendibles(List.of(2), hoy))
                .thenReturn(List.of(new LoteBloqueado(
                        30, 2, "LOT-NP", null, LocalDateTime.now(clockFijo),
                        5, new BigDecimal("80.00"), BigDecimal.ZERO, SemaforoCaducidadService.ESTADO_NORMAL)));
        when(ventaJdbcRepository.insertarVenta(any())).thenReturn(600);
        when(ventaJdbcRepository.insertarDetalleVenta(any())).thenReturn(601);

        VentaResponseDto resp = service.liquidarVentaDirecta(new VentaDirectaRequestDto(
                1, "TARJETA_CREDITO", null, "AUTH-9988", null,
                List.of(new LineaVentaDirectaRequestDto(2, 1))
        ));

        assertThat(resp.total()).isEqualByComparingTo("200.00");
        assertThat(resp.montoRecibido()).isEqualByComparingTo("200.00");
        assertThat(resp.cambioDevuelto()).isEqualByComparingTo("0.00");
        assertThat(resp.clienteReferencia()).isEmpty();
        verify(ventaJdbcRepository).actualizarAcumuladosCajaSesion(
                10,
                new BigDecimal("0.00"),
                new BigDecimal("0.00"),
                new BigDecimal("200.00"),
                new BigDecimal("200.00"),
                new BigDecimal("120.00")
        );
    }

    @Test
    @DisplayName("Rechaza validaciones de solicitud, cajero, método de pago, caja cerrada, stock y efectivo insuficiente")
    void rechazaReglasDeNegocioYFronteras() {
        assertThatThrownBy(() -> service.liquidarVentaDirecta(null))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.liquidarVentaDirecta(
                new VentaDirectaRequestDto(1, "EFECTIVO", "", null, BigDecimal.TEN, List.of())))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.liquidarVentaDirecta(
                new VentaDirectaRequestDto(1, "EFECTIVO", "", null, BigDecimal.TEN,
                        List.of(new LineaVentaDirectaRequestDto(1, 0)))))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("mayor que cero");

        // Cajero inexistente / inactivo
        when(ventaJdbcRepository.buscarEstadoUsuario(99)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.liquidarVentaDirecta(
                new VentaDirectaRequestDto(99, "EFECTIVO", "", null, BigDecimal.TEN,
                        List.of(new LineaVentaDirectaRequestDto(1, 1)))))
                .isInstanceOf(RecursoNoEncontradoException.class);

        when(ventaJdbcRepository.buscarEstadoUsuario(2)).thenReturn(Optional.of(new UsuarioEstado(2, false)));
        assertThatThrownBy(() -> service.liquidarVentaDirecta(
                new VentaDirectaRequestDto(2, "EFECTIVO", "", null, BigDecimal.TEN,
                        List.of(new LineaVentaDirectaRequestDto(1, 1)))))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("inactivo");

        // Transferencia sin referencia bancaria
        when(ventaJdbcRepository.buscarEstadoUsuario(1)).thenReturn(Optional.of(new UsuarioEstado(1, true)));
        when(ventaJdbcRepository.buscarMetodoPagoPorCodigo("TRANSFERENCIA"))
                .thenReturn(Optional.of(new MetodoPagoInfo(2, "TRANSFERENCIA", true, true)));
        assertThatThrownBy(() -> service.liquidarVentaDirecta(
                new VentaDirectaRequestDto(1, "TRANSFERENCIA", "", "   ", null,
                        List.of(new LineaVentaDirectaRequestDto(1, 1)))))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("referencia bancaria");

        // Sin sesión de caja abierta
        when(ventaJdbcRepository.buscarMetodoPagoPorCodigo("EFECTIVO"))
                .thenReturn(Optional.of(new MetodoPagoInfo(1, "EFECTIVO", false, true)));
        when(ventaJdbcRepository.bloquearSesionCajaAbierta(1)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.liquidarVentaDirecta(
                new VentaDirectaRequestDto(1, "EFECTIVO", "", null, new BigDecimal("100.00"),
                        List.of(new LineaVentaDirectaRequestDto(1, 1)))))
                .isInstanceOf(CajaSinSesionAbiertaException.class);

        // Stock insuficiente
        when(ventaJdbcRepository.bloquearSesionCajaAbierta(1))
                .thenReturn(Optional.of(new CajaSesionBloqueada(10, 1)));
        when(ventaJdbcRepository.bloquearProductosPorIds(List.of(1)))
                .thenReturn(List.of(new ProductoBloqueado(1, "Adhesivo", new BigDecimal("100.00"), true, 2, true)));
        when(ventaJdbcRepository.bloquearLotesCandidatosVendibles(List.of(1), hoy))
                .thenReturn(List.of(new LoteBloqueado(
                        10, 1, "LOT-1", hoy.plusDays(30), LocalDateTime.now(clockFijo),
                        2, new BigDecimal("50.00"), BigDecimal.ZERO, SemaforoCaducidadService.ESTADO_NORMAL)));
        assertThatThrownBy(() -> service.liquidarVentaDirecta(
                new VentaDirectaRequestDto(1, "EFECTIVO", "", null, new BigDecimal("500.00"),
                        List.of(new LineaVentaDirectaRequestDto(1, 3)))))
                .isInstanceOf(StockVendibleInsuficienteException.class);

        // Efectivo insuficiente (frontera total - 0.01)
        assertThatThrownBy(() -> service.liquidarVentaDirecta(
                new VentaDirectaRequestDto(1, "EFECTIVO", "", null, new BigDecimal("199.99"),
                        List.of(new LineaVentaDirectaRequestDto(1, 2)))))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("efectivo es insuficiente");
    }

    @Test
    @DisplayName("buscarPorFolio ignora blancos, retorna vacío si no existe y arma DTO completo cuando existe")
    void buscarPorFolio() {
        assertThat(service.buscarPorFolio(null)).isEmpty();
        assertThat(service.buscarPorFolio("   ")).isEmpty();
        verifyNoInteractions(ventaJdbcRepository);

        when(ventaJdbcRepository.buscarCabeceraPorFolio("VTA-NO")).thenReturn(Optional.empty());
        assertThat(service.buscarPorFolio(" VTA-NO ")).isEmpty();

        LocalDateTime fecha = LocalDateTime.now(clockFijo);
        VentaCabeceraRow cab = new VentaCabeceraRow(
                70, "VTA-70", "MOSTRADOR", "PAGADO", "EFECTIVO", "Ana", null,
                new BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("100.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO, fecha, 1, 1, 10
        );
        DetalleVentaResponseDto det = new DetalleVentaResponseDto(
                71, 1, "Adhesivo", 10, "LOT-1", 1,
                new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("50.00"), new BigDecimal("100.00")
        );
        when(ventaJdbcRepository.buscarCabeceraPorFolio("VTA-70")).thenReturn(Optional.of(cab));
        when(ventaJdbcRepository.listarDetallesPorVenta(70)).thenReturn(List.of(det));

        Optional<VentaResponseDto> encontrado = service.buscarPorFolio("  VTA-70  ");
        assertThat(encontrado).isPresent();
        assertThat(encontrado.get().detalles()).containsExactly(det);
    }
}
