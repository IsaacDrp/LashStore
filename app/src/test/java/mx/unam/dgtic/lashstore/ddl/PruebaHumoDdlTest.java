package mx.unam.dgtic.lashstore.ddl;

import mx.unam.dgtic.lashstore.soporte.InstalarDdlInitializer;
import mx.unam.dgtic.lashstore.soporte.PruebaIntegracionMariaDb;
import org.junit.jupiter.api.ClassOrderer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Prueba de humo del DDL en JUnit: mismas sentencias, mismo orden y mismas expectativas.
 * <p>Cada sentencia se ejecuta en autocommit (como cada {@code mariadb -e} en consola) y las pruebas dependen
 * del estado que dejan las anteriores, por eso el orden es fijo. Ver también {@link ClassOrderer}.
 */
@PruebaIntegracionMariaDb
@Order(1)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Prueba de humo del DDL (IADRP_DDL.sql)")
class PruebaHumoDdlTest {

    private static final String DEV = "INSERT INTO devolucion_venta (folio_devolucion,anio_mes_operacion,"
            + "monto_reembolsado,motivo,id_venta,id_caja_sesion_afectada,id_metodo_reembolso,id_usuario_procesa,"
            + "id_usuario_autoriza)";

    @Autowired
    private JdbcTemplate jdbc;

    @Value("${lashstore.db.name}")
    private String bd;

    private void pasa(String sql) {
        assertThatCode(() -> jdbc.execute(sql)).as("debía pasar: %s", sql).doesNotThrowAnyException();
    }

    private void falla(String sql) {
        assertThatThrownBy(() -> jdbc.execute(sql)).as("debía rechazarse: %s", sql)
                .isInstanceOf(DataAccessException.class);
    }

    private void igual(String sql, String esperado) {
        assertThat(jdbc.queryForObject(sql, String.class)).as(sql).isEqualTo(esperado);
    }

    // == Instalación limpia

    @Test @Order(1) @DisplayName("Instalación limpia: script completo")
    void scriptCompleto() {
        assertThat(InstalarDdlInitializer.sentenciasEjecutadas()).isPositive();
    }

    // == Conteos

    @Test @Order(10) @DisplayName("Conteo: 24 tablas")
    void tablas() {
        igual("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='" + bd
                + "' AND table_type='BASE TABLE'", "24");
    }

    @Test @Order(11) @DisplayName("Conteo: 1 vista")
    void vistas() {
        igual("SELECT COUNT(*) FROM information_schema.views WHERE table_schema='" + bd + "'", "1");
    }

    @Test @Order(12) @DisplayName("Conteo: 9 triggers")
    void triggers() {
        igual("SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema='" + bd + "'", "9");
    }

    @Test @Order(13) @DisplayName("Conteo: 16 parámetros")
    void parametros() {
        igual("SELECT COUNT(*) FROM configuracion_sistema", "16");
    }

    // == Invariante BR-09 (stock_total = suma de lotes = inicial - ventas pagadas - mermas)

    @Test @Order(20) @DisplayName("BR-09: productos descuadrados = 0")
    void productosDescuadrados() {
        igual("SELECT COUNT(*) FROM producto p WHERE p.stock_total <> (SELECT COALESCE(SUM(stock_actual),0) "
                + "FROM lote_producto l WHERE l.id_producto=p.id_producto AND l.activo)", "0");
    }

    @Test @Order(21) @DisplayName("BR-09: lotes descuadrados = 0")
    void lotesDescuadrados() {
        igual("""
                SELECT COUNT(*) FROM lote_producto l WHERE l.stock_actual <> l.stock_inicial
                  - COALESCE((SELECT SUM(d.cantidad) FROM detalle_venta d JOIN venta v USING(id_venta)
                              WHERE d.id_lote_producto=l.id_lote_producto AND v.id_estado_venta=2),0)
                  - COALESCE((SELECT SUM(m.cantidad) FROM merma m WHERE m.id_lote_producto=l.id_lote_producto),0)
                """, "0");
    }

    // == Caja

    @Test @Order(30) @DisplayName("Caja: rechaza segunda sesión ABIERTA del mismo cajero")
    void segundaSesionAbierta() {
        falla("INSERT INTO caja_sesion (monto_inicial_efectivo,id_estado_caja,id_cajero) VALUES (100,1,4)");
    }

    @Test @Order(31) @DisplayName("Caja: cerrar sesión 1")
    void cerrarSesion1() {
        pasa("UPDATE caja_sesion SET id_estado_caja=2, fecha_cierre=NOW() WHERE id_caja_sesion=1");
    }

    @Test @Order(32) @DisplayName("Caja: rechaza alterar importe de caja CERRADA")
    void alterarImporteCerrada() {
        falla("UPDATE caja_sesion SET total_ganancia_neta=0 WHERE id_caja_sesion=1");
    }

    @Test @Order(33) @DisplayName("Caja: rechaza alterar fecha_cierre de caja CERRADA")
    void alterarFechaCierreCerrada() {
        falla("UPDATE caja_sesion SET fecha_cierre=NOW()-INTERVAL 1 DAY WHERE id_caja_sesion=1");
    }

