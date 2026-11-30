package mx.unam.dgtic.lashstore.controller;

import mx.unam.dgtic.lashstore.controller.catalogo.CategoriaRestController;
import mx.unam.dgtic.lashstore.controller.catalogo.MarcaRestController;
import mx.unam.dgtic.lashstore.controller.inventario.LoteProductoRestController;
import mx.unam.dgtic.lashstore.controller.inventario.ProductoRestController;
import mx.unam.dgtic.lashstore.controller.soporte.BitacoraAuditoriaRestController;
import mx.unam.dgtic.lashstore.controller.soporte.ConfiguracionSistemaRestController;
import mx.unam.dgtic.lashstore.controller.soporte.ModuloSistemaRestController;
import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaResponseDto;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.DescuentoUrgenciaRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.LoteAdministracionResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.RecepcionLoteRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraEventoResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionParametroDto;
import mx.unam.dgtic.lashstore.dto.soporte.ModuloSistemaDto;
import mx.unam.dgtic.lashstore.dto.soporte.PaginaResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigResponseDto;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.service.catalogo.CategoriaService;
import mx.unam.dgtic.lashstore.service.catalogo.MarcaService;
import mx.unam.dgtic.lashstore.service.inventario.LoteProductoService;
import mx.unam.dgtic.lashstore.service.inventario.ProductoService;
import mx.unam.dgtic.lashstore.service.soporte.BitacoraAuditoriaService;
import mx.unam.dgtic.lashstore.service.soporte.ConfiguracionSistemaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas {@code @WebMvcTest} de capa web para los controladores de la Iteración 1 sin BD.
 */
