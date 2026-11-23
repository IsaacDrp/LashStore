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
import mx.unam.dgtic.lashstore.domain.catalogo.EstadoCaja;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import org.hibernate.annotations.DynamicInsert;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Turno de caja; sesión ABIERTA única por cajero y cierre inmutable (BR-13, BR-14, tabla 17/24).
 * <p>Mapea la tabla {@code caja_sesion} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "caja_sesion")
@DynamicInsert
public class CajaSesion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_caja_sesion")
    private Integer id;

    @Column(name = "fecha_apertura", nullable = false)
    private LocalDateTime fechaApertura;

    @Column(name = "fecha_cierre")
    private LocalDateTime fechaCierre;

    @Column(name = "monto_inicial_efectivo", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoInicialEfectivo = BigDecimal.ZERO;

    @Column(name = "monto_final_efectivo_esperado", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoFinalEfectivoEsperado = BigDecimal.ZERO;

    @Column(name = "monto_final_efectivo_real", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoFinalEfectivoReal = BigDecimal.ZERO;

    @Column(name = "diferencia_efectivo", nullable = false, precision = 10, scale = 2)
    private BigDecimal diferenciaEfectivo = BigDecimal.ZERO;

    @Column(name = "total_ventas_efectivo", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalVentasEfectivo = BigDecimal.ZERO;

    @Column(name = "total_ventas_transferencia", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalVentasTransferencia = BigDecimal.ZERO;

    @Column(name = "total_ventas_tarjeta", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalVentasTarjeta = BigDecimal.ZERO;

    @Column(name = "total_reembolsos_devolucion", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalReembolsosDevolucion = BigDecimal.ZERO;

    @Column(name = "total_ingresos_brutos", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalIngresosBrutos = BigDecimal.ZERO;

    @Column(name = "total_ganancia_neta", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalGananciaNeta = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_estado_caja", nullable = false)
    private EstadoCaja estadoCaja;

    @Column(name = "notas", length = 250)
    @Size(max = 250)
    private String notas = "";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cajero", nullable = false)
    @NotNull
    private Usuario cajero;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_admin_auditor")
    private Usuario adminAuditor;

    /** Columna virtual generada por MariaDB (id_cajero si ABIERTA); solo lectura. */
    @Column(name = "cajero_abierto_uq", insertable = false, updatable = false)
    private Integer cajeroAbiertoUq;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public LocalDateTime getFechaApertura() {
        return fechaApertura;
    }

    public void setFechaApertura(LocalDateTime fechaApertura) {
        this.fechaApertura = fechaApertura;
    }

    public LocalDateTime getFechaCierre() {
        return fechaCierre;
    }

    public void setFechaCierre(LocalDateTime fechaCierre) {
        this.fechaCierre = fechaCierre;
    }

    public BigDecimal getMontoInicialEfectivo() {
        return montoInicialEfectivo;
    }

    public void setMontoInicialEfectivo(BigDecimal montoInicialEfectivo) {
        this.montoInicialEfectivo = montoInicialEfectivo;
    }

    public BigDecimal getMontoFinalEfectivoEsperado() {
        return montoFinalEfectivoEsperado;
    }

    public void setMontoFinalEfectivoEsperado(BigDecimal montoFinalEfectivoEsperado) {
        this.montoFinalEfectivoEsperado = montoFinalEfectivoEsperado;
    }

    public BigDecimal getMontoFinalEfectivoReal() {
        return montoFinalEfectivoReal;
    }

    public void setMontoFinalEfectivoReal(BigDecimal montoFinalEfectivoReal) {
        this.montoFinalEfectivoReal = montoFinalEfectivoReal;
    }

    public BigDecimal getDiferenciaEfectivo() {
        return diferenciaEfectivo;
    }

    public void setDiferenciaEfectivo(BigDecimal diferenciaEfectivo) {
        this.diferenciaEfectivo = diferenciaEfectivo;
    }

    public BigDecimal getTotalVentasEfectivo() {
        return totalVentasEfectivo;
    }

    public void setTotalVentasEfectivo(BigDecimal totalVentasEfectivo) {
        this.totalVentasEfectivo = totalVentasEfectivo;
    }

    public BigDecimal getTotalVentasTransferencia() {
        return totalVentasTransferencia;
    }

    public void setTotalVentasTransferencia(BigDecimal totalVentasTransferencia) {
        this.totalVentasTransferencia = totalVentasTransferencia;
    }

    public BigDecimal getTotalVentasTarjeta() {
        return totalVentasTarjeta;
    }

    public void setTotalVentasTarjeta(BigDecimal totalVentasTarjeta) {
        this.totalVentasTarjeta = totalVentasTarjeta;
    }

    public BigDecimal getTotalReembolsosDevolucion() {
        return totalReembolsosDevolucion;
    }

    public void setTotalReembolsosDevolucion(BigDecimal totalReembolsosDevolucion) {
        this.totalReembolsosDevolucion = totalReembolsosDevolucion;
    }

    public BigDecimal getTotalIngresosBrutos() {
        return totalIngresosBrutos;
    }

    public void setTotalIngresosBrutos(BigDecimal totalIngresosBrutos) {
        this.totalIngresosBrutos = totalIngresosBrutos;
    }

    public BigDecimal getTotalGananciaNeta() {
        return totalGananciaNeta;
    }

    public void setTotalGananciaNeta(BigDecimal totalGananciaNeta) {
        this.totalGananciaNeta = totalGananciaNeta;
    }

    public EstadoCaja getEstadoCaja() {
        return estadoCaja;
    }

    public void setEstadoCaja(EstadoCaja estadoCaja) {
        this.estadoCaja = estadoCaja;
    }

    public String getNotas() {
        return notas;
    }

    public void setNotas(String notas) {
        this.notas = notas;
    }

    public Usuario getCajero() {
        return cajero;
    }

    public void setCajero(Usuario cajero) {
        this.cajero = cajero;
    }

    public Usuario getAdminAuditor() {
        return adminAuditor;
    }

    public void setAdminAuditor(Usuario adminAuditor) {
        this.adminAuditor = adminAuditor;
    }

    public Integer getCajeroAbiertoUq() {
        return cajeroAbiertoUq;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof CajaSesion other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return CajaSesion.class.hashCode();
    }

    @Override
    public String toString() {
        return "CajaSesion{id=" + id + '}';
    }
}
