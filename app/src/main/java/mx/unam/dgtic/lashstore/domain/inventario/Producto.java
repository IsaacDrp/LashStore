package mx.unam.dgtic.lashstore.domain.inventario;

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
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import mx.unam.dgtic.lashstore.domain.catalogo.Categoria;
import mx.unam.dgtic.lashstore.domain.catalogo.Marca;
import org.hibernate.annotations.DynamicInsert;

import java.math.BigDecimal;

/**
 * Producto del catálogo; los umbrales de alerta propios prevalecen sobre los globales (tabla 14/24).
 * <p>Mapea la tabla {@code producto} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "producto")
@DynamicInsert
@Getter
@Setter
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto")
    private Integer id;

    @Column(name = "codigo_barras", nullable = false, length = 50)
    @NotNull
    @Size(max = 50)
    private String codigoBarras;

    @Column(name = "nombre", nullable = false, length = 100)
    @NotNull
    @Size(max = 100)
    private String nombre;

    @Column(name = "descripcion", length = 250)
    @Size(max = 250)
    private String descripcion = "";

    @Column(name = "precio_compra_ultimo", nullable = false, precision = 10, scale = 2)
    @NotNull
    private BigDecimal precioCompraUltimo;

    @Column(name = "precio_venta_sugerido", nullable = false, precision = 10, scale = 2)
    @NotNull
    private BigDecimal precioVentaSugerido;

    /** Existencia física total = suma de stock_actual de lotes activos (desnormalización controlada, BR-09). */
    @Column(name = "stock_total", nullable = false)
    private Integer stockTotal = 0;

    @Column(name = "stock_minimo", nullable = false)
    private Integer stockMinimo = 5;

    @Column(name = "es_perecedero", nullable = false)
    private Boolean esPerecedero = Boolean.TRUE;

    @Column(name = "dias_alerta_preventiva", nullable = false)
    private Integer diasAlertaPreventiva = 60;

    @Column(name = "dias_advertencia_urgencia", nullable = false)
    private Integer diasAdvertenciaUrgencia = 30;

    /** Llave del objeto en Garage/S3 para la fotografía principal del producto (firmada al vuelo por imgproxy). */
    @Column(name = "imagen_object_key", length = 255)
    @Size(max = 255)
    private String imagenObjectKey;

    @Column(name = "activo", nullable = false)
    private Boolean activo = Boolean.TRUE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_categoria", nullable = false)
    @NotNull
    private Categoria categoria;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_marca", nullable = false)
    @NotNull
    private Marca marca;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Producto other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Producto.class.hashCode();
    }

    @Override
    public String toString() {
        return "Producto{id=" + id + '}';
    }
}
