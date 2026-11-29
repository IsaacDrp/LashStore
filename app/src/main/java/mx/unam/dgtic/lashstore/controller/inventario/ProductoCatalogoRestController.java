package mx.unam.dgtic.lashstore.controller.inventario;

import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoCatalogoDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.service.inventario.CatalogoInventarioService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints REST de consulta del catálogo de productos y disponibilidad vendible por lote.
 */
@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
public class ProductoCatalogoRestController {

    private final CatalogoInventarioService catalogoInventarioService;

    @GetMapping
    public ResponseEntity<List<ProductoCatalogoDto>> listar(
            @RequestParam(required = false) String codigoBarras) {
        if (codigoBarras != null && !codigoBarras.isBlank()) {
            List<ProductoCatalogoDto> resultado = catalogoInventarioService
                    .buscarPorCodigoBarras(codigoBarras)
                    .map(List::of)
                    .orElseGet(List::of);
            return ResponseEntity.ok(resultado);
        }
        return ResponseEntity.ok(catalogoInventarioService.obtenerTodos());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductoCatalogoDto> obtenerPorId(@PathVariable Integer id) {
        ProductoCatalogoDto producto = catalogoInventarioService.buscarPorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", id));
        return ResponseEntity.ok(producto);
    }

    @GetMapping("/codigo-barras/{codigoBarras}")
    public ResponseEntity<ProductoCatalogoDto> obtenerPorCodigoBarras(@PathVariable String codigoBarras) {
        ProductoCatalogoDto producto = catalogoInventarioService.buscarPorCodigoBarras(codigoBarras)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Producto no encontrado con código de barras: " + codigoBarras));
        return ResponseEntity.ok(producto);
    }
}
