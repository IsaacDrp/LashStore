package mx.unam.dgtic.lashstore.service.soporte;

import mx.unam.dgtic.lashstore.dto.soporte.BitacoraEventoResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraRegistroCommand;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionParametroDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionRestaurarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ModuloSistemaDto;
import mx.unam.dgtic.lashstore.dto.soporte.PaginaResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigResponseDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.soporte.PruebaIntegracionMariaDb;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas de integración contra {@code lash_store_test} para bitácora {@code Append-Only}
 * y gobierno contextual de parámetros (RF-03, RF-04, BR-01, BR-15, RNF-07).
 */
@PruebaIntegracionMariaDb
@Order(3)
@DisplayName("Integración: bitácora Append-Only y gobierno contextual")
class BitacoraYConfiguracionIntegrationTest {

    @Autowired
    private BitacoraAuditoriaService bitacoraAuditoriaService;

    @Autowired
    private ConfiguracionSistemaService configuracionSistemaService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @Transactional
    @DisplayName("Registra y consulta eventos paginados con filtros en bitacora_auditoria")
    void registraYConsultaEventosPaginados() {
        BitacoraEventoResponseDto creado = bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                "INVENTARIO",
                "PRUEBA_INTEGRACION_BITACORA",
                "producto",
                "1",
                Map.of("precio", 300.00),
                Map.of("precio", 350.00),
                2,
                1
        ));

        assertThat(creado.idBitacoraAuditoria()).isNotNull();
        assertThat(creado.codigoModulo()).isEqualTo("INVENTARIO");
        assertThat(creado.usernameUsuario()).isEqualTo("almacen1");
        assertThat(creado.usernameAutorizador()).isEqualTo("admin");
        assertThat(creado.ipOrigen()).isEqualTo("127.0.0.1");

        PaginaResponseDto<BitacoraEventoResponseDto> pagina = bitacoraAuditoriaService.consultarEventos(
                "INVENTARIO",
                2,
                "PRUEBA_INTEGRACION_BITACORA",
                "producto",
                null,
                null,
                0,
                10
        );

        assertThat(pagina.totalElementos()).isEqualTo(1);
        assertThat(pagina.contenido()).hasSize(1);
        assertThat(pagina.contenido().getFirst().idBitacoraAuditoria()).isEqualTo(creado.idBitacoraAuditoria());
    }

    @Test
    @Transactional
    @DisplayName("Los triggers SQL bloquean UPDATE y DELETE sobre bitacora_auditoria (Append-Only)")
    void triggersProtegenInmutabilidadAppendOnly() {
        assertThatThrownBy(() -> jdbcTemplate.execute("UPDATE bitacora_auditoria SET accion = 'ALTERADA'"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.execute("DELETE FROM bitacora_auditoria"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @Transactional
    @DisplayName("Rechaza con 404/409 usuarios inexistentes o inactivos en bitácora")
    void validaUsuarioActivo() {
        assertThatThrownBy(() -> bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                "GLOBAL", "TEST", "usuario", "9999", null, Map.of("x", 1), 9999, null)))
                .isInstanceOf(RecursoNoEncontradoException.class);

        jdbcTemplate.update("UPDATE usuario SET activo = FALSE WHERE id_usuario = 3");
        assertThatThrownBy(() -> bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                "GLOBAL", "TEST", "usuario", "3", null, Map.of("x", 1), 3, null)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("inactivo");
    }

    @Test
    @Transactional
    @DisplayName("Lista módulos, actualiza y restaura parámetros con auditoría y valida invariantes")
    void listaModulosActualizaYRestauraParametros() {
        List<ModuloSistemaDto> modulos = configuracionSistemaService.listarModulos();
        assertThat(modulos).hasSize(6);

        List<ConfiguracionParametroDto> inventario = configuracionSistemaService.obtenerParametros("INVENTARIO");
        assertThat(inventario).hasSize(3);

        ConfiguracionParametroDto actualizado = configuracionSistemaService.actualizarValor(
                "DIAS_ALERTA_PREVENTIVA",
                new ConfiguracionActualizarRequestDto("90", 1)
        );
        assertThat(actualizado.valor()).isEqualTo("90");
        assertThat(actualizado.idUsuarioModifico()).isEqualTo(1);

        ConfiguracionParametroDto restaurado = configuracionSistemaService.restaurarValorDefecto(
                "DIAS_ALERTA_PREVENTIVA",
                new ConfiguracionRestaurarRequestDto(1)
        );
        assertThat(restaurado.valor()).isEqualTo("60");

        PaginaResponseDto<BitacoraEventoResponseDto> eventos = bitacoraAuditoriaService.consultarEventos(
                "INVENTARIO", 1, null, "configuracion_sistema", null, null, 0, 10);
        assertThat(eventos.contenido())
                .extracting(BitacoraEventoResponseDto::accion)
                .contains("CONFIGURACION_ACTUALIZADA", "CONFIGURACION_RESTAURADA");

        assertThatThrownBy(() -> configuracionSistemaService.actualizarValor(
                "ZONA_HORARIA_OPERATIVA",
                new ConfiguracionActualizarRequestDto("America/Monterrey", 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("no puede modificarse en vista");

        assertThatThrownBy(() -> configuracionSistemaService.actualizarValor(
                "DIAS_ALERTA_PREVENTIVA",
                new ConfiguracionActualizarRequestDto("25", 1)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("estrictamente mayor");
    }

    @Test
    @Transactional
    @DisplayName("Permite configurar y restaurar el cron del semáforo de caducidad desde configuración")
    void configuraYRestauraCronScheduler() {
        SchedulerConfigResponseDto actualizado = configuracionSistemaService.actualizarCronScheduler(
                new SchedulerConfigActualizarRequestDto("0 0/30 * * * *", 1)
        );
        assertThat(actualizado.expresionCron()).isEqualTo("0 0/30 * * * *");
        assertThat(actualizado.zonaHoraria()).isEqualTo("America/Mexico_City");

        SchedulerConfigResponseDto consultado = configuracionSistemaService.obtenerConfiguracionScheduler();
        assertThat(consultado.expresionCron()).isEqualTo("0 0/30 * * * *");

        SchedulerConfigResponseDto restaurado = configuracionSistemaService.restaurarCronScheduler(
                new ConfiguracionRestaurarRequestDto(1)
        );
        assertThat(restaurado.expresionCron()).isEqualTo(restaurado.expresionDefecto());

        assertThatThrownBy(() -> configuracionSistemaService.actualizarCronScheduler(
                new SchedulerConfigActualizarRequestDto("0 * * *", 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("6 campos");
    }
}
