package mx.unam.dgtic.lashstore.controller.inventario;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoResponseDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.service.inventario.ProductoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Endpoints REST administrativos (CRUD y baja lógica) de productos del catálogo (RF-05).
 * Coexiste con {@link ProductoCatalogoRestController} sobre {@code /api/productos}.
 */
@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
public class ProductoRestController {

    private final ProductoService productoService;

    @GetMapping("/admin")
    public ResponseEntity<List<ProductoResponseDto>> listarAdmin(
            @RequestParam(defaultValue = "false") boolean soloActivos) {
        return ResponseEntity.ok(productoService.obtenerTodosAdmin(soloActivos));
    }

    @GetMapping("/{id}/detalle")
    public ResponseEntity<ProductoResponseDto> obtenerDetalle(@PathVariable Integer id) {
        ProductoResponseDto producto = productoService.buscarDetallePorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", id));
        return ResponseEntity.ok(producto);
    }

    @PostMapping
    public ResponseEntity<ProductoResponseDto> crear(@Valid @RequestBody ProductoRequestDto solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productoService.guardar(solicitud));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductoResponseDto> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody ProductoRequestDto solicitud) {
        return ResponseEntity.ok(productoService.actualizar(id, solicitud));
    }

    @PutMapping(value = "/{id}/imagen", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductoResponseDto> actualizarImagen(
            @PathVariable Integer id,
            @RequestPart("archivo") MultipartFile archivo,
            @RequestParam("idUsuario") Integer idUsuario) {
        return ResponseEntity.ok(productoService.actualizarImagen(id, archivo, idUsuario));
    }

    @DeleteMapping("/{id}/imagen")
    public ResponseEntity<ProductoResponseDto> eliminarImagen(
            @PathVariable Integer id,
            @RequestParam("idUsuario") Integer idUsuario) {
        return ResponseEntity.ok(productoService.eliminarImagen(id, idUsuario));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer id,
            @RequestParam Integer idUsuario) {
        productoService.eliminar(id, idUsuario);
        return ResponseEntity.noContent().build();
    }
}
