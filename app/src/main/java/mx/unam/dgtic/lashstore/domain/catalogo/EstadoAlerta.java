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
 * Semáforo de caducidad: NORMAL, PREVENTIVA, URGENCIA, RETIRO (BR-04, tabla 7/24).
 * <p>Mapea la tabla {@code estado_alerta} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "estado_alerta")
@DynamicInsert
@Getter
@Setter
public class EstadoAlerta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_estado_alerta")
    private Integer id;

    @Column(name = "codigo", nullable = false, length = 20)
    @NotNull
    @Size(max = 20)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 50)
    @NotNull
    @Size(max = 50)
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
        return o instanceof EstadoAlerta other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return EstadoAlerta.class.hashCode();
    }

    @Override
    public String toString() {
        return "EstadoAlerta{id=" + id + '}';
    }
}
