package mx.unam.dgtic.lashstore.domain.inventario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;

/**
 * Proyección de solo lectura de la vista {@code v_inventario_stock_vendible}: separa la existencia física
 * total ({@code producto.stock_total}) del stock vendible, que excluye lotes en RETIRO o caducados (BR-05).
 */
@Entity
@Immutable
@Table(name = "v_inventario_stock_vendible")
public class InventarioStockVendible {

    @Id
    @Column(name = "id_producto")
    private Integer idProducto;

    @Column(name = "codigo_barras")
    private String codigoBarras;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "es_perecedero")
    private Boolean esPerecedero;

    @Column(name = "precio_venta_sugerido")
    private BigDecimal precioVentaSugerido;

    @Column(name = "stock_minimo")
    private Integer stockMinimo;

    @Column(name = "stock_fisico_total")
    private Integer stockFisicoTotal;

    @Column(name = "stock_vendible")
    private BigDecimal stockVendible;

    @Column(name = "stock_bloqueado_retiro")
    private BigDecimal stockBloqueadoRetiro;

    @Column(name = "alerta_stock_vendible_bajo")
    private Boolean alertaStockVendibleBajo;

    protected InventarioStockVendible() {
    }

    public Integer getIdProducto() {
        return idProducto;
    }

    public String getCodigoBarras() {
        return codigoBarras;
    }

    public String getNombre() {
        return nombre;
    }

    public Boolean getEsPerecedero() {
        return esPerecedero;
    }

    public BigDecimal getPrecioVentaSugerido() {
        return precioVentaSugerido;
    }

    public Integer getStockMinimo() {
        return stockMinimo;
    }

    public Integer getStockFisicoTotal() {
        return stockFisicoTotal;
    }

    /** Suma de existencias vendibles (MariaDB tipa {@code SUM(INT)} como DECIMAL). */
    public BigDecimal getStockVendible() {
        return stockVendible;
    }

    public BigDecimal getStockBloqueadoRetiro() {
        return stockBloqueadoRetiro;
    }

    public Boolean getAlertaStockVendibleBajo() {
        return alertaStockVendibleBajo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof InventarioStockVendible other && idProducto != null && idProducto.equals(other.idProducto);
    }

    @Override
    public int hashCode() {
        return InventarioStockVendible.class.hashCode();
    }

    @Override
    public String toString() {
        return "InventarioStockVendible{idProducto=" + idProducto + ", stockVendible=" + stockVendible + '}';
    }
}
