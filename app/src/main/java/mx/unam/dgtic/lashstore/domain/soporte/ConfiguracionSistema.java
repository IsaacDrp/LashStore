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
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Parámetro configurable por vista con rango y valor por defecto (BR-01, tabla 23/24).
 * <p>Mapea la tabla {@code configuracion_sistema} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "configuracion_sistema")
@DynamicInsert
public class ConfiguracionSistema {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_configuracion")
    private Integer id;

    @Column(name = "clave", nullable = false, length = 60)
    @NotNull
    @Size(max = 60)
    private String clave;

    @Column(name = "valor", nullable = false, length = 250)
    @NotNull
    @Size(max = 250)
    private String valor;

    @Column(name = "tipo_dato", nullable = false, length = 20)
    @Size(max = 20)
    private String tipoDato = "STRING";

    @Column(name = "rango_valido", nullable = false, length = 100)
    @Size(max = 100)
    private String rangoValido = "NO_VACIO";

    @Column(name = "valor_defecto", nullable = false, length = 250)
    @Size(max = 250)
    private String valorDefecto = "";

    @Column(name = "editable_en_vista", nullable = false)
    private Boolean editableEnVista = Boolean.TRUE;

    @Column(name = "descripcion", length = 250)
    @Size(max = 250)
    private String descripcion = "";

    @UpdateTimestamp
    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_modulo_sistema", nullable = false)
    private ModuloSistema moduloSistema;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_modifico")
    private Usuario usuarioModifico;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getClave() {
        return clave;
    }

    public void setClave(String clave) {
        this.clave = clave;
    }

    public String getValor() {
        return valor;
    }

    public void setValor(String valor) {
        this.valor = valor;
    }

    public String getTipoDato() {
        return tipoDato;
    }

    public void setTipoDato(String tipoDato) {
        this.tipoDato = tipoDato;
    }

    public String getRangoValido() {
        return rangoValido;
    }

    public void setRangoValido(String rangoValido) {
        this.rangoValido = rangoValido;
    }

    public String getValorDefecto() {
        return valorDefecto;
    }

    public void setValorDefecto(String valorDefecto) {
        this.valorDefecto = valorDefecto;
    }

    public Boolean getEditableEnVista() {
        return editableEnVista;
    }

    public void setEditableEnVista(Boolean editableEnVista) {
        this.editableEnVista = editableEnVista;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public LocalDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }

    public void setFechaActualizacion(LocalDateTime fechaActualizacion) {
        this.fechaActualizacion = fechaActualizacion;
    }

    public ModuloSistema getModuloSistema() {
        return moduloSistema;
    }

    public void setModuloSistema(ModuloSistema moduloSistema) {
        this.moduloSistema = moduloSistema;
    }

    public Usuario getUsuarioModifico() {
        return usuarioModifico;
    }

    public void setUsuarioModifico(Usuario usuarioModifico) {
        this.usuarioModifico = usuarioModifico;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof ConfiguracionSistema other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return ConfiguracionSistema.class.hashCode();
    }

    @Override
    public String toString() {
        return "ConfiguracionSistema{id=" + id + '}';
    }
}
