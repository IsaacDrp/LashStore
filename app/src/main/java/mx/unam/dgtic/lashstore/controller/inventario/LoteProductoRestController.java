package mx.unam.dgtic.lashstore.controller.inventario;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.inventario.DescuentoUrgenciaRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.LoteAdministracionResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.RecepcionLoteRequestDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.service.inventario.LoteProductoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints REST para recepción directa de lotes, consulta administrativa FEFO/FIFO y
 * descuentos de liquidación en lotes {@code URGENCIA} (RF-06, RF-07, RF-08).
 */
@RestController
@RequiredArgsConstructor
public class LoteProductoRestController {

    private final LoteProductoService loteProductoService;

    @PostMapping("/api/productos/{idProducto}/lotes")
    public ResponseEntity<LoteAdministracionResponseDto> recibirLote(
            @PathVariable Integer idProducto,
            @Valid @RequestBody RecepcionLoteRequestDto solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(loteProductoService.recibirLote(idProducto, solicitud));
    }

    @GetMapping("/api/productos/{idProducto}/lotes")
    public ResponseEntity<List<LoteAdministracionResponseDto>> listarPorProducto(
            @PathVariable Integer idProducto,
            @RequestParam(required = false) String estadoAlerta,
            @RequestParam(defaultValue = "true") boolean incluirAgotados,
            @RequestParam(defaultValue = "true") boolean soloActivos) {
        return ResponseEntity.ok(loteProductoService.listarLotesPorProducto(
                idProducto, estadoAlerta, incluirAgotados, soloActivos));
    }

    @GetMapping("/api/lotes/{idLote}")
    public ResponseEntity<LoteAdministracionResponseDto> obtenerPorId(@PathVariable Integer idLote) {
        LoteAdministracionResponseDto lote = loteProductoService.buscarLotePorId(idLote)
                .orElseThrow(() -> new RecursoNoEncontradoException("Lote", idLote));
        return ResponseEntity.ok(lote);
    }

    @PatchMapping("/api/lotes/{idLote}/descuento-urgencia")
    public ResponseEntity<LoteAdministracionResponseDto> configurarDescuentoUrgencia(
            @PathVariable Integer idLote,
            @Valid @RequestBody DescuentoUrgenciaRequestDto solicitud) {
        return ResponseEntity.ok(loteProductoService.configurarDescuentoUrgencia(idLote, solicitud));
    }

    @DeleteMapping("/api/lotes/{idLote}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Integer idLote,
            @RequestParam Integer idUsuario) {
        loteProductoService.eliminarLote(idLote, idUsuario);
        return ResponseEntity.noContent().build();
    }
}
