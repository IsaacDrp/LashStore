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

    /**
     * Sube una imagen al almacenamiento S3 bajo el prefijo de carpeta indicado (ej. {@code productos})
     * y devuelve la llave {@code objectKey} verificada.
     */
    String subirObjetoImagen(MultipartFile archivo, String carpeta);

    /**
     * Construye al vuelo la URL firmada de imgproxy (WebP) a partir del {@code objectKey} guardado en BD.
     * Devuelve {@code null} si {@code objectKey} está vacío.
     */
    String resolverUrlImagen(String objectKey);

    /**
     * Elimina de forma segura un objeto previo en S3 al reemplazar o quitar una imagen,
     * registrando advertencia sin abortar la transacción si falla.
     */
    void eliminarObjetoSilencioso(String objectKey);
}
