package mx.unam.dgtic.lashstore.domain.soporte;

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
import mx.unam.dgtic.lashstore.domain.seguridad.ModuloSistema;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * Bitácora Append-Only: los triggers rechazan UPDATE y DELETE (BR-15, RF-04, RNF-07, tabla 24/24).
 * <p>Mapea la tabla {@code bitacora_auditoria} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "bitacora_auditoria")
@DynamicInsert
@Immutable
public class BitacoraAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_bitacora_auditoria")
    private Long id;

    @Column(name = "fecha_evento", nullable = false)
    private LocalDateTime fechaEvento;

    @Column(name = "accion", nullable = false, length = 80)
    @NotNull
    @Size(max = 80)
    private String accion;

    @Column(name = "entidad_afectada", nullable = false, length = 50)
    @NotNull
    @Size(max = 50)
    private String entidadAfectada;

    @Column(name = "id_registro_afectado", nullable = false, length = 50)
    @NotNull
    @Size(max = 50)
    private String idRegistroAfectado;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "valor_anterior_json")
    private String valorAnteriorJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "valor_nuevo_json")
    private String valorNuevoJson;

    @Column(name = "ip_origen", nullable = false, length = 45)
    @Size(max = 45)
    private String ipOrigen = "127.0.0.1";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_modulo_sistema", nullable = false)
    @NotNull
    private ModuloSistema moduloSistema;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    @NotNull
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_autorizador")
    private Usuario usuarioAutorizador;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDateTime getFechaEvento() {
        return fechaEvento;
    }

    public void setFechaEvento(LocalDateTime fechaEvento) {
        this.fechaEvento = fechaEvento;
    }

    public String getAccion() {
        return accion;
    }

    public void setAccion(String accion) {
        this.accion = accion;
    }

    public String getEntidadAfectada() {
        return entidadAfectada;
    }

    public void setEntidadAfectada(String entidadAfectada) {
        this.entidadAfectada = entidadAfectada;
    }

    public String getIdRegistroAfectado() {
        return idRegistroAfectado;
    }

    public void setIdRegistroAfectado(String idRegistroAfectado) {
        this.idRegistroAfectado = idRegistroAfectado;
    }

    public String getValorAnteriorJson() {
        return valorAnteriorJson;
    }

    public void setValorAnteriorJson(String valorAnteriorJson) {
        this.valorAnteriorJson = valorAnteriorJson;
    }

    public String getValorNuevoJson() {
        return valorNuevoJson;
    }

    public void setValorNuevoJson(String valorNuevoJson) {
        this.valorNuevoJson = valorNuevoJson;
    }

    public String getIpOrigen() {
        return ipOrigen;
    }

    public void setIpOrigen(String ipOrigen) {
        this.ipOrigen = ipOrigen;
    }

    public ModuloSistema getModuloSistema() {
        return moduloSistema;
    }

    public void setModuloSistema(ModuloSistema moduloSistema) {
        this.moduloSistema = moduloSistema;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public Usuario getUsuarioAutorizador() {
        return usuarioAutorizador;
    }

    public void setUsuarioAutorizador(Usuario usuarioAutorizador) {
        this.usuarioAutorizador = usuarioAutorizador;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof BitacoraAuditoria other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return BitacoraAuditoria.class.hashCode();
    }

    @Override
    public String toString() {
        return "BitacoraAuditoria{id=" + id + '}';
    }
}
