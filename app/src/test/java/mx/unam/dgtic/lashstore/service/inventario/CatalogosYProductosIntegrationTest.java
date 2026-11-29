package mx.unam.dgtic.lashstore.service.inventario;

import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaResponseDto;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.LoteAdministracionResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.RecepcionLoteRequestDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraEventoResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.PaginaResponseDto;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.service.catalogo.CategoriaService;
import mx.unam.dgtic.lashstore.service.catalogo.MarcaService;
import mx.unam.dgtic.lashstore.service.soporte.BitacoraAuditoriaService;
import mx.unam.dgtic.lashstore.soporte.PruebaIntegracionMariaDb;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas de integración contra {@code lash_store_test} para CRUD y baja lógica de
 * categorías, marcas y productos, herencia de umbrales y auditoría (RF-05, ADR-004, BR-04).
 */
@PruebaIntegracionMariaDb
@Order(3)
@DisplayName("Integración: CRUD de categorías, marcas y productos")
class CatalogosYProductosIntegrationTest {

    @Autowired
    private CategoriaService categoriaService;

    @Autowired
    private MarcaService marcaService;

    @Autowired
    private ProductoService productoService;

    @Autowired
    private CatalogoInventarioService catalogoInventarioService;

    @Autowired
    private LoteProductoService loteProductoService;

    @Autowired
    private BitacoraAuditoriaService bitacoraAuditoriaService;

    @Autowired
    private Clock clock;

    @Test
    @Transactional
    @DisplayName("CRUD completo, unicidad y baja lógica de categorías y marcas")
    void crudYUnicidadDeCategoriasYMarcas() {
        CategoriaResponseDto categoria = categoriaService.guardar(
                new CategoriaRequestDto("Removedores", "Removedores en crema y gel", 2));
        assertThat(categoria.idCategoria()).isNotNull();
        assertThat(categoria.activo()).isTrue();

        assertThatThrownBy(() -> categoriaService.guardar(
                new CategoriaRequestDto("removedores", "Duplicado", 2)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("Ya existe");

        CategoriaResponseDto catActualizada = categoriaService.actualizar(
                categoria.idCategoria(),
                new CategoriaRequestDto("Removedores Pro", "Descripción actualizada", 2));
        assertThat(catActualizada.nombre()).isEqualTo("Removedores Pro");

        categoriaService.eliminar(categoria.idCategoria(), 2);
        assertThat(categoriaService.buscarPorId(categoria.idCategoria()).orElseThrow().activo()).isFalse();
        assertThat(categoriaService.obtenerTodas(true))
                .extracting(CategoriaResponseDto::idCategoria)
                .doesNotContain(categoria.idCategoria());

        MarcaResponseDto marca = marcaService.guardar(
                new MarcaRequestDto("Studio Lash MX", "Ana Gómez", "555-222-3344", 2));
        assertThat(marca.idMarca()).isNotNull();
        assertThat(marca.contacto()).isEqualTo("Ana Gómez");

        MarcaResponseDto marcaAct = marcaService.actualizar(
                marca.idMarca(),
                new MarcaRequestDto("Studio Lash MX Pro", "Ana Gómez", "5559998877", 2));
        assertThat(marcaAct.telefono()).isEqualTo("5559998877");

        marcaService.eliminar(marca.idMarca(), 2);
        assertThat(marcaService.obtenerTodas(true))
                .extracting(MarcaResponseDto::idMarca)
                .doesNotContain(marca.idMarca());
    }

    @Test
    @Transactional
    @DisplayName("Producto hereda umbrales globales, recalcula lotes al editar umbrales, audita precio y desaparece al darse de baja")
    void productoHeredaUmbralesRecalculaLotesYAudita() {
        ProductoResponseDto perecedero = productoService.guardar(new ProductoRequestDto(
                "7508887776661",
                "Bonder Ultra 15ml",
                "Sellador de adhesivo",
                new BigDecimal("110.00"),
                new BigDecimal("260.00"),
                4,
                true,
                null,
                null,
                2,
                1,
                2
        ));
        assertThat(perecedero.stockTotal()).isZero();
        assertThat(perecedero.diasAlertaPreventiva()).isEqualTo(60);
        assertThat(perecedero.diasAdvertenciaUrgencia()).isEqualTo(30);

        ProductoResponseDto noPerecedero = productoService.guardar(new ProductoRequestDto(
                "7508887776662",
                "Espejo Dental Lash",
                "Espejo acero inoxidable",
                new BigDecimal("45.00"),
                new BigDecimal("120.00"),
                null,
                false,
                90,
                30,
                4,
                3,
                2
        ));
        assertThat(noPerecedero.stockMinimo()).isEqualTo(5);
        assertThat(noPerecedero.diasAlertaPreventiva()).isZero();
        assertThat(noPerecedero.diasAdvertenciaUrgencia()).isZero();

        LocalDate hoy = LocalDate.now(clock);
        LoteAdministracionResponseDto lote = loteProductoService.recibirLote(
                perecedero.idProducto(),
                new RecepcionLoteRequestDto("LOT-BONDER-01", hoy.plusDays(40), 6, new BigDecimal("110.00"), 2)
        );
        // Con umbrales 60/30, +40 días es PREVENTIVA
        assertThat(lote.codigoEstadoAlerta()).isEqualTo("PREVENTIVA");

        // Al subir el umbral de urgencia del producto a 45 y cambiar el precio de venta,
        // el lote debe reclasificarse a URGENCIA y auditarse ACTUALIZAR_PRECIO_PRODUCTO
        ProductoResponseDto editado = productoService.actualizar(
                perecedero.idProducto(),
                new ProductoRequestDto(
                        "7508887776661",
                        "Bonder Ultra 15ml",
                        "Sellador actualizado",
                        new BigDecimal("110.00"),
                        new BigDecimal("275.00"),
                        4,
                        true,
                        90,
                        45,
                        2,
                        1,
                        1
                )
        );
        assertThat(editado.precioVentaSugerido()).isEqualByComparingTo("275.00");

        List<LoteAdministracionResponseDto> lotesTrasEdicion = loteProductoService.listarLotesPorProducto(
                perecedero.idProducto(), null, true, true);
        assertThat(lotesTrasEdicion).hasSize(1);
        assertThat(lotesTrasEdicion.getFirst().codigoEstadoAlerta()).isEqualTo("URGENCIA");

        PaginaResponseDto<BitacoraEventoResponseDto> bitacoraPrecio = bitacoraAuditoriaService.consultarEventos(
                "INVENTARIO", 1, "ACTUALIZAR_PRECIO_PRODUCTO", "producto", null, null, 0, 10);
        assertThat(bitacoraPrecio.contenido())
                .extracting(BitacoraEventoResponseDto::idRegistroAfectado)
                .contains(String.valueOf(perecedero.idProducto()));

        // Baja lógica oculta el producto del catálogo operativo vendible
        productoService.eliminar(perecedero.idProducto(), 1);
        assertThat(catalogoInventarioService.buscarPorId(perecedero.idProducto())).isEmpty();
        assertThat(catalogoInventarioService.obtenerTodos())
                .noneMatch(p -> p.idProducto().equals(perecedero.idProducto()));
    }
}
