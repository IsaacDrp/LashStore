package mx.unam.dgtic.lashstore.repository;

import jakarta.persistence.EntityManager;
import mx.unam.dgtic.lashstore.domain.inventario.InventarioStockVendible;
import mx.unam.dgtic.lashstore.domain.inventario.LoteProducto;
import mx.unam.dgtic.lashstore.domain.inventario.Producto;
import mx.unam.dgtic.lashstore.domain.seguridad.Rol;
import mx.unam.dgtic.lashstore.domain.soporte.BitacoraAuditoria;
import mx.unam.dgtic.lashstore.repository.catalogo.CategoriaRepository;
import mx.unam.dgtic.lashstore.repository.catalogo.EstadoAlertaRepository;
import mx.unam.dgtic.lashstore.repository.catalogo.MarcaRepository;
import mx.unam.dgtic.lashstore.repository.catalogo.MetodoPagoRepository;
import mx.unam.dgtic.lashstore.repository.inventario.InventarioStockVendibleRepository;
import mx.unam.dgtic.lashstore.repository.inventario.LoteProductoRepository;
import mx.unam.dgtic.lashstore.repository.inventario.ProductoRepository;
import mx.unam.dgtic.lashstore.repository.seguridad.ModuloSistemaRepository;
import mx.unam.dgtic.lashstore.repository.seguridad.UsuarioRepository;
import mx.unam.dgtic.lashstore.repository.soporte.BitacoraAuditoriaRepository;
import mx.unam.dgtic.lashstore.repository.soporte.ConfiguracionSistemaRepository;
import mx.unam.dgtic.lashstore.repository.ventas.CajaSesionRepository;
import mx.unam.dgtic.lashstore.repository.ventas.DetalleVentaRepository;
import mx.unam.dgtic.lashstore.repository.ventas.VentaRepository;
import mx.unam.dgtic.lashstore.soporte.PruebaIntegracionMariaDb;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica que las entidades JPA coinciden con el esquema real (el contexto arranca con
 * {@code ddl-auto=validate}) y que los repositorios básicos leen y escriben sobre los datos semilla.
 * <p>Las aserciones no dependen de los cambios que deja {@code PruebaHumoDdlTest}; las escrituras se
 * revierten con {@code @Transactional}.
 */
@PruebaIntegracionMariaDb
@Order(2)
@DisplayName("Mapeo JPA y repositorios básicos")
class MapeoJpaRepositoriosTest {

    @Autowired EntityManager em;
    @Autowired UsuarioRepository usuarios;
    @Autowired ModuloSistemaRepository modulos;
    @Autowired EstadoAlertaRepository estadosAlerta;
    @Autowired MetodoPagoRepository metodosPago;
    @Autowired CategoriaRepository categorias;
    @Autowired MarcaRepository marcas;
    @Autowired ProductoRepository productos;
    @Autowired LoteProductoRepository lotes;
    @Autowired InventarioStockVendibleRepository stockVendible;
    @Autowired CajaSesionRepository cajas;
    @Autowired VentaRepository ventas;
    @Autowired DetalleVentaRepository detallesVenta;
    @Autowired ConfiguracionSistemaRepository configuracion;
    @Autowired BitacoraAuditoriaRepository bitacora;

    @Test
    @DisplayName("Hibernate valida 24 entidades (23 tablas mapeadas + vista) contra el esquema")
    void esquemaValidado() {
        assertThat(em.getMetamodel().getEntities()).hasSize(24);
    }

    @Test
    @DisplayName("Usuario con roles cargados por EntityGraph (usuario_rol)")
    void usuarioConRoles() {
        var admin = usuarios.findByUsername("admin").orElseThrow();
        assertThat(admin.getRoles()).extracting(Rol::getCodigo).containsExactly("ADMIN");
        assertThat(admin.getPasswordHash()).startsWith("$2a$12$");
        assertThat(admin.getFechaRegistro()).isNotNull();
    }

    @Test
    @DisplayName("Catálogos por código")
    void catalogos() {
        assertThat(estadosAlerta.findByCodigo("RETIRO").orElseThrow().getId()).isEqualTo(4);
        assertThat(metodosPago.findByCodigo("TRANSFERENCIA").orElseThrow().getRequiereReferenciaBancaria()).isTrue();
        assertThat(modulos.findByCodigo("CAJA_POS")).isPresent();
        assertThat(estadosAlerta.count()).isEqualTo(4);
    }

