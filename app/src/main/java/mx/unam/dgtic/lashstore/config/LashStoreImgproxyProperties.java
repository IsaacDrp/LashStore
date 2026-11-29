package mx.unam.dgtic.lashstore.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades tipadas para la generación de URLs firmadas de procesamiento de imágenes en imgproxy.
 */
@ConfigurationProperties(prefix = "lashstore.imgproxy")
public record LashStoreImgproxyProperties(
        String baseUrl,
        String keyHex,
        String saltHex,
        String pathPrefix
) {
}
