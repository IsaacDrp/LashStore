package mx.unam.dgtic.lashstore.service.inventario;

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
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias puras y de frontera/mutación para {@link LoteProductoServiceImpl}.
 */
@Order(0)
@DisplayName("Unitaria: recepción, consulta FEFO/FIFO, descuento y baja lógica de lotes")
class LoteProductoServiceUnitTest {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");
    private final Clock clockFijo = Clock.fixed(Instant.parse("2026-11-29T18:00:00Z"), ZONA_MEXICO);
    private final LocalDate hoy = LocalDate.now(clockFijo);

    private LoteProductoJdbcRepository loteJdbcRepository;
    private SemaforoCaducidadService semaforoCaducidadService;
    private ConfiguracionSistemaService configuracionSistemaService;
    private ValidadorUsuarioOperativo validadorUsuarioOperativo;
    private BitacoraAuditoriaService bitacoraAuditoriaService;
    private LoteProductoServiceImpl service;
    private Usuario usuarioActivo;

    @BeforeEach
    void setUp() {
        loteJdbcRepository = mock(LoteProductoJdbcRepository.class);
        semaforoCaducidadService = mock(SemaforoCaducidadService.class);
        configuracionSistemaService = mock(ConfiguracionSistemaService.class);
        validadorUsuarioOperativo = mock(ValidadorUsuarioOperativo.class);
        bitacoraAuditoriaService = mock(BitacoraAuditoriaService.class);

        usuarioActivo = new Usuario();
        usuarioActivo.setId(1);
        when(validadorUsuarioOperativo.validarUsuarioActivo(anyInt(), any())).thenReturn(usuarioActivo);

        service = new LoteProductoServiceImpl(
                loteJdbcRepository,
                semaforoCaducidadService,
                configuracionSistemaService,
                validadorUsuarioOperativo,
                bitacoraAuditoriaService,
                clockFijo
        );
    }

    @Test
    @DisplayName("recibirLote valida perecedero, inserta lote, actualiza stock/costo y registra bitácora")
    void recibirLotePerecederoExitoso() {
        LocalDate vencimiento = hoy.plusDays(45);
        ProductoBloqueado prod = new ProductoBloqueado(
                10, "Adhesivo Gold", true, 60, 30, 12, new BigDecimal("180.00"), true);

        when(loteJdbcRepository.bloquearProductoPorId(10)).thenReturn(Optional.of(prod));
        when(loteJdbcRepository.existeCodigoLoteDuplicado(10, "LOT-45")).thenReturn(false);
        when(semaforoCaducidadService.calcularIdEstadoAlerta(true, vencimiento, hoy, 60, 30))
                .thenReturn(SemaforoCaducidadService.ESTADO_PREVENTIVA);
        when(semaforoCaducidadService.obtenerCodigoPorId(SemaforoCaducidadService.ESTADO_PREVENTIVA))
                .thenReturn("PREVENTIVA");
        when(loteJdbcRepository.insertarLote(
                eq(10), eq("LOT-45"), any(LocalDateTime.class), eq(vencimiento),
                eq(8), eq(new BigDecimal("195.50")), eq(new BigDecimal("0.00")),
                eq(SemaforoCaducidadService.ESTADO_PREVENTIVA)))
                .thenReturn(77);

        LoteAdministracionResponseDto dto = crearDto(77, 10, "LOT-45", vencimiento, LocalDateTime.now(clockFijo), 8, true);
        when(loteJdbcRepository.buscarLoteAdministracionPorId(77, hoy)).thenReturn(Optional.of(dto));

        LoteAdministracionResponseDto resultado = service.recibirLote(
                10, new RecepcionLoteRequestDto("  LOT-45  ", vencimiento, 8, new BigDecimal("195.5"), 1));

        assertThat(resultado.idLoteProducto()).isEqualTo(77);
        verify(loteJdbcRepository).actualizarStockYCostoProducto(10, 20, new BigDecimal("195.50"));
        verify(loteJdbcRepository).limpiarContextoPersistencia();

        ArgumentCaptor<BitacoraRegistroCommand> captor = ArgumentCaptor.forClass(BitacoraRegistroCommand.class);
        verify(bitacoraAuditoriaService).registrarEvento(captor.capture());
        assertThat(captor.getValue().accion()).isEqualTo("RECEPCION_LOTE");
        assertThat(captor.getValue().idRegistroAfectado()).isEqualTo("77");
        assertThat(captor.getValue().valorNuevo())
                .asInstanceOf(InstanceOfAssertFactories.MAP)
                .containsEntry("stock_total", 20);
    }

