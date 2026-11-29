package mx.unam.dgtic.lashstore.storage;

import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.config.LashStoreImgproxyProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Generador de huellas SHA-256 y URLs firmadas con HMAC-SHA256 para el procesamiento de imágenes en imgproxy.
 */
@Component
@RequiredArgsConstructor
public class ImgproxyUrlSigner {

    private static final String ALGORITMO_SHA256 = "SHA-256";
    private static final String ALGORITMO_HMAC_SHA256 = "HmacSHA256";
    private static final HexFormat HEX = HexFormat.of();

    private final LashStoreImgproxyProperties props;

    /**
     * Calcula el resumen SHA-256 en formato hexadecimal de 64 caracteres en minúsculas.
     */
    public String calcularSha256Hex(byte[] contenido) {
        if (contenido == null) {
            throw new IllegalArgumentException("El contenido para calcular el hash SHA-256 es obligatorio");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITMO_SHA256);
            return HEX.formatHex(digest.digest(contenido));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Algoritmo SHA-256 no disponible en la JVM", ex);
        }
    }

    /**
     * Construye la URL de imgproxy con ajuste {@code 1080x1080} y formato WebP sobre el objeto S3.
     * Firma la ruta con HMAC-SHA256 cuando {@code keyHex} y {@code saltHex} tienen texto;
     * en caso contrario utiliza la ruta {@code /insecure}.
     */
    public String generarUrlWebpFirmada(String bucket, String objectKey) {
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalArgumentException("El bucket S3 es obligatorio para generar la URL de imgproxy");
        }
        if (objectKey == null || objectKey.isBlank()) {
            throw new IllegalArgumentException("La llave del objeto S3 es obligatoria para generar la URL de imgproxy");
        }

        String path = "/rs:fit:1080:1080/f:webp/plain/s3://" + bucket.trim() + "/" + objectKey;
        String base = normalizarBaseUrl(props.baseUrl()) + normalizarPathPrefix(props.pathPrefix());

        if (tieneTexto(props.keyHex()) && tieneTexto(props.saltHex())) {
            String firma = firmarRuta(path, props.keyHex().trim(), props.saltHex().trim());
            return base + "/" + firma + path;
        }
        return base + "/insecure" + path;
    }

    private String firmarRuta(String path, String keyHex, String saltHex) {
        byte[] keyBytes;
        byte[] saltBytes;
        try {
            keyBytes = HEX.parseHex(keyHex);
            saltBytes = HEX.parseHex(saltHex);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Las llaves hexadecimales configuradas para imgproxy son inválidas", ex);
        }

        try {
            Mac mac = Mac.getInstance(ALGORITMO_HMAC_SHA256);
            mac.init(new SecretKeySpec(keyBytes, ALGORITMO_HMAC_SHA256));
            mac.update(saltBytes);
            byte[] hmacBytes = mac.doFinal(path.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hmacBytes);
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("No se pudo firmar la URL de imgproxy con HmacSHA256", ex);
        }
    }

    private static String normalizarBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "";
        }
        String limpio = baseUrl.trim();
        while (limpio.endsWith("/")) {
            limpio = limpio.substring(0, limpio.length() - 1);
        }
        return limpio;
    }

    private static String normalizarPathPrefix(String pathPrefix) {
        if (pathPrefix == null || pathPrefix.isBlank()) {
            return "";
        }
        String limpio = pathPrefix.trim();
        while (limpio.startsWith("/")) {
            limpio = limpio.substring(1);
        }
        while (limpio.endsWith("/")) {
            limpio = limpio.substring(0, limpio.length() - 1);
        }
        return limpio.isEmpty() ? "" : "/" + limpio;
    }

    private static boolean tieneTexto(String valor) {
        return valor != null && !valor.isBlank();
    }
}
