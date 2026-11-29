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
import lombok.Getter;
import lombok.Setter;
import mx.unam.dgtic.lashstore.domain.inventario.LoteProducto;
import mx.unam.dgtic.lashstore.domain.inventario.Merma;
import mx.unam.dgtic.lashstore.domain.inventario.Producto;
import org.hibernate.annotations.DynamicInsert;

import java.math.BigDecimal;

/**
 * Línea devuelta; en post-día siempre es defecto de fábrica y genera merma (ADR-001, tabla 21/24).
 * <p>Mapea la tabla {@code detalle_devolucion} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "detalle_devolucion")
@DynamicInsert
@Getter
@Setter
public class DetalleDevolucion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_devolucion")
    private Integer id;

    @Column(name = "cantidad_devuelta", nullable = false)
    @NotNull
    private Integer cantidadDevuelta;

    @Column(name = "monto_linea_reembolsado", nullable = false, precision = 10, scale = 2)
    @NotNull
    private BigDecimal montoLineaReembolsado;

    @Column(name = "es_defecto_fabrica", nullable = false)
    private Boolean esDefectoFabrica = Boolean.TRUE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_devolucion_venta", nullable = false)
    @NotNull
    private DevolucionVenta devolucionVenta;

    /** La FK compuesta (id_detalle_venta, id_producto, id_lote_producto) en BD garantiza coherencia con la venta. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_detalle_venta", nullable = false)
    @NotNull
    private DetalleVenta detalleVenta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    @NotNull
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_lote_producto", nullable = false)
    @NotNull
    private LoteProducto loteProducto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_merma_generada")
    private Merma mermaGenerada;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof DetalleDevolucion other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return DetalleDevolucion.class.hashCode();
    }

    @Override
    public String toString() {
        return "DetalleDevolucion{id=" + id + '}';
    }
}