    @Test
    @Transactional
    @DisplayName("Producto, lotes y relaciones LAZY")
    void productoYLotes() {
        var adhesivo = productos.findByCodigoBarras("7501234567890").orElseThrow();
        assertThat(adhesivo.getStockTotal()).isEqualTo(19);
        assertThat(adhesivo.getMarca().getNombre()).isEqualTo("Lash Master Pro");
        assertThat(lotes.findByProductoIdOrderByIdAsc(adhesivo.getId()))
                .extracting(LoteProducto::getCodigoLote).containsExactly("LOT-2026-01", "LOT-2026-02");
        var urgencia = lotes.findByProductoIdAndCodigoLote(adhesivo.getId(), "LOT-2026-02").orElseThrow();
        assertThat(urgencia.getEstadoAlerta().getCodigo()).isEqualTo("URGENCIA");
        assertThat(urgencia.getPorcentajeDescuentoUrgencia()).isEqualByComparingTo("15.00");
    }

    @Test
    @DisplayName("Vista v_inventario_stock_vendible")
    void vistaStockVendible() {
        InventarioStockVendible pinza = stockVendible.findByCodigoBarras("7501234567892").orElseThrow();
        assertThat(pinza.getEsPerecedero()).isFalse();
        assertThat(pinza.getStockVendible()).isEqualByComparingTo("10");
        assertThat(stockVendible.findById(1).orElseThrow().getStockVendible()).isEqualByComparingTo("19");
        assertThat(stockVendible.findAll()).hasSize(3);
    }

    @Test
    @Transactional
    @DisplayName("Caja ABIERTA del cajero por la columna generada cajero_abierto_uq")
    void cajaAbiertaDelCajero() {
        var caja = cajas.findByCajeroAbiertoUq(4).orElseThrow();
        assertThat(caja.getEstadoCaja().getCodigo()).isEqualTo("ABIERTA");
        assertThat(caja.getCajero().getUsername()).isEqualTo("cajero1");
    }

    @Test
    @Transactional
    @DisplayName("Venta semilla con sus líneas por lote")
    void ventaConDetalles() {
        var venta = ventas.findByFolio("VTA-SEED-001").orElseThrow();
        assertThat(venta.getEstadoVenta().getCodigo()).isEqualTo("PAGADO");
        assertThat(venta.getTotal()).isEqualByComparingTo("577.50");
        assertThat(detallesVenta.findByVentaId(venta.getId())).hasSize(2);
    }

    @Test
    @DisplayName("Parámetros de configuración")
    void configuracion() {
        assertThat(configuracion.findByClave("DIAS_MAX_DEVOLUCION").orElseThrow().getValor()).isEqualTo("15");
        assertThat(configuracion.findByModuloSistemaCodigo("CAJA_POS")).hasSize(2);
    }

    @Test
    @Transactional
    @DisplayName("Alta de producto y lote: los DEFAULT de BD aplican vía @DynamicInsert")
    void altaProductoYLote() {
        var producto = new Producto();
        producto.setCodigoBarras("7509999999999");
        producto.setNombre("Producto de prueba JPA");
        producto.setPrecioCompraUltimo(new BigDecimal("10.00"));
        producto.setPrecioVentaSugerido(new BigDecimal("25.00"));
        producto.setCategoria(categorias.getReferenceById(2));
        producto.setMarca(marcas.getReferenceById(1));
        productos.saveAndFlush(producto);

        var lote = new LoteProducto();
        lote.setCodigoLote("LOT-JPA-01");
        lote.setFechaVencimiento(LocalDate.now().plusDays(120));
        lote.setStockInicial(5);
        lote.setStockActual(5);
        lote.setCostoCompraUnitario(new BigDecimal("10.00"));
        lote.setProducto(producto);
        lotes.saveAndFlush(lote);
        em.refresh(lote);

        assertThat(lote.getId()).isNotNull();
        assertThat(lote.getEstadoAlerta().getCodigo()).isEqualTo("NORMAL");
        assertThat(lote.getFechaIngreso()).isNotNull();
    }

    @Test
    @Transactional
    @DisplayName("Bitácora Append-Only: inserción con columnas JSON")
    void bitacoraAppendOnly() {
        long antes = bitacora.count();
        var evento = new BitacoraAuditoria();
        evento.setAccion("PRUEBA_MAPEO_JPA");
        evento.setEntidadAfectada("producto");
        evento.setIdRegistroAfectado("1");
        evento.setValorNuevoJson("{\"stock_total\": 19}");
        evento.setModuloSistema(modulos.findByCodigo("INVENTARIO").orElseThrow());
        evento.setUsuario(usuarios.getReferenceById(2));
        bitacora.save(evento);
        em.flush();
        em.clear();

        assertThat(bitacora.count()).isEqualTo(antes + 1);
        var leido = bitacora.findById(evento.getId()).orElseThrow();
        assertThat(leido.getValorNuevoJson()).contains("stock_total");
        assertThat(leido.getIpOrigen()).isEqualTo("127.0.0.1");
    }
}
