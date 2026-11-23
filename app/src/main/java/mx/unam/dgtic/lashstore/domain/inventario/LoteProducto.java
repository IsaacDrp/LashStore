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
import mx.unam.dgtic.lashstore.domain.catalogo.EstadoAlerta;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import org.hibernate.annotations.DynamicInsert;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Lote de recepción con costo histórico; base de la rotación FEFO/FIFO (ADR-004, ADR-007, tabla 15/24).
 * <p>Mapea la tabla {@code lote_producto} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "lote_producto")
@DynamicInsert
public class LoteProducto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_lote_producto")
    private Integer id;

    @Column(name = "codigo_lote", nullable = false, length = 50)
    @NotNull
    @Size(max = 50)
    private String codigoLote;

    @Column(name = "fecha_ingreso", nullable = false)
    private LocalDateTime fechaIngreso;

    /** Obligatoria en perecederos; el trigger la fuerza a NULL en no perecederos. */
    @Column(name = "fecha_vencimiento")
    private LocalDate fechaVencimiento;

    @Column(name = "stock_inicial", nullable = false)
    @NotNull
    private Integer stockInicial;

    @Column(name = "stock_actual", nullable = false)
    @NotNull
    private Integer stockActual;

    @Column(name = "costo_compra_unitario", nullable = false, precision = 10, scale = 2)
    @NotNull
    private BigDecimal costoCompraUnitario;

    @Column(name = "porcentaje_descuento_urgencia", nullable = false, precision = 5, scale = 2)
    private BigDecimal porcentajeDescuentoUrgencia = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_autoriza_descuento")
    private Usuario usuarioAutorizaDescuento;

    /** Semáforo materializado por Scheduler + Lazy Evaluation (default NORMAL). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_estado_alerta", nullable = false)
    private EstadoAlerta estadoAlerta;

    @Column(name = "activo", nullable = false)
    private Boolean activo = Boolean.TRUE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    @NotNull
    private Producto producto;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getCodigoLote() {
        return codigoLote;
    }

    public void setCodigoLote(String codigoLote) {
        this.codigoLote = codigoLote;
    }

    public LocalDateTime getFechaIngreso() {
        return fechaIngreso;
    }

    public void setFechaIngreso(LocalDateTime fechaIngreso) {
        this.fechaIngreso = fechaIngreso;
    }

    public LocalDate getFechaVencimiento() {
        return fechaVencimiento;
    }

    public void setFechaVencimiento(LocalDate fechaVencimiento) {
        this.fechaVencimiento = fechaVencimiento;
    }

    public Integer getStockInicial() {
        return stockInicial;
    }

    public void setStockInicial(Integer stockInicial) {
        this.stockInicial = stockInicial;
    }

    public Integer getStockActual() {
        return stockActual;
    }

    public void setStockActual(Integer stockActual) {
        this.stockActual = stockActual;
    }

    public BigDecimal getCostoCompraUnitario() {
        return costoCompraUnitario;
    }

    public void setCostoCompraUnitario(BigDecimal costoCompraUnitario) {
        this.costoCompraUnitario = costoCompraUnitario;
    }

    public BigDecimal getPorcentajeDescuentoUrgencia() {
        return porcentajeDescuentoUrgencia;
    }

    public void setPorcentajeDescuentoUrgencia(BigDecimal porcentajeDescuentoUrgencia) {
        this.porcentajeDescuentoUrgencia = porcentajeDescuentoUrgencia;
    }

    public Usuario getUsuarioAutorizaDescuento() {
        return usuarioAutorizaDescuento;
    }

    public void setUsuarioAutorizaDescuento(Usuario usuarioAutorizaDescuento) {
        this.usuarioAutorizaDescuento = usuarioAutorizaDescuento;
    }

    public EstadoAlerta getEstadoAlerta() {
        return estadoAlerta;
    }

    public void setEstadoAlerta(EstadoAlerta estadoAlerta) {
        this.estadoAlerta = estadoAlerta;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    public Producto getProducto() {
        return producto;
    }

    public void setProducto(Producto producto) {
        this.producto = producto;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof LoteProducto other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return LoteProducto.class.hashCode();
    }

    @Override
    public String toString() {
        return "LoteProducto{id=" + id + '}';
    }
}
