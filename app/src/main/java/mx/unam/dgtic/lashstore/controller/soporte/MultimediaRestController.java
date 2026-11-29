package mx.unam.dgtic.lashstore.controller.soporte;

import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.dto.soporte.ArchivoMultimediaResponseDto;
import mx.unam.dgtic.lashstore.service.soporte.MultimediaStorageService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Endpoints REST para carga de imágenes y pruebas de integración con almacenamiento S3 e imgproxy.
 */
@RestController
@RequestMapping("/api/multimedia")
@RequiredArgsConstructor
public class MultimediaRestController {

    private final MultimediaStorageService multimediaStorageService;

    /**
     * Sube una imagen de prueba hacia el almacenamiento S3 y opcionalmente la registra como evidencia
     * de una merma existente cuando se proporciona {@code idMerma}.
     */
    @PostMapping(value = "/prueba", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ArchivoMultimediaResponseDto> subirImagenPrueba(
            @RequestPart("archivo") MultipartFile archivo,
            @RequestParam("idUsuario") Integer idUsuario,
            @RequestParam(value = "descripcion", required = false) String descripcion,
            @RequestParam(value = "idMerma", required = false) Integer idMerma) {
        ArchivoMultimediaResponseDto respuesta = multimediaStorageService.subirImagenPrueba(
                archivo,
                idUsuario,
                descripcion,
                idMerma
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }
}
