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
 * Motivo de merma: CADUCIDAD, DANO_FISICO, DEFECTO_FABRICA, AJUSTE_FALTANTE (tabla 12/24).
 * <p>Mapea la tabla {@code motivo_merma} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "motivo_merma")
@DynamicInsert
public class MotivoMerma {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_motivo_merma")
    private Integer id;

    @Column(name = "codigo", nullable = false, length = 30)
    @NotNull
    @Size(max = 30)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 60)
    @NotNull
    @Size(max = 60)
    private String nombre;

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
        return o instanceof MotivoMerma other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return MotivoMerma.class.hashCode();
    }

    @Override
    public String toString() {
        return "MotivoMerma{id=" + id + '}';
    }
}
