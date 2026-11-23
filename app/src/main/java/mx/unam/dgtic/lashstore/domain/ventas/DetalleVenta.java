package mx.unam.dgtic.lashstore.domain.ventas;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import mx.unam.dgtic.lashstore.domain.inventario.LoteProducto;
import mx.unam.dgtic.lashstore.domain.inventario.Producto;
import org.hibernate.annotations.DynamicInsert;

import java.math.BigDecimal;

/**
 * Línea de venta por lote (partición Split-Batch FEFO, BR-08, tabla 19/24).
 * <p>Mapea la tabla {@code detalle_venta} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "detalle_venta")
@DynamicInsert
public class DetalleVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_venta")
    private Integer id;

    @Column(name = "cantidad", nullable = false)
    @NotNull
    private Integer cantidad;

    /** Precio unitario bruto de lista. */
    @Column(name = "precio_venta_unitario", nullable = false, precision = 10, scale = 2)
    @NotNull
    private BigDecimal precioVentaUnitario;

    @Column(name = "descuento_unitario", nullable = false, precision = 10, scale = 2)
    private BigDecimal descuentoUnitario = BigDecimal.ZERO;

    @Column(name = "costo_compra_unitario", nullable = false, precision = 10, scale = 2)
    private BigDecimal costoCompraUnitario = BigDecimal.ZERO;

    /** cantidad * (precio_venta_unitario - descuento_unitario). */
    @Column(name = "subtotal_linea", nullable = false, precision = 10, scale = 2)
    @NotNull
    private BigDecimal subtotalLinea;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_venta", nullable = false)
    @NotNull
    private Venta venta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    @NotNull
    private Producto producto;

    /** La FK compuesta (id_producto, id_lote_producto) en BD impide asociar un lote de otro producto. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_lote_producto", nullable = false)
    @NotNull
    private LoteProducto loteProducto;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getCantidad() {
        return cantidad;
    }

    public void setCantidad(Integer cantidad) {
        this.cantidad = cantidad;
    }

    public BigDecimal getPrecioVentaUnitario() {
        return precioVentaUnitario;
    }

    public void setPrecioVentaUnitario(BigDecimal precioVentaUnitario) {
        this.precioVentaUnitario = precioVentaUnitario;
    }

    public BigDecimal getDescuentoUnitario() {
        return descuentoUnitario;
    }

    public void setDescuentoUnitario(BigDecimal descuentoUnitario) {
        this.descuentoUnitario = descuentoUnitario;
    }

    public BigDecimal getCostoCompraUnitario() {
        return costoCompraUnitario;
    }

    public void setCostoCompraUnitario(BigDecimal costoCompraUnitario) {
        this.costoCompraUnitario = costoCompraUnitario;
    }

    public BigDecimal getSubtotalLinea() {
        return subtotalLinea;
    }

    public void setSubtotalLinea(BigDecimal subtotalLinea) {
        this.subtotalLinea = subtotalLinea;
    }

    public Venta getVenta() {
        return venta;
    }

    public void setVenta(Venta venta) {
        this.venta = venta;
    }

    public Producto getProducto() {
        return producto;
    }

    public void setProducto(Producto producto) {
        this.producto = producto;
    }

    public LoteProducto getLoteProducto() {
        return loteProducto;
    }

    public void setLoteProducto(LoteProducto loteProducto) {
        this.loteProducto = loteProducto;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof DetalleVenta other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return DetalleVenta.class.hashCode();
    }

    @Override
    public String toString() {
        return "DetalleVenta{id=" + id + '}';
    }
}
