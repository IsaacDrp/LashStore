package mx.unam.dgtic.lashstore.dto.soporte;

/**
 * Respuesta devuelta al cargar una imagen hacia el almacenamiento S3 y generar su URL procesada en imgproxy.
 */
public record ArchivoMultimediaResponseDto(
        String objectKey,
        String bucket,
        String nombreOriginal,
        String mimeType,
        long tamanoBytes,
        String hashSha256,
        String urlImgproxy,
        Integer idEvidenciaArchivo
) {
}
