package mx.unam.dgtic.lashstore.controller;

import mx.unam.dgtic.lashstore.controller.inventario.ProductoCatalogoRestController;
import mx.unam.dgtic.lashstore.controller.soporte.MultimediaRestController;
import mx.unam.dgtic.lashstore.controller.ventas.VentaRestController;
import mx.unam.dgtic.lashstore.dto.inventario.LoteVendibleDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoCatalogoDto;
import mx.unam.dgtic.lashstore.dto.soporte.ArchivoMultimediaResponseDto;
import mx.unam.dgtic.lashstore.dto.ventas.DetalleVentaResponseDto;
import mx.unam.dgtic.lashstore.dto.ventas.LineaVentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaResponseDto;
import mx.unam.dgtic.lashstore.exception.StockVendibleInsuficienteException;
import mx.unam.dgtic.lashstore.service.inventario.CatalogoInventarioService;
import mx.unam.dgtic.lashstore.service.soporte.MultimediaStorageService;
import mx.unam.dgtic.lashstore.service.ventas.VentaDirectaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas MockMvc de capa web para los endpoints del Walking Skeleton sin BD ni almacenamiento S3.
 */
@Order(0)
@WebMvcTest(controllers = {
        ProductoCatalogoRestController.class,
        VentaRestController.class,
        MultimediaRestController.class
})
@DisplayName("API REST MockMvc (WebMvcTest): endpoints del Walking Skeleton")
class WalkingSkeletonWebMvcTest {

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
    private CatalogoInventarioService catalogoInventarioService;

    @MockitoBean
    private VentaDirectaService ventaDirectaService;

    @MockitoBean
    private MultimediaStorageService multimediaStorageService;

    private static ProductoCatalogoDto productoAdhesivoEjemplo() {
        var loteUrgencia = new LoteVendibleDto(
                2,
                "LOT-2026-02",
                LocalDateTime.of(2026, 11, 1, 9, 0),
                LocalDate.of(2026, 12, 14),
                9,
                "URGENCIA",
                new BigDecimal("15.00"),
                new BigDecimal("350.00"),
                new BigDecimal("52.50"),
                new BigDecimal("297.50")
        );
        return new ProductoCatalogoDto(
                1,
                "7501234567890",
                "Adhesivo Lash Master Gold 5ml",
                null,
                true,
                new BigDecimal("350.00"),
                5,
                19,
                19,
                0,
                false,
                loteUrgencia,
                List.of(loteUrgencia)
        );
    }

    @Test
    @DisplayName("GET /api/productos devuelve 200 OK con el catálogo")
    void listarProductosDevuelve200() throws Exception {
        when(catalogoInventarioService.obtenerTodos()).thenReturn(List.of(productoAdhesivoEjemplo()));

        mockMvc.perform(get("/api/productos"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].idProducto").value(1))
                .andExpect(jsonPath("$[0].loteSugerido.codigoLote").value("LOT-2026-02"));

        verify(catalogoInventarioService).obtenerTodos();
    }

    @Test
    @DisplayName("GET /api/productos/1 devuelve 200 OK con loteSugerido.codigoLote")
    void obtenerProductoPorIdDevuelve200() throws Exception {
        when(catalogoInventarioService.buscarPorId(1)).thenReturn(Optional.of(productoAdhesivoEjemplo()));

        mockMvc.perform(get("/api/productos/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idProducto").value(1))
                .andExpect(jsonPath("$.codigoBarras").value("7501234567890"))
                .andExpect(jsonPath("$.loteSugerido.codigoLote").value("LOT-2026-02"))
                .andExpect(jsonPath("$.loteSugerido.precioNetoUnitario").value(297.50));

        verify(catalogoInventarioService).buscarPorId(1);
    }

    @Test
    @DisplayName("GET /api/productos/9999 devuelve 404 Not Found con ErrorApiResponseDto")
    void obtenerProductoInexistenteDevuelve404() throws Exception {
        when(catalogoInventarioService.buscarPorId(9999)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/productos/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.estado").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.mensaje").value("Producto no encontrado con identificador: 9999"))
                .andExpect(jsonPath("$.ruta").value("/api/productos/9999"))
                .andExpect(jsonPath("$.erroresCampo").isMap());
    }

    @Test
    @DisplayName("POST /api/ventas/directas válido devuelve 201 Created con folio y detalles")
    void liquidarVentaDirectaValidaDevuelve201() throws Exception {
        var solicitud = new VentaDirectaRequestDto(
                4,
                "EFECTIVO",
                "Mostrador - Cliente",
                null,
                new BigDecimal("600.00"),
                List.of(new LineaVentaDirectaRequestDto(1, 2))
        );
        var detalle = new DetalleVentaResponseDto(
                10,
                1,
                "Adhesivo Lash Master Gold 5ml",
                2,
                "LOT-2026-02",
                2,
                new BigDecimal("350.00"),
                new BigDecimal("52.50"),
                new BigDecimal("150.00"),
                new BigDecimal("595.00")
        );
        var respuesta = new VentaResponseDto(
                10,
                "VTA-20261129140000-ABC123",
                "MOSTRADOR",
                "PAGADO",
                "EFECTIVO",
                "Mostrador - Cliente",
                null,
                new BigDecimal("700.00"),
                new BigDecimal("0.00"),
                new BigDecimal("105.00"),
                new BigDecimal("595.00"),
                new BigDecimal("600.00"),
                new BigDecimal("5.00"),
                LocalDateTime.of(2026, 11, 29, 14, 0, 0),
                4,
                4,
                1,
                List.of(detalle)
        );
        when(ventaDirectaService.liquidarVentaDirecta(any(VentaDirectaRequestDto.class))).thenReturn(respuesta);

        mockMvc.perform(post("/api/ventas/directas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(solicitud)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idVenta").value(10))
                .andExpect(jsonPath("$.folio").value("VTA-20261129140000-ABC123"))
                .andExpect(jsonPath("$.total").value(595.00))
                .andExpect(jsonPath("$.cambioDevuelto").value(5.00))
                .andExpect(jsonPath("$.detalles", hasSize(1)))
                .andExpect(jsonPath("$.detalles[0].codigoLote").value("LOT-2026-02"));

        verify(ventaDirectaService).liquidarVentaDirecta(any(VentaDirectaRequestDto.class));
    }

