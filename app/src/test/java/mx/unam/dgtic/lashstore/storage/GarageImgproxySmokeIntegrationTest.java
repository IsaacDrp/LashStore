package mx.unam.dgtic.lashstore.storage;

import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.config.LashStoreImgproxyProperties;
import mx.unam.dgtic.lashstore.config.LashStoreS3Properties;
import mx.unam.dgtic.lashstore.config.S3Config;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prueba de humo E2E condicional contra Garage (S3) e imgproxy reales cuando {@code S3_ACCESS_KEY}
 * está presente en el entorno de ejecución.
 */
@Slf4j
@SpringBootTest(classes = {S3Config.class, ImgproxyUrlSigner.class})
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "S3_ACCESS_KEY", matches = ".+")
@Order(5)
@DisplayName("Humo E2E condicional: subida real a Garage y URL firmada imgproxy")
class GarageImgproxySmokeIntegrationTest {

    private static final byte[] PNG_1X1 = new byte[] {
            (byte) 0x89, (byte) 0x50, (byte) 0x4E, (byte) 0x47, (byte) 0x0D, (byte) 0x0A, (byte) 0x1A, (byte) 0x0A,
            (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x0D, (byte) 0x49, (byte) 0x48, (byte) 0x44, (byte) 0x52,
            (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x01, (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x01,
            (byte) 0x08, (byte) 0x02, (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x90, (byte) 0x77, (byte) 0x53,
            (byte) 0xDE, (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x0C, (byte) 0x49, (byte) 0x44, (byte) 0x41,
            (byte) 0x54, (byte) 0x78, (byte) 0x9C, (byte) 0x63, (byte) 0xF8, (byte) 0xFF, (byte) 0xFF, (byte) 0x3F,
            (byte) 0x00, (byte) 0x05, (byte) 0xFE, (byte) 0x02, (byte) 0xFE, (byte) 0x0D, (byte) 0xEF, (byte) 0x46,
            (byte) 0xB8, (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x49, (byte) 0x45, (byte) 0x4E,
            (byte) 0x44, (byte) 0xAE, (byte) 0x42, (byte) 0x60, (byte) 0x82
    };

    @Autowired
    private LashStoreS3Properties s3Properties;

    @Autowired
    private LashStoreImgproxyProperties imgproxyProperties;

    @Autowired
    private S3Client s3Client;

    @Autowired
    private ImgproxyUrlSigner imgproxyUrlSigner;

    @Test
    @DisplayName("Sube PNG 1x1 a Garage, verifica HeadObject, valida imgproxy si responde y limpia el objeto")
    void subeVerificaImgproxyYLimpiarObjeto() throws InterruptedException {
        String bucket = s3Properties.bucket();
        String objectKey = "smoke/test-" + UUID.randomUUID() + ".png";

        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(objectKey)
                            .contentType("image/png")
                            .contentLength((long) PNG_1X1.length)
                            .build(),
                    RequestBody.fromBytes(PNG_1X1)
            );

            HeadObjectResponse head = s3Client.headObject(
                    HeadObjectRequest.builder()
                            .bucket(bucket)
                            .key(objectKey)
                            .build()
            );
            assertThat(head.contentLength()).isEqualTo(PNG_1X1.length);
            assertThat(head.contentType()).contains("image/png");

            String urlImgproxy = imgproxyUrlSigner.generarUrlWebpFirmada(bucket, objectKey);
            assertThat(urlImgproxy).contains(objectKey);

            validarImgproxySiDisponible(urlImgproxy);
        } finally {
            try {
                s3Client.deleteObject(
                        DeleteObjectRequest.builder()
                                .bucket(bucket)
                                .key(objectKey)
                                .build()
                );
            } catch (Exception ex) {
                log.warn("No se pudo limpiar el objeto smoke '{}' en bucket '{}': {}",
                        objectKey, bucket, ex.getMessage());
            }
        }
    }

    private void validarImgproxySiDisponible(String urlImgproxy) throws InterruptedException {
        String baseUrl = imgproxyProperties.baseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            log.info("IMGPROXY_BASE_URL no configurado; se omite verificación HTTP de imgproxy.");
            return;
        }

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlImgproxy))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        try {
            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Content-Type"))
                    .isPresent()
                    .get()
                    .asString()
                    .contains("image/webp");
            assertThat(response.body()).isNotEmpty();
        } catch (IOException ex) {
            log.warn("imgproxy en '{}' no respondió durante la prueba smoke ({}); verificación S3 completada.",
                    baseUrl, ex.getMessage());
        }
    }
}
