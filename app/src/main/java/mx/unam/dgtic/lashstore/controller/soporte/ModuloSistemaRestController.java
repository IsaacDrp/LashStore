package mx.unam.dgtic.lashstore.controller.soporte;

import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.soporte.ModuloSistemaDto;
import mx.unam.dgtic.lashstore.service.soporte.ConfiguracionSistemaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoint REST de consulta del catálogo de módulos administrables ({@code modulo_sistema}).
 */
@RestController
@RequestMapping("/api/modulos")
@RequiredArgsConstructor
public class ModuloSistemaRestController {

    private final ConfiguracionSistemaService configuracionSistemaService;

    @GetMapping
    public ResponseEntity<List<ModuloSistemaDto>> listar() {
        return ResponseEntity.ok(configuracionSistemaService.listarModulos());
    }
}