@Order(0)
@WebMvcTest(controllers = {
        BitacoraAuditoriaRestController.class,
        ConfiguracionSistemaRestController.class,
        ModuloSistemaRestController.class,
        CategoriaRestController.class,
        MarcaRestController.class,
        ProductoRestController.class,
        LoteProductoRestController.class
})
@DisplayName("API REST MockMvc (WebMvcTest): Iteración 1")
class Iteracion1WebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private BitacoraAuditoriaService bitacoraAuditoriaService;

    @MockitoBean
    private ConfiguracionSistemaService configuracionSistemaService;

    @MockitoBean
    private CategoriaService categoriaService;

    @MockitoBean
    private MarcaService marcaService;

    @MockitoBean
    private ProductoService productoService;

    @MockitoBean
    private LoteProductoService loteProductoService;

    @Test
    @DisplayName("GET /api/bitacora devuelve página con eventos auditados")
    void consultarBitacoraDevuelve200() throws Exception {
        var evento = new BitacoraEventoResponseDto(
                1L,
                LocalDateTime.of(2026, 11, 29, 12, 0),
                "INVENTARIO",
                "Inventario, Lotes y Caducidades",
                "AUTORIZACION_DESCUENTO_URGENCIA",
                "lote_producto",
                "2",
                Map.of("porcentaje", 0),
                Map.of("porcentaje", 15),
                "127.0.0.1",
                2,
                "almacen1",
                1,
                "admin"
        );
        when(bitacoraAuditoriaService.consultarEventos(null, null, null, null, null, null, 0, 20))
                .thenReturn(new PaginaResponseDto<>(List.of(evento), 0, 20, 1L, 1, true));

        mockMvc.perform(get("/api/bitacora"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.contenido[0].accion").value("AUTORIZACION_DESCUENTO_URGENCIA"))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    @DisplayName("GET /api/configuracion/modulos y PUT /api/configuracion/scheduler devuelven 200 OK")
    void configuracionModulosYSchedulerDevuelven200() throws Exception {
        when(configuracionSistemaService.listarModulos()).thenReturn(List.of(
                new ModuloSistemaDto(1, "GLOBAL", "Usuarios, Seguridad y Auditoría", "/admin/configuracion", "Desc", true)
        ));
        mockMvc.perform(get("/api/configuracion/modulos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].codigo").value("GLOBAL"));

        var schedulerResp = new SchedulerConfigResponseDto(
                "CRON_SEMAFORO_CADUCIDAD",
                "0 0/30 * * * *",
                "0 0/15 * * * *",
                "America/Mexico_City",
                true,
                LocalDateTime.of(2026, 11, 29, 16, 30),
                null
        );
        when(configuracionSistemaService.actualizarCronScheduler(any(SchedulerConfigActualizarRequestDto.class)))
                .thenReturn(schedulerResp);

        mockMvc.perform(put("/api/configuracion/scheduler")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new SchedulerConfigActualizarRequestDto("0 0/30 * * * *", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expresionCron").value("0 0/30 * * * *"))
                .andExpect(jsonPath("$.zonaHoraria").value("America/Mexico_City"));
    }

    @Test
    @DisplayName("PUT /api/configuracion/{clave} sobre invariante no editable devuelve 409 Conflict")
    void editarParametroNoEditableDevuelve409() throws Exception {
        when(configuracionSistemaService.actualizarValor(eq("ZONA_HORARIA_OPERATIVA"), any()))
                .thenThrow(new ReglaNegocioException("El parámetro 'ZONA_HORARIA_OPERATIVA' no puede modificarse en vista"));

        mockMvc.perform(put("/api/configuracion/ZONA_HORARIA_OPERATIVA")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new ConfiguracionActualizarRequestDto("UTC", 1))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.estado").value(409));
    }

    @Test
    @DisplayName("GET /api/configuracion/{clave} inexistente devuelve 404 Not Found")
    void obtenerParametroInexistenteDevuelve404() throws Exception {
        when(configuracionSistemaService.buscarPorClave("NO_EXISTE")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/configuracion/NO_EXISTE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.estado").value(404));
    }

    @Test
    @DisplayName("POST /api/categorias válido devuelve 201 y DELETE devuelve 204 No Content")
    void crearYEliminarCategoria() throws Exception {
        when(categoriaService.guardar(any(CategoriaRequestDto.class)))
                .thenReturn(new CategoriaResponseDto(5, "Limpiadores", "Espumas", true));

        mockMvc.perform(post("/api/categorias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new CategoriaRequestDto("Limpiadores", "Espumas", 2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idCategoria").value(5));

        mockMvc.perform(delete("/api/categorias/5").param("idUsuario", "2"))
                .andExpect(status().isNoContent());

        verify(categoriaService).eliminar(5, 2);
    }

    @Test
    @DisplayName("POST /api/marcas con teléfono inválido devuelve 400 Bad Request en español")
    void crearMarcaConTelefonoInvalidoDevuelve400() throws Exception {
        var solicitud = new MarcaRequestDto("Lash Brand", "Contacto", "123", 2);

        mockMvc.perform(post("/api/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(solicitud)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erroresCampo.telefono").value("El teléfono tiene un formato inválido"));

        verifyNoInteractions(marcaService);
    }

    @Test
    @DisplayName("POST /api/productos válido devuelve 201 Created y sin nombre devuelve 400 Bad Request")
    void crearProductoYValidacion() throws Exception {
        var respuesta = new ProductoResponseDto(
                10,
                "7501112223334",
                "Primer Lash Pro",
                "Preparador",
                new BigDecimal("90.00"),
                new BigDecimal("210.00"),
                0,
                5,
                true,
                60,
                30,
                true,
                2,
                "Pegamentos y Adhesivos",
                1,
                "Lash Master Pro",
                null
        );
        when(productoService.guardar(any(ProductoRequestDto.class))).thenReturn(respuesta);

        var valido = new ProductoRequestDto(
                "7501112223334",
                "Primer Lash Pro",
                "Preparador",
                new BigDecimal("90.00"),
                new BigDecimal("210.00"),
                5,
                true,
                null,
                null,
                2,
                1,
                2
        );
        mockMvc.perform(post("/api/productos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(valido)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idProducto").value(10));

        var invalido = new ProductoRequestDto(
                "7501112223334",
                " ",
                "",
                new BigDecimal("90.00"),
                new BigDecimal("210.00"),
                5,
                true,
                null,
                null,
                2,
                1,
                2
        );
        mockMvc.perform(post("/api/productos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erroresCampo.nombre").value("El nombre del producto es obligatorio"));
    }

    @Test
    @DisplayName("POST /api/productos/{id}/lotes devuelve 201 y PATCH descuento-urgencia > 90 devuelve 400")
    void recibirLoteYValidarTopeDescuento() throws Exception {
        var loteResp = new LoteAdministracionResponseDto(
                20,
                1,
                "Adhesivo Lash Master Gold 5ml",
                true,
                "LOT-NUEVO-01",
                LocalDateTime.of(2026, 11, 29, 15, 0),
                LocalDate.of(2027, 3, 1),
                92L,
                12,
                12,
                new BigDecimal("145.00"),
                "NORMAL",
                new BigDecimal("0.00"),
                null,
                true
        );
        when(loteProductoService.recibirLote(eq(1), any(RecepcionLoteRequestDto.class))).thenReturn(loteResp);

        var recepcion = new RecepcionLoteRequestDto(
                "LOT-NUEVO-01",
                LocalDate.of(2027, 3, 1),
                12,
                new BigDecimal("145.00"),
                2
        );
        mockMvc.perform(post("/api/productos/1/lotes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(recepcion)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoLote").value("LOT-NUEVO-01"))
                .andExpect(jsonPath("$.codigoEstadoAlerta").value("NORMAL"));

        var descuentoExcesivo = new DescuentoUrgenciaRequestDto(new BigDecimal("95.00"), 1);
        mockMvc.perform(patch("/api/lotes/2/descuento-urgencia")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(descuentoExcesivo)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erroresCampo.porcentajeDescuento").value(containsString("90.00")));

        var marcaResp = new MarcaResponseDto(1, "Lash Master Pro", "Lic. Brenda Flores", "5550001111", true);
        when(marcaService.buscarPorId(1)).thenReturn(Optional.of(marcaResp));
        mockMvc.perform(get("/api/marcas/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Lash Master Pro"));

        var paramResp = new ConfiguracionParametroDto(
                6, "DIAS_ALERTA_PREVENTIVA", "60", "INT", "15..365", "60", true,
                "Umbral", LocalDateTime.of(2026, 11, 29, 12, 0), "INVENTARIO", "Inventario", 1);
        when(configuracionSistemaService.buscarPorClave("DIAS_ALERTA_PREVENTIVA")).thenReturn(Optional.of(paramResp));
        mockMvc.perform(get("/api/configuracion/DIAS_ALERTA_PREVENTIVA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valor").value("60"));
    }

    @Test
    @DisplayName("PUT y DELETE /api/productos/{id}/imagen actualizan y eliminan la fotografía del producto")
    void actualizarYEliminarImagenProducto() throws Exception {
        var conImagen = new ProductoResponseDto(
                1, "7501234567890", "Adhesivo Gold", "Desc",
                new BigDecimal("150.00"), new BigDecimal("350.00"),
                10, 5, true, 60, 30, true, 2, "Pegamentos", 1, "Lash Master Pro",
                "http://localhost:8493/insecure/rs:fit:1080:1080/f:webp/plain/s3://lash-store-evidencias/productos/2026/11/foto.jpg"
        );
        var sinImagen = new ProductoResponseDto(
                1, "7501234567890", "Adhesivo Gold", "Desc",
                new BigDecimal("150.00"), new BigDecimal("350.00"),
                10, 5, true, 60, 30, true, 2, "Pegamentos", 1, "Lash Master Pro",
                null
        );
        when(productoService.actualizarImagen(eq(1), any(), eq(2))).thenReturn(conImagen);
        when(productoService.eliminarImagen(1, 2)).thenReturn(sinImagen);

        var archivo = new MockMultipartFile("archivo", "foto.jpg", "image/jpeg", new byte[]{1, 2, 3});
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/productos/1/imagen")
                        .file(archivo)
                        .param("idUsuario", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imagenUrl").value(containsString("productos/2026/11/foto.jpg")));

        mockMvc.perform(delete("/api/productos/1/imagen").param("idUsuario", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imagenUrl").doesNotExist());
    }
}