    @Test
    @DisplayName("recibirLote rechaza producto inactivo, código duplicado y reglas BR-04 / BR-05")
    void recibirLoteRechazaViolacionesDeNegocio() {
        ProductoBloqueado inactivo = new ProductoBloqueado(
                10, "Inactivo", true, 60, 30, 0, new BigDecimal("100.00"), false);
        when(loteJdbcRepository.bloquearProductoPorId(10)).thenReturn(Optional.of(inactivo));

        assertThatThrownBy(() -> service.recibirLote(
                10, new RecepcionLoteRequestDto("L1", hoy.plusDays(10), 5, new BigDecimal("100.00"), 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("inactivo");

        ProductoBloqueado perecedero = new ProductoBloqueado(
                11, "Serum", true, 60, 30, 0, new BigDecimal("100.00"), true);
        when(loteJdbcRepository.bloquearProductoPorId(11)).thenReturn(Optional.of(perecedero));
        when(loteJdbcRepository.existeCodigoLoteDuplicado(11, "DUP")).thenReturn(true);

        assertThatThrownBy(() -> service.recibirLote(
                11, new RecepcionLoteRequestDto("DUP", hoy.plusDays(10), 5, new BigDecimal("100.00"), 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Ya existe");

        when(loteJdbcRepository.existeCodigoLoteDuplicado(11, "SIN-FECHA")).thenReturn(false);
        assertThatThrownBy(() -> service.recibirLote(
                11, new RecepcionLoteRequestDto("SIN-FECHA", null, 5, new BigDecimal("100.00"), 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("BR-04");

        // Frontera BR-05: fecha vencimiento == hoy debe rechazarse
        when(loteJdbcRepository.existeCodigoLoteDuplicado(11, "HOY")).thenReturn(false);
        assertThatThrownBy(() -> service.recibirLote(
                11, new RecepcionLoteRequestDto("HOY", hoy, 5, new BigDecimal("100.00"), 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("BR-05");

        // No perecedero con fecha de vencimiento debe rechazarse (BR-04)
        ProductoBloqueado noPerecedero = new ProductoBloqueado(
                12, "Pinzas", false, 0, 0, 0, new BigDecimal("50.00"), true);
        when(loteJdbcRepository.bloquearProductoPorId(12)).thenReturn(Optional.of(noPerecedero));
        when(loteJdbcRepository.existeCodigoLoteDuplicado(12, "NP-FECHA")).thenReturn(false);
        assertThatThrownBy(() -> service.recibirLote(
                12, new RecepcionLoteRequestDto("NP-FECHA", hoy.plusDays(10), 5, new BigDecimal("50.00"), 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("no perecederos");
    }

    @Test
    @DisplayName("listarLotesPorProducto ordena FEFO en perecederos, FIFO en no perecederos y valida filtro")
    void listarOrdenaFefoYFifoYValidaEstado() {
        when(loteJdbcRepository.buscarEsPerecederoProducto(1)).thenReturn(Optional.of(true));
        LoteAdministracionResponseDto loteLejano = crearDto(1, 1, "L-LEJ", hoy.plusDays(90), LocalDateTime.now(clockFijo), 5, true);
        LoteAdministracionResponseDto loteCercano = crearDto(2, 1, "L-CER", hoy.plusDays(10), LocalDateTime.now(clockFijo), 5, true);
        when(loteJdbcRepository.listarLotesPorProducto(1, "URGENCIA", true, true, hoy))
                .thenReturn(List.of(loteLejano, loteCercano));

        List<LoteAdministracionResponseDto> fefo = service.listarLotesPorProducto(1, " urgencia ", true, true);
        assertThat(fefo).extracting(LoteAdministracionResponseDto::codigoLote).containsExactly("L-CER", "L-LEJ");
        verify(semaforoCaducidadService).sincronizarLotesPorProductos(List.of(1));

        when(loteJdbcRepository.buscarEsPerecederoProducto(2)).thenReturn(Optional.of(false));
        LoteAdministracionResponseDto masReciente = crearDto(3, 2, "L-NEW", null, LocalDateTime.now(clockFijo), 5, true);
        LoteAdministracionResponseDto masAntiguo = crearDto(4, 2, "L-OLD", null, LocalDateTime.now(clockFijo).minusDays(5), 5, true);
        when(loteJdbcRepository.listarLotesPorProducto(2, null, false, true, hoy))
                .thenReturn(List.of(masReciente, masAntiguo));

        List<LoteAdministracionResponseDto> fifo = service.listarLotesPorProducto(2, "   ", false, true);
        assertThat(fifo).extracting(LoteAdministracionResponseDto::codigoLote).containsExactly("L-OLD", "L-NEW");

        assertThatThrownBy(() -> service.listarLotesPorProducto(1, "INVALIDO", true, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Estado de alerta inválido");
    }

    @Test
    @DisplayName("configurarDescuentoUrgencia sincroniza estado lazy, asigna/limpia autorizador y rechaza no-URGENCIA")
    void configurarDescuentoUrgenciaYReglaBr06() {
        ProductoBloqueado prod = new ProductoBloqueado(1, "Adhesivo", true, 60, 30, 10, new BigDecimal("100.00"), true);
        LoteBloqueado loteDesfasado = new LoteBloqueado(
                50, "LOT-50", hoy.plusDays(10), BigDecimal.ZERO, null, SemaforoCaducidadService.ESTADO_PREVENTIVA, true);

        when(loteJdbcRepository.buscarIdProductoPorLote(50)).thenReturn(Optional.of(1));
        when(loteJdbcRepository.bloquearProductoPorId(1)).thenReturn(Optional.of(prod));
        when(loteJdbcRepository.bloquearLoteParaDescuento(50)).thenReturn(loteDesfasado);
        when(semaforoCaducidadService.calcularIdEstadoAlerta(true, hoy.plusDays(10), hoy, 60, 30))
                .thenReturn(SemaforoCaducidadService.ESTADO_URGENCIA);
        when(loteJdbcRepository.buscarLoteAdministracionPorId(50, hoy))
                .thenReturn(Optional.of(crearDto(50, 1, "LOT-50", hoy.plusDays(10), LocalDateTime.now(clockFijo), 10, true)));

        service.configurarDescuentoUrgencia(50, new DescuentoUrgenciaRequestDto(new BigDecimal("20"), 1));
        verify(loteJdbcRepository).actualizarEstadoAlertaLote(50, SemaforoCaducidadService.ESTADO_URGENCIA);
        verify(loteJdbcRepository).actualizarDescuentoUrgencia(50, new BigDecimal("20.00"), 1);

        // Descuento 0% debe limpiar autorizador (null)
        service.configurarDescuentoUrgencia(50, new DescuentoUrgenciaRequestDto(BigDecimal.ZERO, 1));
        verify(loteJdbcRepository).actualizarDescuentoUrgencia(50, new BigDecimal("0.00"), null);

        // Lote NORMAL debe rechazarse por BR-06
        LoteBloqueado loteNormal = new LoteBloqueado(
                51, "LOT-51", hoy.plusDays(90), BigDecimal.ZERO, null, SemaforoCaducidadService.ESTADO_NORMAL, true);
        when(loteJdbcRepository.buscarIdProductoPorLote(51)).thenReturn(Optional.of(1));
        when(loteJdbcRepository.bloquearLoteParaDescuento(51)).thenReturn(loteNormal);
        when(semaforoCaducidadService.calcularIdEstadoAlerta(true, hoy.plusDays(90), hoy, 60, 30))
                .thenReturn(SemaforoCaducidadService.ESTADO_NORMAL);

        assertThatThrownBy(() -> service.configurarDescuentoUrgencia(51, new DescuentoUrgenciaRequestDto(new BigDecimal("10"), 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("BR-06");
    }

    @Test
    @DisplayName("eliminarLote aplica bloqueo ADR-007, baja lógica, descuento de stock_total (piso 0) e idempotencia")
    void eliminarLoteSoftDeleteIdempotenteYPisoCero() {
        ProductoBloqueado prod = new ProductoBloqueado(1, "Adhesivo", true, 60, 30, 5, new BigDecimal("100.00"), true);
        // stock_actual (8) > stock_total (5) -> piso debe quedar en 0, nunca negativo
        LoteBajaBloqueado loteActivo = new LoteBajaBloqueado(90, "LOT-90", 8, true);

        when(loteJdbcRepository.buscarIdProductoPorLote(90)).thenReturn(Optional.of(1));
        when(loteJdbcRepository.bloquearProductoPorId(1)).thenReturn(Optional.of(prod));
        when(loteJdbcRepository.bloquearLoteParaBaja(90)).thenReturn(loteActivo);

        service.eliminarLote(90, 1);

        InOrder orden = inOrder(loteJdbcRepository);
        orden.verify(loteJdbcRepository).bloquearProductoPorId(1);
        orden.verify(loteJdbcRepository).bloquearLoteParaBaja(90);
        orden.verify(loteJdbcRepository).marcarLoteInactivoSinStock(90);
        orden.verify(loteJdbcRepository).actualizarStockTotalProducto(1, 0);
        orden.verify(loteJdbcRepository).limpiarContextoPersistencia();

        ArgumentCaptor<BitacoraRegistroCommand> captor = ArgumentCaptor.forClass(BitacoraRegistroCommand.class);
        verify(bitacoraAuditoriaService).registrarEvento(captor.capture());
        assertThat(captor.getValue().accion()).isEqualTo("BAJA_LOGICA_LOTE");
        assertThat(captor.getValue().valorNuevo())
                .asInstanceOf(InstanceOfAssertFactories.MAP)
                .containsEntry("activo", Boolean.FALSE)
                .containsEntry("stock_total_producto", 0);

        // Idempotencia: lote ya inactivo no actualiza ni vuelve a auditar
        LoteBajaBloqueado loteInactivo = new LoteBajaBloqueado(91, "LOT-91", 0, false);
        when(loteJdbcRepository.buscarIdProductoPorLote(91)).thenReturn(Optional.of(1));
        when(loteJdbcRepository.bloquearLoteParaBaja(91)).thenReturn(loteInactivo);

        service.eliminarLote(91, 1);
        verify(loteJdbcRepository, never()).marcarLoteInactivoSinStock(91);

        // Lote inexistente -> 404
        when(loteJdbcRepository.buscarIdProductoPorLote(999)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.eliminarLote(999, 1))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("buscarLotePorId retorna vacío cuando id es nulo o no existe")
    void buscarLotePorIdNuloOInexistente() {
        assertThat(service.buscarLotePorId(null)).isEmpty();
        verifyNoInteractions(loteJdbcRepository);

        when(loteJdbcRepository.buscarIdProductoPorLote(404)).thenReturn(Optional.empty());
        assertThat(service.buscarLotePorId(404)).isEmpty();
    }

    private static LoteAdministracionResponseDto crearDto(
            int idLote,
            int idProd,
            String codigo,
            LocalDate vencimiento,
            LocalDateTime ingreso,
            int stock,
            boolean activo) {
        return new LoteAdministracionResponseDto(
                idLote,
                idProd,
                "Producto",
                vencimiento != null,
                codigo,
                ingreso,
                vencimiento,
                vencimiento != null ? 30L : null,
                stock,
                stock,
                new BigDecimal("100.00"),
                "NORMAL",
                BigDecimal.ZERO,
                null,
                activo
        );
    }
}
