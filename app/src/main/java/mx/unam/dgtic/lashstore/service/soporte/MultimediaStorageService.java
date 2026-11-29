package mx.unam.dgtic.lashstore.service.soporte;

import mx.unam.dgtic.lashstore.dto.soporte.ArchivoMultimediaResponseDto;
import org.springframework.web.multipart.MultipartFile;

/**
 * Servicio para carga y verificación de evidencias multimedia en almacenamiento compatible con S3
 * y generación de URLs firmadas para imgproxy.
 */
public interface MultimediaStorageService {

    /**
     * Sube una imagen al almacenamiento S3, verifica su existencia con {@code headObject},
     * genera la URL de imgproxy y, cuando {@code idMerma} está presente, persiste el registro
     * en {@code evidencia_archivo}.
     */
    ArchivoMultimediaResponseDto subirImagenPrueba(
            MultipartFile archivo,
            Integer idUsuario,
            String descripcion,
            Integer idMerma
    );
}
