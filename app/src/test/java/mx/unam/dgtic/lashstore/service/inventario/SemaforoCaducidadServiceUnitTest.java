package mx.unam.dgtic.lashstore.service.inventario;

import mx.unam.dgtic.lashstore.domain.soporte.ConfiguracionSistema;
import mx.unam.dgtic.lashstore.repository.inventario.SemaforoCaducidadJdbcRepository;
import mx.unam.dgtic.lashstore.repository.inventario.SemaforoCaducidadJdbcRepository.LoteBloqueadoRow;
import mx.unam.dgtic.lashstore.repository.inventario.SemaforoCaducidadJdbcRepository.LoteEvaluacionRow;
import mx.unam.dgtic.lashstore.repository.inventario.SemaforoCaducidadJdbcRepository.ProductoUmbralBloqueado;
import mx.unam.dgtic.lashstore.repository.soporte.ConfiguracionSistemaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias puras del motor híbrido del semáforo de caducidad en 4 estados
 * bajo {@code America/Mexico_City} (BR-04, BR-05, RF-07, ADR-007).
 */
@Order(0)
@DisplayName("Unitaria: cálculo y sincronización del semáforo de caducidad")
class SemaforoCaducidadServiceUnitTest {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");
    private final Clock clockFijo = Clock.fixed(Instant.parse("2026-11-29T18:00:00Z"), ZONA_MEXICO);

    private SemaforoCaducidadJdbcRepository semaforoJdbcRepository;
    private ConfiguracionSistemaRepository configuracionSistemaRepository;
    private SemaforoCaducidadServiceImpl service;

    @BeforeEach
    void setUp() {
        semaforoJdbcRepository = mock(SemaforoCaducidadJdbcRepository.class);
        configuracionSistemaRepository = mock(ConfiguracionSistemaRepository.class);
        service = new SemaforoCaducidadServiceImpl(
                semaforoJdbcRepository,
                configuracionSistemaRepository,
                clockFijo
        );
    }

    @Test
    @DisplayName("Clasifica siempre como NORMAL un producto no perecedero aunque fechaVencimiento sea nula")
    void noPerecederoSiempreNormal() {
        LocalDate hoy = LocalDate.now(clockFijo);
        int estado = service.calcularIdEstadoAlerta(false, null, hoy, 0, 0);
        assertThat(estado).isEqualTo(SemaforoCaducidadService.ESTADO_NORMAL);
        assertThat(service.obtenerCodigoPorId(estado)).isEqualTo("NORMAL");
    }

    @Test
    @DisplayName("Clasifica correctamente las fronteras exactas de NORMAL, PREVENTIVA, URGENCIA y RETIRO")
    void clasificaFronterasDeCuatroEstados() {
        LocalDate hoy = LocalDate.now(clockFijo);

        assertThat(service.calcularIdEstadoAlerta(true, hoy.plusDays(61), hoy, 60, 30))
                .isEqualTo(SemaforoCaducidadService.ESTADO_NORMAL);
        assertThat(service.calcularIdEstadoAlerta(true, hoy.plusDays(60), hoy, 60, 30))
                .isEqualTo(SemaforoCaducidadService.ESTADO_PREVENTIVA);
        assertThat(service.calcularIdEstadoAlerta(true, hoy.plusDays(31), hoy, 60, 30))
                .isEqualTo(SemaforoCaducidadService.ESTADO_PREVENTIVA);
        assertThat(service.calcularIdEstadoAlerta(true, hoy.plusDays(30), hoy, 60, 30))
                .isEqualTo(SemaforoCaducidadService.ESTADO_URGENCIA);
        assertThat(service.calcularIdEstadoAlerta(true, hoy.plusDays(1), hoy, 60, 30))
                .isEqualTo(SemaforoCaducidadService.ESTADO_URGENCIA);
        assertThat(service.calcularIdEstadoAlerta(true, hoy, hoy, 60, 30))
                .isEqualTo(SemaforoCaducidadService.ESTADO_RETIRO);
        assertThat(service.calcularIdEstadoAlerta(true, hoy.minusDays(5), hoy, 60, 30))
                .isEqualTo(SemaforoCaducidadService.ESTADO_RETIRO);
    }

    @Test
    @DisplayName("Aplica umbrales personalizados por producto con precedencia sobre los globales (BR-04)")
    void respetaUmbralesPersonalizadosPorProducto() {
        LocalDate hoy = LocalDate.now(clockFijo);

        assertThat(service.calcularIdEstadoAlerta(true, hoy.plusDays(40), hoy, 90, 45))
                .isEqualTo(SemaforoCaducidadService.ESTADO_URGENCIA);
        assertThat(service.calcularIdEstadoAlerta(true, hoy.plusDays(70), hoy, 90, 45))
                .isEqualTo(SemaforoCaducidadService.ESTADO_PREVENTIVA);
    }

