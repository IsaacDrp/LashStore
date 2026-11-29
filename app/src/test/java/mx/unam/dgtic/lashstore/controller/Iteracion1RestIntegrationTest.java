package mx.unam.dgtic.lashstore.controller;

import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.DescuentoUrgenciaRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.RecepcionLoteRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.ConfiguracionActualizarRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.SchedulerConfigActualizarRequestDto;
import mx.unam.dgtic.lashstore.soporte.PruebaIntegracionMariaDb;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas integradas extremo a extremo de la capa REST con {@link MockMvc} contra MariaDB real
 * ({@code lash_store_test}) para los endpoints de la Iteración 1.
 */
@PruebaIntegracionMariaDb
@AutoConfigureMockMvc
@Order(4)
@DisplayName("API REST integrada (MockMvc + MariaDB): Iteración 1")
class Iteracion1RestIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private Clock clock;

    @Test
    @Transactional
    @DisplayName("Flujo completo E2E: categoría -> marca -> producto -> lote URGENCIA -> descuento -> bitácora")
    void flujoCompletoCatalogoLoteYBitacora() throws Exception {
        MvcResult catResult = mockMvc.perform(post("/api/categorias")
                        .header("X-Forwarded-For", "192.168.10.55")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new CategoriaRequestDto("Tintes y Henna", "Pigmentación de cejas", 2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Tintes y Henna"))
                .andReturn();
        int idCategoria = jsonMapper.readTree(catResult.getResponse().getContentAsString())
                .get("idCategoria").asInt();

        MvcResult marcaResult = mockMvc.perform(post("/api/marcas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new MarcaRequestDto("Brow Expert", "Lucía Pérez", "555-777-8899", 2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Brow Expert"))
                .andReturn();
        int idMarca = jsonMapper.readTree(marcaResult.getResponse().getContentAsString())
                .get("idMarca").asInt();

        MvcResult prodResult = mockMvc.perform(post("/api/productos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new ProductoRequestDto(
                                "7504445556660",
                                "Henna Café Oscuro",
                                "Frasco 10g",
                                new BigDecimal("70.00"),
                                new BigDecimal("200.00"),
                                3,
                                true,
                                null,
                                null,
                                idCategoria,
                                idMarca,
                                2
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stockTotal").value(0))
                .andExpect(jsonPath("$.diasAlertaPreventiva").value(60))
                .andReturn();
        int idProducto = jsonMapper.readTree(prodResult.getResponse().getContentAsString())
                .get("idProducto").asInt();

        LocalDate hoy = LocalDate.now(clock);
        MvcResult loteResult = mockMvc.perform(post("/api/productos/{idProducto}/lotes", idProducto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new RecepcionLoteRequestDto(
                                "LOT-HENNA-01",
                                hoy.plusDays(15),
                                10,
                                new BigDecimal("72.00"),
                                2
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoEstadoAlerta").value("URGENCIA"))
                .andExpect(jsonPath("$.stockActual").value(10))
                .andReturn();
        int idLote = jsonMapper.readTree(loteResult.getResponse().getContentAsString())
                .get("idLoteProducto").asInt();

        mockMvc.perform(patch("/api/lotes/{idLote}/descuento-urgencia", idLote)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new DescuentoUrgenciaRequestDto(
                                new BigDecimal("20.00"), 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porcentajeDescuentoUrgencia").value(20.00))
                .andExpect(jsonPath("$.idUsuarioAutorizaDescuento").value(1));

        // El catálogo operativo refleja el nuevo producto con precio neto = 160.00 (20% desc.)
        mockMvc.perform(get("/api/productos/{id}", idProducto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockVendible").value(10))
                .andExpect(jsonPath("$.loteSugerido.codigoLote").value("LOT-HENNA-01"))
                .andExpect(jsonPath("$.loteSugerido.precioNetoUnitario").value(160.00));

        // La bitácora capturó la IP del header X-Forwarded-For en la creación de la categoría
        mockMvc.perform(get("/api/bitacora")
                        .param("modulo", "INVENTARIO")
                        .param("accion", "CREAR_CATEGORIA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.contenido[0].ipOrigen").value("192.168.10.55"));

        // Baja lógica del producto devuelve 204 No Content
        mockMvc.perform(delete("/api/productos/{id}", idProducto).param("idUsuario", "1"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/productos/{id}/detalle", idProducto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    @Transactional
    @DisplayName("Configuración contextual y cron del scheduler vía REST")
    void configuracionYSchedulerViaRest() throws Exception {
        mockMvc.perform(get("/api/configuracion/modulos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)));

        mockMvc.perform(put("/api/configuracion/DESCUENTO_URGENCIA_DEFAULT_PCT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(new ConfiguracionActualizarRequestDto("20.00", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valor").value("20.00"));

        mockMvc.perform(put("/api/configuracion/scheduler")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                new SchedulerConfigActualizarRequestDto("0 0/10 * * * *", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expresionCron").value("0 0/10 * * * *"));

        MvcResult schedGet = mockMvc.perform(get("/api/configuracion/scheduler"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode schedJson = jsonMapper.readTree(schedGet.getResponse().getContentAsString());
        org.assertj.core.api.Assertions.assertThat(schedJson.get("expresionCron").asString())
                .isEqualTo("0 0/10 * * * *");
    }
}
