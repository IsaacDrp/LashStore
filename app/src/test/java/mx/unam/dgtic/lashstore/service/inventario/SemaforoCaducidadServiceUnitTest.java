package mx.unam.dgtic.lashstore.service.inventario;

import jakarta.persistence.EntityManager;
import mx.unam.dgtic.lashstore.repository.soporte.ConfiguracionSistemaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * Pruebas unitarias puras del algoritmo de clasificación del semáforo de caducidad en 4 estados
 * bajo {@code America/Mexico_City} (BR-04, BR-05, RF-07).
 */
@Order(0)
@DisplayName("Unitaria: cálculo del semáforo de caducidad en 4 estados")
class SemaforoCaducidadServiceUnitTest {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");
    private final Clock clockFijo = Clock.fixed(Instant.parse("2026-11-29T18:00:00Z"), ZONA_MEXICO);

    private final SemaforoCaducidadService service = new SemaforoCaducidadServiceImpl(
            mock(JdbcClient.class),
            mock(ConfiguracionSistemaRepository.class),
            mock(EntityManager.class),
            clockFijo
    );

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

        // Con umbrales propios (90 / 45), +40 días entra en URGENCIA y +70 días en PREVENTIVA
        assertThat(service.calcularIdEstadoAlerta(true, hoy.plusDays(40), hoy, 90, 45))
                .isEqualTo(SemaforoCaducidadService.ESTADO_URGENCIA);
        assertThat(service.calcularIdEstadoAlerta(true, hoy.plusDays(70), hoy, 90, 45))
                .isEqualTo(SemaforoCaducidadService.ESTADO_PREVENTIVA);
    }

    @Test
    @DisplayName("Rechaza producto perecedero sin fecha de vencimiento")
    void rechazaPerecederoSinFechaVencimiento() {
        LocalDate hoy = LocalDate.now(clockFijo);
        assertThatThrownBy(() -> service.calcularIdEstadoAlerta(true, null, hoy, 60, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fecha de vencimiento");
    }
}
