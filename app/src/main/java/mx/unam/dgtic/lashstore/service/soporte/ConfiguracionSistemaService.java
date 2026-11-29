package mx.unam.dgtic.lashstore.service.soporte;

import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionParametroDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionRestaurarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ModuloSistemaDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigResponseDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Servicio de gobierno contextual de parámetros operativos por {@code modulo_sistema}
 * y administración en caliente de la programación del semáforo (RF-03, BR-01, RNF-02).
 */
public interface ConfiguracionSistemaService {

    List<ModuloSistemaDto> listarModulos();

    List<ConfiguracionParametroDto> obtenerParametros(String codigoModulo);

    Optional<ConfiguracionParametroDto> buscarPorClave(String clave);

    ConfiguracionParametroDto actualizarValor(String clave, ConfiguracionActualizarRequestDto solicitud);

    ConfiguracionParametroDto restaurarValorDefecto(String clave, ConfiguracionRestaurarRequestDto solicitud);

    SchedulerConfigResponseDto obtenerConfiguracionScheduler();

    SchedulerConfigResponseDto actualizarCronScheduler(SchedulerConfigActualizarRequestDto solicitud);

    SchedulerConfigResponseDto restaurarCronScheduler(ConfiguracionRestaurarRequestDto solicitud);

    int obtenerEntero(String clave, int respaldo);

    BigDecimal obtenerDecimal(String clave, BigDecimal respaldo);
}
