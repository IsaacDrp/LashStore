package mx.unam.dgtic.lashstore.domain.catalogo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicInsert;

/**
 * Estado de la merma: PENDIENTE_EVIDENCIA, COMPLETADA, INCUMPLIDA (BR-11, tabla 13/24).
 * <p>Mapea la tabla {@code estado_merma} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "estado_merma")
@DynamicInsert
@Getter
@Setter
public class EstadoMerma {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_estado_merma")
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

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof EstadoMerma other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return EstadoMerma.class.hashCode();
    }

    @Override
    public String toString() {
        return "EstadoMerma{id=" + id + '}';
    }
}
