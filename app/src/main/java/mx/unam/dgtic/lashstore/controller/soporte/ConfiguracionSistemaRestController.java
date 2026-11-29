package mx.unam.dgtic.lashstore.controller.soporte;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionParametroDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionRestaurarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ModuloSistemaDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigResponseDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.service.soporte.ConfiguracionSistemaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints REST para el gobierno contextual de parámetros por módulo ({@code RF-03}, {@code BR-01})
 * y la configuración en caliente del cron del semáforo de caducidad.
 */
@RestController
@RequestMapping("/api/configuracion")
@RequiredArgsConstructor
public class ConfiguracionSistemaRestController {

    private final ConfiguracionSistemaService configuracionSistemaService;

    @GetMapping("/modulos")
    public ResponseEntity<List<ModuloSistemaDto>> listarModulos() {
        return ResponseEntity.ok(configuracionSistemaService.listarModulos());
    }

    @GetMapping("/scheduler")
    public ResponseEntity<SchedulerConfigResponseDto> obtenerScheduler() {
        return ResponseEntity.ok(configuracionSistemaService.obtenerConfiguracionScheduler());
    }

    @PutMapping("/scheduler")
    public ResponseEntity<SchedulerConfigResponseDto> actualizarScheduler(
            @Valid @RequestBody SchedulerConfigActualizarRequestDto solicitud) {
        return ResponseEntity.ok(configuracionSistemaService.actualizarCronScheduler(solicitud));
    }

    @PostMapping("/scheduler/restaurar")
    public ResponseEntity<SchedulerConfigResponseDto> restaurarScheduler(
            @Valid @RequestBody ConfiguracionRestaurarRequestDto solicitud) {
        return ResponseEntity.ok(configuracionSistemaService.restaurarCronScheduler(solicitud));
    }

    @GetMapping
    public ResponseEntity<List<ConfiguracionParametroDto>> listar(
            @RequestParam(required = false) String modulo) {
        return ResponseEntity.ok(configuracionSistemaService.obtenerParametros(modulo));
    }

    @GetMapping("/{clave}")
    public ResponseEntity<ConfiguracionParametroDto> obtenerPorClave(@PathVariable String clave) {
        ConfiguracionParametroDto parametro = configuracionSistemaService.buscarPorClave(clave)
                .orElseThrow(() -> new RecursoNoEncontradoException("Parámetro de configuración", clave));
        return ResponseEntity.ok(parametro);
    }

    @PutMapping("/{clave}")
    public ResponseEntity<ConfiguracionParametroDto> actualizar(
            @PathVariable String clave,
            @Valid @RequestBody ConfiguracionActualizarRequestDto solicitud) {
        return ResponseEntity.ok(configuracionSistemaService.actualizarValor(clave, solicitud));
    }

    @PostMapping("/{clave}/restaurar")
    public ResponseEntity<ConfiguracionParametroDto> restaurar(
            @PathVariable String clave,
            @Valid @RequestBody ConfiguracionRestaurarRequestDto solicitud) {
        return ResponseEntity.ok(configuracionSistemaService.restaurarValorDefecto(clave, solicitud));
    }
}
