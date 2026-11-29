package mx.unam.dgtic.lashstore.storage;

import mx.unam.dgtic.lashstore.config.LashStoreImgproxyProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas unitarias puras (sin BD ni contenedores) para el cálculo SHA-256 y la firma HMAC de imgproxy.
 */
@Order(0)
@DisplayName("Unitaria: cálculo SHA-256 y firma HMAC de imgproxy")
class ImgproxyUrlSignerTest {

    private static final String KEY_HEX_VECTOR = "736563726574";
    private static final String SALT_HEX_VECTOR = "68656c6c6f";
    private static final String BUCKET = "lash-store-evidencias";
    private static final String OBJECT_KEY = "smoke/test.png";
    private static final String RUTA_ESPERADA =
            "/rs:fit:1080:1080/f:webp/plain/s3://lash-store-evidencias/smoke/test.png";
    private static final String FIRMA_ESPERADA = "Vv9TOPLiuEZp8ZH5An-4eSIUcMdLhMOk23YTYYN6ItY";

    @Test
    @DisplayName("Calcula SHA-256 hexadecimal en minúsculas contra vectores conocidos")
    void calculaSha256HexConocido() {
        var signer = new ImgproxyUrlSigner(new LashStoreImgproxyProperties(
                "http://localhost:8493", "", "", ""));

        assertThat(signer.calcularSha256Hex(new byte[0]))
                .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
        assertThat(signer.calcularSha256Hex("abc".getBytes(StandardCharsets.UTF_8)))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
                .hasSize(64);
    }

    @Test
    @DisplayName("Rechaza contenido nulo al calcular SHA-256")
    void rechazaContenidoNuloSha256() {
        var signer = new ImgproxyUrlSigner(new LashStoreImgproxyProperties(
                "http://localhost:8493", "", "", ""));

        assertThatThrownBy(() -> signer.calcularSha256Hex(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SHA-256");
    }

    @Test
    @DisplayName("Genera firma HMAC-SHA256 Base64 URL sin padding con el vector conocido de imgproxy")
    void generaUrlWebpFirmadaConVectorConocido() {
        var signer = new ImgproxyUrlSigner(new LashStoreImgproxyProperties(
                "http://localhost:8493",
                KEY_HEX_VECTOR,
                SALT_HEX_VECTOR,
                ""));

        String url = signer.generarUrlWebpFirmada(BUCKET, OBJECT_KEY);

        assertThat(url)
                .isEqualTo("http://localhost:8493/" + FIRMA_ESPERADA + RUTA_ESPERADA)
                .doesNotContain("=");
    }

    @Test
    @DisplayName("Usa /insecure cuando keyHex y saltHex están vacíos y normaliza baseUrl y pathPrefix")
    void usaModoInsecureYNormalizaBaseUrlYPathPrefix() {
        var signer = new ImgproxyUrlSigner(new LashStoreImgproxyProperties(
                "  http://localhost:8493/// ",
                "   ",
                "",
                " /imgproxy/ "));

        String url = signer.generarUrlWebpFirmada(BUCKET, OBJECT_KEY);

        assertThat(url)
                .isEqualTo("http://localhost:8493/imgproxy/insecure" + RUTA_ESPERADA);
    }

    @Test
    @DisplayName("Usa /insecure cuando falta keyHex o saltHex y normaliza pathPrefix sin barra inicial")
    void usaModoInsecureCuandoFaltaSaltYNormalizaPrefix() {
        var signer = new ImgproxyUrlSigner(new LashStoreImgproxyProperties(
                "https://cdn.lashstore.mx/",
                KEY_HEX_VECTOR,
                null,
                "media/"));

        String url = signer.generarUrlWebpFirmada(BUCKET, OBJECT_KEY);

        assertThat(url)
                .isEqualTo("https://cdn.lashstore.mx/media/insecure" + RUTA_ESPERADA);
    }

    @Test
    @DisplayName("Normaliza baseUrl y pathPrefix también en URLs firmadas con HMAC")
    void normalizaBaseUrlYPathPrefixEnUrlFirmada() {
        var signer = new ImgproxyUrlSigner(new LashStoreImgproxyProperties(
                "https://cdn.lashstore.mx///",
                KEY_HEX_VECTOR,
                SALT_HEX_VECTOR,
                "/imgproxy/v1/"));

        String url = signer.generarUrlWebpFirmada(BUCKET, OBJECT_KEY);

        assertThat(url)
                .isEqualTo("https://cdn.lashstore.mx/imgproxy/v1/" + FIRMA_ESPERADA + RUTA_ESPERADA);
    }

    @Test
    @DisplayName("Rechaza bucket u objectKey vacíos y llaves hexadecimales inválidas")
    void rechazaParametrosInvalidosOLlavesHexInvalidas() {
        var signerValido = new ImgproxyUrlSigner(new LashStoreImgproxyProperties(
                "http://localhost:8493", "", "", ""));

        assertThatThrownBy(() -> signerValido.generarUrlWebpFirmada(" ", OBJECT_KEY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> signerValido.generarUrlWebpFirmada(BUCKET, ""))
                .isInstanceOf(IllegalArgumentException.class);

        var signerHexInvalido = new ImgproxyUrlSigner(new LashStoreImgproxyProperties(
                "http://localhost:8493", "ZZZZ", SALT_HEX_VECTOR, ""));
        assertThatThrownBy(() -> signerHexInvalido.generarUrlWebpFirmada(BUCKET, OBJECT_KEY))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("hexadecimales");
    }
}
