package mx.unam.dgtic.lashstore.controller.catalogo;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaResponseDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.service.catalogo.MarcaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * Endpoints REST de administración del catálogo de marcas (RF-05, ADR-004).
 */
@RestController
@RequestMapping("/api/marcas")
@RequiredArgsConstructor
public class MarcaRestController {

    private final MarcaService marcaService;

    @GetMapping
    public ResponseEntity<List<MarcaResponseDto>> listar(
            @RequestParam(defaultValue = "true") boolean soloActivas) {
        return ResponseEntity.ok(marcaService.obtenerTodas(soloActivas));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MarcaResponseDto> obtenerPorId(@PathVariable Integer id) {
        MarcaResponseDto marca = marcaService.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Marca", id));
        return ResponseEntity.ok(marca);
    }

    @PostMapping
    public ResponseEntity<MarcaResponseDto> crear(@Valid @RequestBody MarcaRequestDto solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED).body(marcaService.guardar(solicitud));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MarcaResponseDto> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody MarcaRequestDto solicitud) {
        return ResponseEntity.ok(marcaService.actualizar(id, solicitud));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id,
            @RequestParam Integer idUsuario) {
        marcaService.eliminar(id, idUsuario);
        return ResponseEntity.noContent().build();
    }
}
