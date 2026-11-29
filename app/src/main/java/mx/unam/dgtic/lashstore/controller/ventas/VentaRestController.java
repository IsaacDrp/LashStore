package mx.unam.dgtic.lashstore.controller.ventas;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.ventas.VentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaResponseDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.service.ventas.VentaDirectaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints REST para registro de ventas directas en mostrador y consulta por folio.
 */
@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
public class VentaRestController {

    private final VentaDirectaService ventaDirectaService;

    @PostMapping("/directas")
    public ResponseEntity<VentaResponseDto> liquidarVentaDirecta(
            @Valid @RequestBody VentaDirectaRequestDto solicitud) {
        VentaResponseDto venta = ventaDirectaService.liquidarVentaDirecta(solicitud);
        return ResponseEntity.status(HttpStatus.CREATED).body(venta);
    }

    @GetMapping("/{folio}")
    public ResponseEntity<VentaResponseDto> obtenerPorFolio(@PathVariable String folio) {
        VentaResponseDto venta = ventaDirectaService.buscarPorFolio(folio)
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta", folio));
        return ResponseEntity.ok(venta);
    }
}
