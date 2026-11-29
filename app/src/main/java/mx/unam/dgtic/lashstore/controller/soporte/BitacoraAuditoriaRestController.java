package mx.unam.dgtic.lashstore.controller.soporte;

import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraEventoResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.PaginaResponseDto;
import mx.unam.dgtic.lashstore.service.soporte.BitacoraAuditoriaService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * Endpoints REST para la consulta paginada y filtrable de la bitácora inmutable de auditoría
 * (RF-04, BR-15).
 */
@RestController
@RequestMapping("/api/bitacora")
@RequiredArgsConstructor
public class BitacoraAuditoriaRestController {

    private final BitacoraAuditoriaService bitacoraAuditoriaService;

    @GetMapping
    public ResponseEntity<PaginaResponseDto<BitacoraEventoResponseDto>> listar(
            @RequestParam(required = false) String modulo,
            @RequestParam(required = false) Integer idUsuario,
            @RequestParam(required = false) String accion,
            @RequestParam(required = false) String entidadAfectada,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaDesde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaHasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return ResponseEntity.ok(bitacoraAuditoriaService.consultarEventos(
                modulo,
                idUsuario,
                accion,
                entidadAfectada,
                fechaDesde,
                fechaHasta,
                pagina,
                tamano
        ));
    }
}
