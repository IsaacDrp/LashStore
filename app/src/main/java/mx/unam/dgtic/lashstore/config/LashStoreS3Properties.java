package mx.unam.dgtic.lashstore.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades tipadas para el almacenamiento de evidencias compatible con S3 (Garage).
 */
@ConfigurationProperties(prefix = "lashstore.s3")
public record LashStoreS3Properties(
        String endpoint,
        String region,
        String bucket,
        String accessKey,
        String secretKey
) {
}
