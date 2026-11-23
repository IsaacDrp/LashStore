package mx.unam.dgtic.lashstore.domain.catalogo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.DynamicInsert;

/**
 * Canal de origen: MOSTRADOR, WHATSAPP, MESSENGER, FACEBOOK (BR-03, tabla 10/24).
 * <p>Mapea la tabla {@code canal_venta} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "canal_venta")
@DynamicInsert
public class CanalVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_canal_venta")
    private Integer id;

    @Column(name = "codigo", nullable = false, length = 20)
    @NotNull
    @Size(max = 20)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 50)
    @NotNull
    @Size(max = 50)
    private String nombre;

    @Column(name = "requiere_logistica_entrega", nullable = false)
    private Boolean requiereLogisticaEntrega = Boolean.FALSE;

    @Column(name = "descripcion", length = 250)
    @Size(max = 250)
    private String descripcion = "";

    @Column(name = "activo", nullable = false)
    private Boolean activo = Boolean.TRUE;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public Boolean getRequiereLogisticaEntrega() {
        return requiereLogisticaEntrega;
    }

    public void setRequiereLogisticaEntrega(Boolean requiereLogisticaEntrega) {
        this.requiereLogisticaEntrega = requiereLogisticaEntrega;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof CanalVenta other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return CanalVenta.class.hashCode();
    }

    @Override
    public String toString() {
        return "CanalVenta{id=" + id + '}';
    }
}