    @Test
    @DisplayName("POST /api/ventas/directas inválido sin idCajero ni líneas devuelve 400 Bad Request con erroresCampo en español")
    void liquidarVentaDirectaInvalidaDevuelve400() throws Exception {
        var solicitudInvalida = new VentaDirectaRequestDto(
                null,
                "EFECTIVO",
                "Mostrador",
                null,
                new BigDecimal("100.00"),
                List.of()
        );

        mockMvc.perform(post("/api/ventas/directas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(solicitudInvalida)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.estado").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.mensaje").value("Error de validación en los datos enviados"))
                .andExpect(jsonPath("$.ruta").value("/api/ventas/directas"))
                .andExpect(jsonPath("$.erroresCampo.idCajero").value("El identificador del cajero es obligatorio"))
                .andExpect(jsonPath("$.erroresCampo.lineas").value("La venta debe incluir al menos un producto"));

        verifyNoInteractions(ventaDirectaService);
    }

    @Test
    @DisplayName("POST /api/ventas/directas con StockVendibleInsuficienteException devuelve 409 Conflict")
    void liquidarVentaStockInsuficienteDevuelve409() throws Exception {
        var solicitud = new VentaDirectaRequestDto(
                4,
                "EFECTIVO",
                "Mostrador",
                null,
                new BigDecimal("20000.00"),
                List.of(new LineaVentaDirectaRequestDto(1, 50))
        );
        when(ventaDirectaService.liquidarVentaDirecta(any(VentaDirectaRequestDto.class)))
                .thenThrow(new StockVendibleInsuficienteException(1, 50, 19));

        mockMvc.perform(post("/api/ventas/directas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(solicitud)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.estado").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.mensaje").value(containsString("Stock vendible insuficiente")))
                .andExpect(jsonPath("$.ruta").value("/api/ventas/directas"));
    }

    @Test
    @DisplayName("GET /api/ventas/NO-EXISTE devuelve 404 Not Found")
    void obtenerVentaInexistenteDevuelve404() throws Exception {
        when(ventaDirectaService.buscarPorFolio("NO-EXISTE")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/ventas/NO-EXISTE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.estado").value(404))
                .andExpect(jsonPath("$.mensaje").value("Venta no encontrado con identificador: NO-EXISTE"))
                .andExpect(jsonPath("$.ruta").value("/api/ventas/NO-EXISTE"));
    }

    @Test
    @DisplayName("POST /api/multimedia/prueba con PNG válido devuelve 201 Created")
    void subirImagenPngValidaDevuelve201() throws Exception {
        var archivo = new MockMultipartFile("archivo", "evidencia.png", "image/png", PNG_1X1);
        var respuesta = new ArchivoMultimediaResponseDto(
                "smoke/2026/11/uuid-evidencia.png",
                "lash-store-evidencias",
                "evidencia.png",
                "image/png",
                PNG_1X1.length,
                "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                "http://localhost:8493/firma/rs:fit:1080:1080/f:webp/plain/s3://lash-store-evidencias/smoke/2026/11/uuid-evidencia.png",
                null
        );
        when(multimediaStorageService.subirImagenPrueba(any(), eq(2), eq("Foto smoke"), isNull()))
                .thenReturn(respuesta);

        mockMvc.perform(multipart("/api/multimedia/prueba")
                        .file(archivo)
                        .param("idUsuario", "2")
                        .param("descripcion", "Foto smoke"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bucket").value("lash-store-evidencias"))
                .andExpect(jsonPath("$.mimeType").value("image/png"))
                .andExpect(jsonPath("$.hashSha256").value(respuesta.hashSha256()))
                .andExpect(jsonPath("$.urlImgproxy").value(respuesta.urlImgproxy()));
    }

    @Test
    @DisplayName("POST /api/multimedia/prueba con MIME inválido devuelve 400 Bad Request")
    void subirImagenMimeInvalidoDevuelve400() throws Exception {
        var archivo = new MockMultipartFile(
                "archivo", "documento.pdf", "application/pdf", "pdf".getBytes());
        when(multimediaStorageService.subirImagenPrueba(any(), eq(2), isNull(), isNull()))
                .thenThrow(new IllegalArgumentException(
                        "Tipo de archivo no permitido; solo se aceptan image/jpeg, image/png o image/webp"));

        mockMvc.perform(multipart("/api/multimedia/prueba")
                        .file(archivo)
                        .param("idUsuario", "2"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.estado").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.mensaje").value(containsString("Tipo de archivo no permitido")))
                .andExpect(jsonPath("$.ruta").value("/api/multimedia/prueba"));
    }
}
