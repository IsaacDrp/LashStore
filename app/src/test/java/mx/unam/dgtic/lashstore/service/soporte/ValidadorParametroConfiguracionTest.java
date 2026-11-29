package mx.unam.dgtic.lashstore.service.soporte;

import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas unitarias puras de validación para los tipos de dato y expresiones de {@code rango_valido}
 * definidas en {@code configuracion_sistema} (RF-03, BR-01).
 */
@Order(0)
@DisplayName("Unitaria: validación de parámetros de configuracion_sistema")
class ValidadorParametroConfiguracionTest {

    private final ValidadorParametroConfiguracion validador = new ValidadorParametroConfiguracion();

    @Test
    @DisplayName("Acepta y normaliza valores válidos para STRING, INT, DECIMAL, BOOLEAN, TIME y CRON")
    void aceptaValoresValidosDeTodosLosTipos() {
        assertThat(validador.validarYNormalizar("EMPRESA_NOMBRE", "STRING", "LONGITUD 3..100", true, "  Lash Studio MX  "))
                .isEqualTo("Lash Studio MX");
        assertThat(validador.validarYNormalizar("MONEDA_DEFECTO", "STRING", "ISO_4217 (MXN)", true, "mxn"))
                .isEqualTo("MXN");
        assertThat(validador.validarYNormalizar("DIAS_ALERTA_PREVENTIVA", "INT", "15..365 (> DIAS_ADVERTENCIA_URGENCIA)", true, "90"))
                .isEqualTo("90");
        assertThat(validador.validarYNormalizar("DESCUENTO_URGENCIA_DEFAULT_PCT", "DECIMAL", "0.00..90.00", true, "20.5"))
                .isEqualTo("20.50");
        assertThat(validador.validarYNormalizar("ARQUEO_CIEGO_ACTIVO", "BOOLEAN", "TRUE,FALSE", true, "false"))
                .isEqualTo("FALSE");
        assertThat(validador.validarYNormalizar("HORA_LIMITE_EVIDENCIA_MERMA", "TIME", "00:00..23:59", true, "20:30"))
                .isEqualTo("20:30");
        assertThat(validador.validarYNormalizar("CRON_SEMAFORO_CADUCIDAD", "CRON", "CRON_6_CAMPOS", true, "0 0/30 * * * *"))
                .isEqualTo("0 0/30 * * * *");
    }

    @Test
    @DisplayName("Rechaza con ReglaNegocioException cuando editable_en_vista es FALSE")
    void rechazaParametroNoEditableEnVista() {
        assertThatThrownBy(() -> validador.validarYNormalizar(
                "ZONA_HORARIA_OPERATIVA",
                "STRING",
                "IANA_TZ (America/Mexico_City)",
                false,
                "America/Mexico_City"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("no puede modificarse en vista");
    }

    @Test
    @DisplayName("Rechaza con IllegalArgumentException valores fuera de rango o formato inválido")
    void rechazaValoresFueraDeRangoOFormatoInvalido() {
        assertThatThrownBy(() -> validador.validarYNormalizar("EMPRESA_NOMBRE", "STRING", "LONGITUD 3..100", true, "AB"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("3 y 100");

        assertThatThrownBy(() -> validador.validarYNormalizar("MONEDA_DEFECTO", "STRING", "ISO_4217 (MXN)", true, "USD"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ISO 4217");

        assertThatThrownBy(() -> validador.validarYNormalizar("MAX_INTENTOS_PIN_SUPERVISOR", "INT", "1..10", true, "15"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("1..10");

        assertThatThrownBy(() -> validador.validarYNormalizar("TOLERANCIA_DESCUADRE_CAJA_MXN", "DECIMAL", "0.00..100.00", true, "10.123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2 decimales");

        assertThatThrownBy(() -> validador.validarYNormalizar("ARQUEO_CIEGO_ACTIVO", "BOOLEAN", "TRUE,FALSE", true, "SI"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("TRUE o FALSE");

        assertThatThrownBy(() -> validador.validarYNormalizar("HORA_LIMITE_EVIDENCIA_MERMA", "TIME", "00:00..23:59", true, "25:00"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("24 horas");

        assertThatThrownBy(() -> validador.validarYNormalizar("CRON_SEMAFORO_CADUCIDAD", "CRON", "CRON_6_CAMPOS", true, "*/5 * * * *"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("6 campos");
    }
}
