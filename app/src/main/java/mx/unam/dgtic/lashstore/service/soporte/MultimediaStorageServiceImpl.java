package mx.unam.dgtic.lashstore.service.soporte;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.config.LashStoreS3Properties;
import mx.unam.dgtic.lashstore.domain.inventario.Merma;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.domain.soporte.EvidenciaArchivo;
import mx.unam.dgtic.lashstore.dto.soporte.ArchivoMultimediaResponseDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.repository.inventario.MermaRepository;
import mx.unam.dgtic.lashstore.repository.seguridad.UsuarioRepository;
import mx.unam.dgtic.lashstore.repository.soporte.EvidenciaArchivoRepository;
import mx.unam.dgtic.lashstore.storage.ImgproxyUrlSigner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Implementación de carga multimedia hacia Garage/S3, verificación inmediata por {@code headObject},
 * generación de URLs firmadas para imgproxy y registro condicional en {@code evidencia_archivo}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MultimediaStorageServiceImpl implements MultimediaStorageService {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");
    private static final DateTimeFormatter FORMATO_ANIO_MES = DateTimeFormatter.ofPattern("yyyy/MM");
    private static final Set<String> MIME_PERMITIDOS = Set.of("image/jpeg", "image/png", "image/webp");
    private static final Pattern PATRON_NO_SEGURO = Pattern.compile("[^a-zA-Z0-9._-]+");
    private static final Pattern PATRON_ALFANUM = Pattern.compile("[a-zA-Z0-9]");

    private static final String NOMBRE_FALLBACK = "imagen.bin";
    private static final int MAX_OBJECT_KEY = 255;
    private static final int MAX_URL_IMGPROXY = 500;
    private static final int MAX_NOMBRE_ORIGINAL = 150;
    private static final int MAX_DESCRIPCION = 250;

    private final S3Client s3Client;
    private final LashStoreS3Properties s3Properties;
    private final ImgproxyUrlSigner imgproxyUrlSigner;
    private final EvidenciaArchivoRepository evidenciaArchivoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MermaRepository mermaRepository;

    @Override
    @Transactional
    public ArchivoMultimediaResponseDto subirImagenPrueba(
            MultipartFile archivo,
            Integer idUsuario,
            String descripcion,
            Integer idMerma) {
        if (archivo == null || archivo.isEmpty()) {
            throw new IllegalArgumentException("El archivo de imagen es obligatorio");
        }

        String mimeType = normalizarMimeType(archivo.getContentType());
        if (!MIME_PERMITIDOS.contains(mimeType)) {
            throw new IllegalArgumentException(
                    "Tipo de archivo no permitido; solo se aceptan image/jpeg, image/png o image/webp");
        }

        String descripcionNormalizada = normalizarDescripcion(descripcion);
        Usuario usuario = validarUsuarioActivo(idUsuario);
        Merma merma = validarMermaOpcional(idMerma);
        String bucket = obtenerBucketConfigurado();

        byte[] bytes = leerBytes(archivo);
        if (bytes.length == 0) {
            throw new IllegalArgumentException("El archivo de imagen es obligatorio");
        }

        String hashSha256 = imgproxyUrlSigner.calcularSha256Hex(bytes);
        String nombreBase = extraerNombreBase(archivo.getOriginalFilename());
        String nombreOriginal = truncarConservandoExtension(nombreBase, MAX_NOMBRE_ORIGINAL);
        String objectKey = construirObjectKey(nombreBase, idMerma != null);

        subirYVerificarObjeto(bucket, objectKey, mimeType, bytes);

        String urlImgproxy = imgproxyUrlSigner.generarUrlWebpFirmada(bucket, objectKey);
        if (urlImgproxy == null || urlImgproxy.length() > MAX_URL_IMGPROXY) {
            throw new IllegalStateException(
                    "La URL de imgproxy generada excede el máximo permitido de " + MAX_URL_IMGPROXY + " caracteres");
        }

        Integer idEvidenciaArchivo = null;
        if (merma != null) {
            EvidenciaArchivo evidencia = new EvidenciaArchivo();
            evidencia.setMerma(merma);
            evidencia.setDevolucionVenta(null);
            evidencia.setUsuarioCarga(usuario);
            evidencia.setObjectKey(objectKey);
            evidencia.setUrlImgproxy(urlImgproxy);
            evidencia.setNombreOriginal(nombreOriginal);
            evidencia.setMimeType(mimeType);
            evidencia.setTamanoBytes((long) bytes.length);
            evidencia.setHashSha256(hashSha256);
            evidencia.setDescripcion(descripcionNormalizada);
            idEvidenciaArchivo = evidenciaArchivoRepository.save(evidencia).getId();
            log.info("Evidencia {} registrada para merma {} con llave '{}'",
                    idEvidenciaArchivo, idMerma, objectKey);
        } else {
            log.info("Imagen smoke cargada en bucket '{}' con llave '{}'", bucket, objectKey);
        }

        return new ArchivoMultimediaResponseDto(
                objectKey,
                bucket,
                nombreOriginal,
                mimeType,
                bytes.length,
                hashSha256,
                urlImgproxy,
                idEvidenciaArchivo
        );
    }

    @Override
    public String subirObjetoImagen(MultipartFile archivo, String carpeta) {
        if (archivo == null || archivo.isEmpty()) {
            throw new IllegalArgumentException("El archivo de imagen es obligatorio");
        }

        String mimeType = normalizarMimeType(archivo.getContentType());
        if (!MIME_PERMITIDOS.contains(mimeType)) {
            throw new IllegalArgumentException(
                    "Tipo de archivo no permitido; solo se aceptan image/jpeg, image/png o image/webp");
        }

        String bucket = obtenerBucketConfigurado();
        byte[] bytes = leerBytes(archivo);
        if (bytes.length == 0) {
            throw new IllegalArgumentException("El archivo de imagen es obligatorio");
        }

        String carpetaSegura = (carpeta == null || carpeta.isBlank()) ? "productos" : carpeta.trim();
        String nombreBase = extraerNombreBase(archivo.getOriginalFilename());
        String objectKey = construirObjectKeyEnCarpeta(nombreBase, carpetaSegura);

        subirYVerificarObjeto(bucket, objectKey, mimeType, bytes);
        log.info("Imagen cargada en bucket '{}' con llave '{}'", bucket, objectKey);
        return objectKey;
    }

    @Override
    public String resolverUrlImagen(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return null;
        }
        String bucket = s3Properties.bucket();
        if (bucket == null || bucket.isBlank()) {
            return null;
        }
        return imgproxyUrlSigner.generarUrlWebpFirmada(bucket.trim(), objectKey.trim());
    }

    @Override
    public void eliminarObjetoSilencioso(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        String bucket = s3Properties.bucket();
        if (bucket == null || bucket.isBlank()) {
            return;
        }
        try {
            s3Client.deleteObject(
                    DeleteObjectRequest.builder()
                            .bucket(bucket.trim())
                            .key(objectKey.trim())
                            .build()
            );
            log.info("Objeto previo '{}' eliminado del bucket '{}'", objectKey, bucket);
        } catch (SdkException ex) {
            log.warn("No se pudo eliminar el objeto previo '{}' en bucket '{}': {}",
                    objectKey, bucket, ex.getMessage());
        }
    }

    private Usuario validarUsuarioActivo(Integer idUsuario) {
        if (idUsuario == null) {
            throw new IllegalArgumentException("El identificador del usuario es obligatorio");
        }
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", idUsuario));
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new ReglaNegocioException("El usuario con identificador " + idUsuario + " se encuentra inactivo");
        }
        return usuario;
    }

    private Merma validarMermaOpcional(Integer idMerma) {
        if (idMerma == null) {
            return null;
        }
        return mermaRepository.findById(idMerma)
                .orElseThrow(() -> new RecursoNoEncontradoException("Merma", idMerma));
    }

    private String obtenerBucketConfigurado() {
        String bucket = s3Properties.bucket();
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalStateException("El bucket S3 no está configurado en lashstore.s3.bucket");
        }
        return bucket.trim();
    }

    private void subirYVerificarObjeto(String bucket, String objectKey, String mimeType, byte[] bytes) {
        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(objectKey)
                            .contentType(mimeType)
                            .contentLength((long) bytes.length)
                            .build(),
                    RequestBody.fromBytes(bytes)
            );
            s3Client.headObject(
                    HeadObjectRequest.builder()
                            .bucket(bucket)
                            .key(objectKey)
                            .build()
            );
        } catch (SdkException ex) {
            log.error("Error al almacenar o verificar el objeto '{}' en el bucket '{}'", objectKey, bucket, ex);
            throw ex;
        }
    }

    private static byte[] leerBytes(MultipartFile archivo) {
        try {
            return archivo.getBytes();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo leer el contenido del archivo de imagen", ex);
        }
    }

    private static String normalizarMimeType(String contentType) {
        if (contentType == null) {
            return "";
        }
        int puntoYComa = contentType.indexOf(';');
        String base = puntoYComa >= 0 ? contentType.substring(0, puntoYComa) : contentType;
        return base.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizarDescripcion(String descripcion) {
        if (descripcion == null) {
            return "";
        }
        String limpia = descripcion.trim();
        if (limpia.length() > MAX_DESCRIPCION) {
            throw new IllegalArgumentException(
                    "La descripción no puede exceder " + MAX_DESCRIPCION + " caracteres");
        }
        return limpia;
    }

    private static String extraerNombreBase(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return NOMBRE_FALLBACK;
        }
        String limpio = originalFilename.trim();
        int ultimoSeparador = Math.max(limpio.lastIndexOf('/'), limpio.lastIndexOf('\\'));
        String base = ultimoSeparador >= 0 ? limpio.substring(ultimoSeparador + 1).trim() : limpio;
        return base.isEmpty() ? NOMBRE_FALLBACK : base;
    }

    private static String construirObjectKey(String nombreBase, boolean esMerma) {
        return construirObjectKeyEnCarpeta(nombreBase, esMerma ? "mermas" : "smoke");
    }

    private static String construirObjectKeyEnCarpeta(String nombreBase, String carpeta) {
        String prefijo = carpeta
                + "/"
                + LocalDate.now(ZONA_MEXICO).format(FORMATO_ANIO_MES)
                + "/"
                + UUID.randomUUID()
                + "-";
        // Limita el segmento de nombre a <= 150 para mantener objectKey <= 255 y urlImgproxy <= 500
        int maxNombre = Math.min(MAX_OBJECT_KEY - prefijo.length(), MAX_NOMBRE_ORIGINAL);
        String nombreSanitizado = sanitizarNombreArchivo(nombreBase);
        return prefijo + truncarConservandoExtension(nombreSanitizado, maxNombre);
    }

    private static String sanitizarNombreArchivo(String nombreBase) {
        String sanitizado = PATRON_NO_SEGURO.matcher(nombreBase).replaceAll("_");
        if (sanitizado.isEmpty() || !PATRON_ALFANUM.matcher(sanitizado).find()) {
            return NOMBRE_FALLBACK;
        }
        if (sanitizado.startsWith(".")) {
            sanitizado = "f" + sanitizado;
        }
        return sanitizado;
    }

    private static String truncarConservandoExtension(String nombre, int maxLen) {
        if (nombre.length() <= maxLen) {
            return nombre;
        }
        int ultimoPunto = nombre.lastIndexOf('.');
        if (ultimoPunto > 0 && ultimoPunto < nombre.length() - 1) {
            String extension = nombre.substring(ultimoPunto);
            if (extension.length() <= 10 && extension.length() < maxLen) {
                int maxBase = maxLen - extension.length();
                return cortarSinDividirSubrogado(nombre, maxBase) + extension;
            }
        }
        return cortarSinDividirSubrogado(nombre, maxLen);
    }

    private static String cortarSinDividirSubrogado(String texto, int maxLen) {
        if (texto.length() <= maxLen) {
            return texto;
        }
        int fin = maxLen;
        if (fin > 0 && Character.isHighSurrogate(texto.charAt(fin - 1))) {
            fin--;
        }
        return texto.substring(0, fin);
    }
}
