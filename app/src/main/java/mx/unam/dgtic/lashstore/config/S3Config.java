package mx.unam.dgtic.lashstore.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

/**
 * Configuración de propiedades de almacenamiento multimedia y del cliente S3 compatible con Garage v2.
 */
@Configuration
@EnableConfigurationProperties({LashStoreS3Properties.class, LashStoreImgproxyProperties.class})
public class S3Config {

    @Bean
    public S3Client s3Client(LashStoreS3Properties props) {
        String accessKey = safeKey(props.accessKey());
        String secretKey = safeKey(props.secretKey());

        // AwsBasicCredentials.create(...) rechaza cadenas vacías; cuando faltan credenciales en pruebas
        // se desactiva la validación temprana para permitir levantar el contexto sin secretos configurados.
        AwsBasicCredentials credentials = (!accessKey.isEmpty() && !secretKey.isEmpty())
                ? AwsBasicCredentials.create(accessKey, secretKey)
                : AwsBasicCredentials.builder()
                        .accessKeyId(accessKey)
                        .secretAccessKey(secretKey)
                        .validateCredentials(false)
                        .build();

        return S3Client.builder()
                .endpointOverride(URI.create(props.endpoint()))
                .region(Region.of(props.region()))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .chunkedEncodingEnabled(false)
                        .build())
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .credentialsProvider(StaticCredentialsProvider.create(credentials))
                .build();
    }

    private static String safeKey(String value) {
        return (value == null || value.isBlank()) ? "" : value.trim();
    }
}
