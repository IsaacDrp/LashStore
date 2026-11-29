package mx.unam.dgtic.lashstore.controller;

import mx.unam.dgtic.lashstore.dto.ventas.LineaVentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.soporte.PruebaIntegracionMariaDb;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas integradas extremo a extremo de la capa REST con {@link MockMvc} contra MariaDB real
 * ({@code lash_store_test}) y {@link S3Client} simulado.
 */
@PruebaIntegracionMariaDb
@AutoConfigureMockMvc
@Order(4)
@DisplayName("API REST integrada (MockMvc + MariaDB): Walking Skeleton")
class WalkingSkeletonRestIntegrationTest {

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
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private S3Client s3Client;

    @Test
    @DisplayName("GET /api/productos devuelve los 3 productos semilla desde MariaDB")
    void listarProductosContraMariaDb() throws Exception {
        mockMvc.perform(get("/api/productos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].idProducto").value(1))
                .andExpect(jsonPath("$[0].loteSugerido.codigoLote").value("LOT-2026-02"));
    }

    @Test
    @DisplayName("GET /api/productos/1 devuelve detalle con lote FEFO en URGENCIA")
    void obtenerProducto1ContraMariaDb() throws Exception {
        mockMvc.perform(get("/api/productos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoBarras").value("7501234567890"))
                .andExpect(jsonPath("$.stockVendible").value(19))
                .andExpect(jsonPath("$.loteSugerido.codigoLote").value("LOT-2026-02"))
                .andExpect(jsonPath("$.loteSugerido.codigoEstadoAlerta").value("URGENCIA"))
                .andExpect(jsonPath("$.loteSugerido.precioNetoUnitario").value(297.50));
    }

    @Test
    @DisplayName("GET /api/productos/9999 devuelve 404 Not Found")
    void obtenerProductoInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/api/productos/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.estado").value(404))
                .andExpect(jsonPath("$.ruta").value("/api/productos/9999"));
    }

    @Test
    @Transactional
    @DisplayName("POST /api/ventas/directas liquida venta en MariaDB y GET /api/ventas/{folio} la consulta")
    void crearYConsultarVentaDirectaContraMariaDb() throws Exception {
        var solicitud = new VentaDirectaRequestDto(
                4,
                "EFECTIVO",
                "Mostrador integrado",
                null,
                new BigDecimal("600.00"),
                List.of(new LineaVentaDirectaRequestDto(1, 2))
        );

        MvcResult postResult = mockMvc.perform(post("/api/ventas/directas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(solicitud)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.folio").isNotEmpty())
                .andExpect(jsonPath("$.total").value(595.00))
                .andExpect(jsonPath("$.cambioDevuelto").value(5.00))
                .andExpect(jsonPath("$.detalles", hasSize(1)))
                .andExpect(jsonPath("$.detalles[0].codigoLote").value("LOT-2026-02"))
                .andReturn();

        JsonNode creado = jsonMapper.readTree(postResult.getResponse().getContentAsString());
        String folio = creado.get("folio").asString();

        mockMvc.perform(get("/api/ventas/{folio}", folio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folio").value(folio))
                .andExpect(jsonPath("$.codigoEstadoVenta").value("PAGADO"))
                .andExpect(jsonPath("$.total").value(595.00))
                .andExpect(jsonPath("$.detalles", hasSize(1)))
                .andExpect(jsonPath("$.detalles[0].codigoLote").value("LOT-2026-02"));
    }

    @Test
    @DisplayName("POST /api/ventas/directas sin líneas devuelve 400 Bad Request")
    void ventaSinLineasDevuelve400() throws Exception {
        var solicitud = new VentaDirectaRequestDto(
                4,
                "EFECTIVO",
                "Mostrador",
                null,
                new BigDecimal("100.00"),
                List.of()
        );

        mockMvc.perform(post("/api/ventas/directas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(solicitud)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.estado").value(400))
                .andExpect(jsonPath("$.erroresCampo.lineas").value("La venta debe incluir al menos un producto"));
    }

    @Test
    @DisplayName("POST /api/ventas/directas con stock insuficiente devuelve 409 Conflict")
    void ventaConStockInsuficienteDevuelve409() throws Exception {
        var solicitud = new VentaDirectaRequestDto(
                4,
                "EFECTIVO",
                "Mostrador",
                null,
                new BigDecimal("20000.00"),
                List.of(new LineaVentaDirectaRequestDto(1, 50))
        );

        mockMvc.perform(post("/api/ventas/directas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(solicitud)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.estado").value(409))
                .andExpect(jsonPath("$.mensaje").value(containsString("Stock vendible insuficiente")));
    }

    @Test
    @DisplayName("POST /api/multimedia/prueba con S3Client simulado devuelve 201 Created")
    void subirImagenPruebaConS3SimuladoDevuelve201() throws Exception {
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().build());

        var archivo = new MockMultipartFile("archivo", "smoke.png", "image/png", PNG_1X1);

        mockMvc.perform(multipart("/api/multimedia/prueba")
                        .file(archivo)
                        .param("idUsuario", "2")
                        .param("descripcion", "Prueba integrada"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bucket").value("lash-store-evidencias"))
                .andExpect(jsonPath("$.mimeType").value("image/png"))
                .andExpect(jsonPath("$.hashSha256").isNotEmpty())
                .andExpect(jsonPath("$.urlImgproxy").value(containsString("/rs:fit:1080:1080/f:webp/plain/s3://")));

        verify(s3Client).putObject(any(PutObjectRequest.class), any(RequestBody.class));
        verify(s3Client).headObject(any(HeadObjectRequest.class));
    }
}
