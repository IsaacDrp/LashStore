package mx.unam.dgtic.lashstore.service.soporte;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.config.TimeAndSchedulingConfig;
import mx.unam.dgtic.lashstore.domain.seguridad.ModuloSistema;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.domain.soporte.ConfiguracionSistema;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraRegistroCommand;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionParametroDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionRestaurarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ModuloSistemaDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigResponseDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.repository.seguridad.ModuloSistemaRepository;
import mx.unam.dgtic.lashstore.repository.soporte.ConfiguracionSistemaRepository;
import mx.unam.dgtic.lashstore.service.inventario.SemaforoCaducidadScheduler;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Implementación del gobierno contextual de parámetros en {@code configuracion_sistema} (RF-03, BR-01).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConfiguracionSistemaServiceImpl implements ConfiguracionSistemaService {

    private static final String MODULO_INVENTARIO = "INVENTARIO";
    private static final String ENTIDAD_CONFIGURACION = "configuracion_sistema";
    private static final String ACCION_ACTUALIZADA = "CONFIGURACION_ACTUALIZADA";
    private static final String ACCION_RESTAURADA = "CONFIGURACION_RESTAURADA";
    private static final String CLAVE_DIAS_PREVENTIVA = "DIAS_ALERTA_PREVENTIVA";
    private static final String CLAVE_DIAS_URGENCIA = "DIAS_ADVERTENCIA_URGENCIA";

    private final ConfiguracionSistemaRepository configuracionSistemaRepository;
    private final ModuloSistemaRepository moduloSistemaRepository;
    private final ValidadorParametroConfiguracion validadorParametroConfiguracion;
    private final ValidadorUsuarioOperativo validadorUsuarioOperativo;
    private final BitacoraAuditoriaService bitacoraAuditoriaService;
    private final SemaforoCaducidadScheduler semaforoCaducidadScheduler;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<ModuloSistemaDto> listarModulos() {
        return moduloSistemaRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .filter(m -> Boolean.TRUE.equals(m.getActivo()))
                .map(m -> new ModuloSistemaDto(
                        m.getId(),
                        m.getCodigo(),
                        m.getNombre(),
                        m.getRutaVista(),
                        m.getDescripcion(),
                        m.getActivo()
                ))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConfiguracionParametroDto> obtenerParametros(String codigoModulo) {
        List<ConfiguracionSistema> parametros;
        if (codigoModulo != null && !codigoModulo.isBlank()) {
            String codigoNormalizado = codigoModulo.trim().toUpperCase(Locale.ROOT);
            moduloSistemaRepository.findByCodigo(codigoNormalizado)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Módulo del sistema", codigoNormalizado));
            parametros = configuracionSistemaRepository.findByModuloSistemaCodigoOrderByIdAsc(codigoNormalizado);
        } else {
            parametros = configuracionSistemaRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        }
        return parametros.stream().map(this::aDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConfiguracionParametroDto> buscarPorClave(String clave) {
        if (clave == null || clave.isBlank()) {
            return Optional.empty();
        }
        return configuracionSistemaRepository.findByClave(normalizarClave(clave))
                .map(this::aDto);
    }

    @Override
    @Transactional
    public ConfiguracionParametroDto actualizarValor(String clave, ConfiguracionActualizarRequestDto solicitud) {
        String claveNormalizada = normalizarClaveRequerida(clave);
        ConfiguracionSistema parametro = configuracionSistemaRepository.findByClave(claveNormalizada)
                .orElseThrow(() -> new RecursoNoEncontradoException("Parámetro de configuración", claveNormalizada));

        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "administrador");

        String valorNormalizado = validadorParametroConfiguracion.validarYNormalizar(
                parametro.getClave(),
                parametro.getTipoDato(),
                parametro.getRangoValido(),
                Boolean.TRUE.equals(parametro.getEditableEnVista()),
                solicitud.valor()
        );

        validarConsistenciaCruzadaUmbrales(parametro.getClave(), valorNormalizado);

        String valorAnterior = parametro.getValor();
        parametro.setValor(valorNormalizado);
        parametro.setUsuarioModifico(usuario);
        parametro.setFechaActualizacion(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));

        ConfiguracionSistema guardado = configuracionSistemaRepository.saveAndFlush(parametro);

        registrarAuditoriaConfiguracion(
                guardado.getModuloSistema().getCodigo(),
                ACCION_ACTUALIZADA,
                guardado.getClave(),
                valorAnterior,
                valorNormalizado,
                usuario.getId()
        );

        if (SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO.equals(guardado.getClave())) {
            reprogramarTrasCommit(valorNormalizado);
        }

        log.info("Parámetro '{}' actualizado de '{}' a '{}' por usuario {}",
                guardado.getClave(), valorAnterior, valorNormalizado, usuario.getId());
        return aDto(guardado);
    }

    @Override
    @Transactional
    public ConfiguracionParametroDto restaurarValorDefecto(String clave, ConfiguracionRestaurarRequestDto solicitud) {
        String claveNormalizada = normalizarClaveRequerida(clave);
        ConfiguracionSistema parametro = configuracionSistemaRepository.findByClave(claveNormalizada)
                .orElseThrow(() -> new RecursoNoEncontradoException("Parámetro de configuración", claveNormalizada));

        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "administrador");

        String valorDefectoNormalizado = validadorParametroConfiguracion.validarYNormalizar(
                parametro.getClave(),
                parametro.getTipoDato(),
                parametro.getRangoValido(),
                Boolean.TRUE.equals(parametro.getEditableEnVista()),
                parametro.getValorDefecto()
        );

        validarConsistenciaCruzadaUmbrales(parametro.getClave(), valorDefectoNormalizado);

        String valorAnterior = parametro.getValor();
        parametro.setValor(valorDefectoNormalizado);
        parametro.setUsuarioModifico(usuario);
        parametro.setFechaActualizacion(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));

        ConfiguracionSistema guardado = configuracionSistemaRepository.saveAndFlush(parametro);

        registrarAuditoriaConfiguracion(
                guardado.getModuloSistema().getCodigo(),
                ACCION_RESTAURADA,
                guardado.getClave(),
                valorAnterior,
                valorDefectoNormalizado,
                usuario.getId()
        );

        if (SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO.equals(guardado.getClave())) {
            reprogramarTrasCommit(valorDefectoNormalizado);
        }

        log.info("Parámetro '{}' restaurado a '{}' por usuario {}",
                guardado.getClave(), valorDefectoNormalizado, usuario.getId());
        return aDto(guardado);
    }

    @Override
    @Transactional(readOnly = true)
    public SchedulerConfigResponseDto obtenerConfiguracionScheduler() {
        String cronVigente = configuracionSistemaRepository.findByClave(SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO)
                .map(ConfiguracionSistema::getValor)
                .orElseGet(semaforoCaducidadScheduler::obtenerExpresionCronVigente);

        return construirSchedulerDto(cronVigente);
    }

    @Override
    @Transactional
    public SchedulerConfigResponseDto actualizarCronScheduler(SchedulerConfigActualizarRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "administrador");
        String cronNormalizado = validadorParametroConfiguracion.validarYNormalizar(
                SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO,
                "CRON",
                "CRON_6_CAMPOS",
                true,
                solicitud.expresionCron()
        );

        ModuloSistema moduloInventario = moduloSistemaRepository.findByCodigo(MODULO_INVENTARIO)
                .orElseThrow(() -> new RecursoNoEncontradoException("Módulo del sistema", MODULO_INVENTARIO));

        String valorDefecto = semaforoCaducidadScheduler.obtenerExpresionDefecto();
        ConfiguracionSistema parametro = configuracionSistemaRepository
                .findByClave(SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO)
                .orElseGet(() -> {
                    ConfiguracionSistema nuevo = new ConfiguracionSistema();
                    nuevo.setClave(SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO);
                    nuevo.setTipoDato("CRON");
                    nuevo.setRangoValido("CRON_6_CAMPOS");
                    nuevo.setValorDefecto(valorDefecto);
                    nuevo.setEditableEnVista(Boolean.TRUE);
                    nuevo.setDescripcion("Expresión cron (6 campos) del motor programado del semáforo de caducidad (RNF-02)");
                    nuevo.setModuloSistema(moduloInventario);
                    return nuevo;
                });

        String valorAnterior = parametro.getId() != null
                ? parametro.getValor()
                : semaforoCaducidadScheduler.obtenerExpresionCronVigente();

        parametro.setValor(cronNormalizado);
        parametro.setUsuarioModifico(usuario);
        parametro.setFechaActualizacion(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));

        configuracionSistemaRepository.saveAndFlush(parametro);

        registrarAuditoriaConfiguracion(
                MODULO_INVENTARIO,
                ACCION_ACTUALIZADA,
                SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO,
                valorAnterior,
                cronNormalizado,
                usuario.getId()
        );

        reprogramarTrasCommit(cronNormalizado);
        log.info("Expresión cron del semáforo actualizada de '{}' a '{}' por usuario {}",
                valorAnterior, cronNormalizado, usuario.getId());
        return construirSchedulerDto(cronNormalizado);
    }

    @Override
    @Transactional
    public SchedulerConfigResponseDto restaurarCronScheduler(ConfiguracionRestaurarRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "administrador");
        String cronDefecto = semaforoCaducidadScheduler.obtenerExpresionDefecto();

        Optional<ConfiguracionSistema> existenteOpt = configuracionSistemaRepository
                .findByClave(SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO);

        String valorAnterior = existenteOpt
                .map(ConfiguracionSistema::getValor)
                .orElseGet(semaforoCaducidadScheduler::obtenerExpresionCronVigente);

        if (existenteOpt.isPresent()) {
            ConfiguracionSistema parametro = existenteOpt.get();
            parametro.setValor(cronDefecto);
            parametro.setUsuarioModifico(usuario);
            parametro.setFechaActualizacion(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
            configuracionSistemaRepository.saveAndFlush(parametro);
        }

        registrarAuditoriaConfiguracion(
                MODULO_INVENTARIO,
                ACCION_RESTAURADA,
                SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO,
                valorAnterior,
                cronDefecto,
                usuario.getId()
        );

        reprogramarTrasCommit(cronDefecto);
        log.info("Expresión cron del semáforo restaurada a '{}' por usuario {}", cronDefecto, usuario.getId());
        return construirSchedulerDto(cronDefecto);
    }

    @Override
    @Transactional(readOnly = true)
    public int obtenerEntero(String clave, int respaldo) {
        return configuracionSistemaRepository.findByClave(normalizarClave(clave))
                .map(ConfiguracionSistema::getValor)
                .map(valor -> {
                    try {
                        return Integer.parseInt(valor.trim());
                    } catch (NumberFormatException ex) {
                        return respaldo;
                    }
                })
                .orElse(respaldo);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal obtenerDecimal(String clave, BigDecimal respaldo) {
        return configuracionSistemaRepository.findByClave(normalizarClave(clave))
                .map(ConfiguracionSistema::getValor)
                .map(valor -> {
                    try {
                        return new BigDecimal(valor.trim());
                    } catch (NumberFormatException ex) {
                        return respaldo;
                    }
                })
                .orElse(respaldo);
    }

    private void validarConsistenciaCruzadaUmbrales(String clave, String nuevoValor) {
        if (CLAVE_DIAS_PREVENTIVA.equals(clave)) {
            int nuevaPreventiva = Integer.parseInt(nuevoValor);
            int urgenciaActual = obtenerEntero(CLAVE_DIAS_URGENCIA, 30);
            if (nuevaPreventiva <= urgenciaActual) {
                throw new ReglaNegocioException(
                        "DIAS_ALERTA_PREVENTIVA (" + nuevaPreventiva
                                + ") debe ser estrictamente mayor que DIAS_ADVERTENCIA_URGENCIA (" + urgenciaActual + ")");
            }
        } else if (CLAVE_DIAS_URGENCIA.equals(clave)) {
            int nuevaUrgencia = Integer.parseInt(nuevoValor);
            int preventivaActual = obtenerEntero(CLAVE_DIAS_PREVENTIVA, 60);
            if (nuevaUrgencia >= preventivaActual) {
                throw new ReglaNegocioException(
                        "DIAS_ADVERTENCIA_URGENCIA (" + nuevaUrgencia
                                + ") debe ser estrictamente menor que DIAS_ALERTA_PREVENTIVA (" + preventivaActual + ")");
            }
        }
    }

    private void registrarAuditoriaConfiguracion(
            String codigoModulo,
            String accion,
            String clave,
            String valorAnterior,
            String valorNuevo,
            Integer idUsuario) {
        Map<String, String> antes = new LinkedHashMap<>();
        antes.put("clave", clave);
        antes.put("valor", valorAnterior);

        Map<String, String> despues = new LinkedHashMap<>();
        despues.put("clave", clave);
        despues.put("valor", valorNuevo);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                codigoModulo,
                accion,
                ENTIDAD_CONFIGURACION,
                clave,
                antes,
                despues,
                idUsuario,
                null
        ));
    }

    private void reprogramarTrasCommit(String cronNormalizado) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    semaforoCaducidadScheduler.reprogramar(cronNormalizado);
                }
            });
        } else {
            semaforoCaducidadScheduler.reprogramar(cronNormalizado);
        }
    }

    private SchedulerConfigResponseDto construirSchedulerDto(String cronVigente) {
        return new SchedulerConfigResponseDto(
                SemaforoCaducidadScheduler.CLAVE_CRON_SEMAFORO,
                cronVigente,
                semaforoCaducidadScheduler.obtenerExpresionDefecto(),
                TimeAndSchedulingConfig.ZONA_MEXICO.getId(),
                semaforoCaducidadScheduler.estaHabilitado(),
                semaforoCaducidadScheduler.calcularProximaEjecucion(cronVigente),
                semaforoCaducidadScheduler.obtenerUltimaEjecucion()
        );
    }

    private ConfiguracionParametroDto aDto(ConfiguracionSistema c) {
        ModuloSistema modulo = c.getModuloSistema();
        Usuario usuarioModifico = c.getUsuarioModifico();
        return new ConfiguracionParametroDto(
                c.getId(),
                c.getClave(),
                c.getValor(),
                c.getTipoDato(),
                c.getRangoValido(),
                c.getValorDefecto(),
                c.getEditableEnVista(),
                c.getDescripcion(),
                c.getFechaActualizacion(),
                modulo != null ? modulo.getCodigo() : null,
                modulo != null ? modulo.getNombre() : null,
                usuarioModifico != null ? usuarioModifico.getId() : null
        );
    }

    private static String normalizarClave(String clave) {
        return clave == null ? "" : clave.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizarClaveRequerida(String clave) {
        if (clave == null || clave.isBlank()) {
            throw new IllegalArgumentException("La clave del parámetro es obligatoria");
        }
        return clave.trim().toUpperCase(Locale.ROOT);
    }
}