    @Test
    @DisplayName("Rechaza producto perecedero sin fecha de vencimiento, fecha hoy nula o estado desconocido")
    void validaEntradasNulasYCodigoDesconocido() {
        LocalDate hoy = LocalDate.now(clockFijo);
        assertThatThrownBy(() -> service.calcularIdEstadoAlerta(true, null, hoy, 60, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fecha de vencimiento");
        assertThatThrownBy(() -> service.calcularIdEstadoAlerta(true, hoy.plusDays(10), null, 60, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("referencia");
        assertThat(service.obtenerCodigoPorId(SemaforoCaducidadService.ESTADO_PREVENTIVA)).isEqualTo("PREVENTIVA");
        assertThat(service.obtenerCodigoPorId(SemaforoCaducidadService.ESTADO_URGENCIA)).isEqualTo("URGENCIA");
        assertThat(service.obtenerCodigoPorId(SemaforoCaducidadService.ESTADO_RETIRO)).isEqualTo("RETIRO");
        assertThatThrownBy(() -> service.obtenerCodigoPorId(99))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("desconocido");
    }

    @Test
    @DisplayName("sincronizarLotesPorProductos retorna 0 sin consultar BD si la colección es nula o vacía")
    void sincronizarPorProductosVacioONuloNoConsultaBd() {
        assertThat(service.sincronizarLotesPorProductos(null)).isZero();
        assertThat(service.sincronizarLotesPorProductos(List.of())).isZero();
        verifyNoInteractions(semaforoJdbcRepository);
    }

    @Test
    @DisplayName("sincronizarLotesPorProductos deduplica, ordena PKs ascendentes y aplica protocolo ADR-007")
    void sincronizarRespetaOrdenAscendenteYProtocoloAdr007() {
        LocalDate hoy = LocalDate.now(clockFijo);
        when(configuracionSistemaRepository.findByClave("DIAS_ALERTA_PREVENTIVA")).thenReturn(Optional.empty());
        when(configuracionSistemaRepository.findByClave("DIAS_ADVERTENCIA_URGENCIA")).thenReturn(Optional.empty());

        List<LoteEvaluacionRow> candidatos = List.of(
                // Lote 10 (prod 2): ya coincide (NORMAL -> NORMAL), no debe bloquearse
                new LoteEvaluacionRow(10, 2, hoy.plusDays(90), SemaforoCaducidadService.ESTADO_NORMAL, true, null, null),
                // Lote 20 (prod 5): desfasado (NORMAL -> URGENCIA)
                new LoteEvaluacionRow(20, 5, hoy.plusDays(15), SemaforoCaducidadService.ESTADO_NORMAL, true, null, null),
                // Lote 15 (prod 3): desfasado (URGENCIA -> RETIRO)
                new LoteEvaluacionRow(15, 3, hoy, SemaforoCaducidadService.ESTADO_URGENCIA, true, 0, -5)
        );
        when(semaforoJdbcRepository.listarCandidatosPorProductos(List.of(2, 3, 5))).thenReturn(candidatos);
        when(semaforoJdbcRepository.bloquearProductosPorIds(List.of(3, 5))).thenReturn(List.of(
                new ProductoUmbralBloqueado(3, true, null, null),
                new ProductoUmbralBloqueado(5, true, null, null)
        ));
        when(semaforoJdbcRepository.bloquearLotesPorIds(List.of(15, 20))).thenReturn(List.of(
                new LoteBloqueadoRow(15, 3, "LOT-15", hoy, SemaforoCaducidadService.ESTADO_URGENCIA),
                new LoteBloqueadoRow(20, 5, "LOT-20", hoy.plusDays(15), SemaforoCaducidadService.ESTADO_NORMAL)
        ));

        int actualizados = service.sincronizarLotesPorProductos(List.of(5, 2, 5, 3));

        assertThat(actualizados).isEqualTo(2);
        InOrder orden = inOrder(semaforoJdbcRepository);
        orden.verify(semaforoJdbcRepository).listarCandidatosPorProductos(List.of(2, 3, 5));
        orden.verify(semaforoJdbcRepository).bloquearProductosPorIds(List.of(3, 5));
        orden.verify(semaforoJdbcRepository).bloquearLotesPorIds(List.of(15, 20));
        orden.verify(semaforoJdbcRepository).actualizarEstadoAlerta(15, SemaforoCaducidadService.ESTADO_RETIRO);
        orden.verify(semaforoJdbcRepository).actualizarEstadoAlerta(20, SemaforoCaducidadService.ESTADO_URGENCIA);
        orden.verify(semaforoJdbcRepository).limpiarContextoPersistencia();
    }

    @Test
    @DisplayName("sincronizarTodosLosLotesActivos no bloquea ni limpia contexto si ningún lote cambió")
    void sincronizarTodosSinDesfaseNoBloqueaNiLimpiaContexto() {
        LocalDate hoy = LocalDate.now(clockFijo);
        ConfiguracionSistema cfgPrev = new ConfiguracionSistema();
        cfgPrev.setValor("no-numerico");
        ConfiguracionSistema cfgUrg = new ConfiguracionSistema();
        cfgUrg.setValor("0");
        when(configuracionSistemaRepository.findByClave("DIAS_ALERTA_PREVENTIVA")).thenReturn(Optional.of(cfgPrev));
        when(configuracionSistemaRepository.findByClave("DIAS_ADVERTENCIA_URGENCIA")).thenReturn(Optional.of(cfgUrg));

        when(semaforoJdbcRepository.listarCandidatosActivos()).thenReturn(List.of(
                new LoteEvaluacionRow(1, 1, hoy.plusDays(100), SemaforoCaducidadService.ESTADO_NORMAL, true, null, null)
        ));

        int actualizados = service.sincronizarTodosLosLotesActivos();

        assertThat(actualizados).isZero();
        verify(semaforoJdbcRepository, never()).bloquearProductosPorIds(anyList());
        verify(semaforoJdbcRepository, never()).bloquearLotesPorIds(anyList());
        verify(semaforoJdbcRepository, never()).actualizarEstadoAlerta(anyInt(), anyInt());
        verify(semaforoJdbcRepository, never()).limpiarContextoPersistencia();
    }
}