    @Test @Order(34) @DisplayName("Caja: permite agregar notas/auditor en caja CERRADA")
    void notasEnCerrada() {
        pasa("UPDATE caja_sesion SET notas='auditado', id_admin_auditor=1 WHERE id_caja_sesion=1");
    }

    @Test @Order(35) @DisplayName("Caja: rechaza borrar caja")
    void borrarCaja() {
        falla("DELETE FROM caja_sesion WHERE id_caja_sesion=1");
    }

    @Test @Order(36) @DisplayName("Caja: abrir nueva sesión tras cerrar")
    void abrirNuevaSesion() {
        pasa("INSERT INTO caja_sesion (id_caja_sesion,monto_inicial_efectivo,id_estado_caja,id_cajero) "
                + "VALUES (100,500,1,4)");
    }

    // == Venta

    @Test @Order(40) @DisplayName("Venta: rechaza venta nueva sobre caja CERRADA")
    void ventaSobreCajaCerrada() {
        falla("INSERT INTO venta (folio,id_estado_venta,id_metodo_pago,fecha_pago,id_asesor,id_cajero,"
                + "id_caja_sesion) VALUES ('H1',2,1,NOW(),4,4,1)");
    }

    @Test @Order(41) @DisplayName("Venta: rechaza modificar venta PAGADA de caja CERRADA")
    void modificarVentaPagadaCajaCerrada() {
        falla("UPDATE venta SET id_estado_venta=3 WHERE id_venta=1");
    }

    @Test @Order(42) @DisplayName("Venta: rechaza venta PAGADA sin método de pago")
    void ventaPagadaSinMetodo() {
        falla("INSERT INTO venta (folio,id_estado_venta,fecha_pago,id_asesor,id_cajero,id_caja_sesion) "
                + "VALUES ('H2',2,NOW(),4,4,100)");
    }

    @Test @Order(43) @DisplayName("Venta: ventas de prueba (hace 20 y 10 días)")
    void ventasDePrueba() {
        pasa("INSERT INTO venta (folio,id_estado_venta,id_metodo_pago,total,fecha_pago,id_asesor,id_cajero,"
                + "id_caja_sesion) VALUES ('H20',2,1,350,NOW()-INTERVAL 20 DAY,4,4,100),"
                + "('H10',2,1,350,NOW()-INTERVAL 10 DAY,4,4,100)");
    }

    // == Devoluciones (DIAS_MAX_DEVOLUCION = 15)

    @Test @Order(50) @DisplayName("Devolución: rechaza fuera de ventana (20 días)")
    void devolucionFueraDeVentana() {
        falla(DEV + " SELECT 'DH20',0,350,'defecto',id_venta,100,1,4,1 FROM venta WHERE folio='H20'");
    }

    @Test @Order(51) @DisplayName("Devolución: rechaza sobre caja CERRADA")
    void devolucionSobreCajaCerrada() {
        falla(DEV + " SELECT 'DHC',0,350,'defecto',id_venta,1,1,4,1 FROM venta WHERE folio='H10'");
    }

    @Test @Order(52) @DisplayName("Devolución: rechaza sobre carrito PENDIENTE")
    void devolucionSobreCarrito() {
        falla(DEV + " VALUES ('DHP',0,1,'x',2,100,1,4,1)");
    }

    @Test @Order(53) @DisplayName("Devolución: permite dentro de ventana (10 días)")
    void devolucionDentroDeVentana() {
        pasa(DEV + " SELECT 'DH10',0,350,'defecto',id_venta,100,1,4,1 FROM venta WHERE folio='H10'");
    }

    @Test @Order(54) @DisplayName("Devolución: días calculados por el trigger = 10")
    void diasCalculados() {
        igual("SELECT dias_transcurridos_compra FROM devolucion_venta WHERE folio_devolucion='DH10'", "10");
    }

    // == Bitácora, lotes y mermas

    @Test @Order(60) @DisplayName("Bitácora: rechaza UPDATE")
    void updateBitacora() {
        falla("UPDATE bitacora_auditoria SET accion='x'");
    }

    @Test @Order(61) @DisplayName("Bitácora: rechaza DELETE")
    void deleteBitacora() {
        falla("DELETE FROM bitacora_auditoria");
    }

    @Test @Order(62) @DisplayName("Lote: rechaza lote perecedero sin fecha de vencimiento")
    void lotePerecederoSinVencimiento() {
        falla("INSERT INTO lote_producto (codigo_lote,stock_inicial,stock_actual,costo_compra_unitario,id_producto) "
                + "VALUES ('HX',5,5,1,1)");
    }

    @Test @Order(63) @DisplayName("Merma: rechaza merma con lote de otro producto")
    void mermaLoteDeOtroProducto() {
        falla("INSERT INTO merma (cantidad,costo_unitario_historico,monto_total_perdida,fecha_limite_evidencia,"
                + "id_producto,id_lote_producto,id_usuario) VALUES (1,1,1,NOW(),1,3,2)");
    }
}
