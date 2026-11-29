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
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import mx.unam.dgtic.lashstore.domain.catalogo.MetodoPago;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import org.hibernate.annotations.DynamicInsert;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Devolución post-día en ventana móvil DIAS_MAX_DEVOLUCION (BR-12, ADR-001, tabla 20/24).
 * <p>Mapea la tabla {@code devolucion_venta} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "devolucion_venta")
@DynamicInsert
@Getter
@Setter
public class DevolucionVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_devolucion_venta")
    private Integer id;

    @Column(name = "folio_devolucion", nullable = false, length = 30)
    @NotNull
    @Size(max = 30)
    private String folioDevolucion;

    @Column(name = "fecha_devolucion", nullable = false)
    private LocalDateTime fechaDevolucion;

    /** AAAAMM; el trigger lo recalcula al insertar. */
    @Column(name = "anio_mes_operacion", nullable = false)
    @NotNull
    private Integer anioMesOperacion;

    /** Días naturales desde venta.fecha_pago; el trigger lo calcula al insertar. */
    @Column(name = "dias_transcurridos_compra", nullable = false)
    private Integer diasTranscurridosCompra = 0;

    @Column(name = "monto_reembolsado", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoReembolsado = BigDecimal.ZERO;

    @Column(name = "referencia_reembolso", length = 100)
    @Size(max = 100)
    private String referenciaReembolso = "";

    @Column(name = "motivo", nullable = false, length = 250)
    @NotNull
    @Size(max = 250)
    private String motivo;

    @Column(name = "observaciones", length = 500)
    @Size(max = 500)
    private String observaciones = "";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_venta", nullable = false)
    @NotNull
    private Venta venta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_caja_sesion_afectada", nullable = false)
    @NotNull
    private CajaSesion cajaSesionAfectada;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_metodo_reembolso", nullable = false)
    @NotNull
    private MetodoPago metodoReembolso;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario_procesa", nullable = false)
    @NotNull
    private Usuario usuarioProcesa;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario_autoriza", nullable = false)
    @NotNull
    private Usuario usuarioAutoriza;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof DevolucionVenta other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return DevolucionVenta.class.hashCode();
    }

    @Override
    public String toString() {
        return "DevolucionVenta{id=" + id + '}';
    }
}
