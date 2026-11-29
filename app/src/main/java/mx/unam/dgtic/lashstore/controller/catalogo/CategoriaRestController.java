package mx.unam.dgtic.lashstore.controller.catalogo;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaResponseDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.service.catalogo.CategoriaService;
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
 * Endpoints REST de administración del catálogo de categorías (RF-05).
 */
@RestController
@RequestMapping("/api/categorias")
@RequiredArgsConstructor
public class CategoriaRestController {

    private final CategoriaService categoriaService;

    @GetMapping
    public ResponseEntity<List<CategoriaResponseDto>> listar(
            @RequestParam(defaultValue = "true") boolean soloActivas) {
        return ResponseEntity.ok(categoriaService.obtenerTodas(soloActivas));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CategoriaResponseDto> obtenerPorId(@PathVariable Integer id) {
        CategoriaResponseDto categoria = categoriaService.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Categoría", id));
        return ResponseEntity.ok(categoria);
    }

    @PostMapping
    public ResponseEntity<CategoriaResponseDto> crear(@Valid @RequestBody CategoriaRequestDto solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoriaService.guardar(solicitud));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CategoriaResponseDto> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody CategoriaRequestDto solicitud) {
        return ResponseEntity.ok(categoriaService.actualizar(id, solicitud));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id,
            @RequestParam Integer idUsuario) {
        categoriaService.eliminar(id, idUsuario);
        return ResponseEntity.noContent().build();
    }
}
