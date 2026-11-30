package mx.unam.dgtic.lashstore.domain.inventario;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.hibernate.type.NumericBooleanConverter;

import java.math.BigDecimal;

/**
 * Proyección de solo lectura de la vista {@code v_inventario_stock_vendible}: separa la existencia física
 * total ({@code producto.stock_total}) del stock vendible, que excluye lotes en RETIRO o caducados (BR-05).
 */
@Entity
@Immutable
@Table(name = "v_inventario_stock_vendible")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventarioStockVendible {

    @Id
    @Column(name = "id_producto")
    private Integer idProducto;

    @Column(name = "codigo_barras")
    private String codigoBarras;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "imagen_object_key")
    private String imagenObjectKey;

    @Column(name = "es_perecedero")
    private Boolean esPerecedero;

    @Column(name = "precio_venta_sugerido")
    private BigDecimal precioVentaSugerido;

    @Column(name = "stock_minimo")
    private Integer stockMinimo;

    @Column(name = "stock_fisico_total")
    private Integer stockFisicoTotal;

    /** Suma de existencias vendibles (MariaDB tipa {@code SUM(INT)} como DECIMAL). */
    @Column(name = "stock_vendible")
    private BigDecimal stockVendible;

    @Column(name = "stock_bloqueado_retiro")
    private BigDecimal stockBloqueadoRetiro;

    /** MariaDB 11.8 tipa la expresión {@code CASE ... THEN TRUE ELSE FALSE END} de la vista como INT(1). */
    @Column(name = "alerta_stock_vendible_bajo")
    @Convert(converter = NumericBooleanConverter.class)
    private Boolean alertaStockVendibleBajo;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof InventarioStockVendible other && idProducto != null && idProducto.equals(other.getIdProducto());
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
