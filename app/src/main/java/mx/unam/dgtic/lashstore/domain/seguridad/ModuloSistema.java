package mx.unam.dgtic.lashstore.domain.seguridad;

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
 * Vista administrable del sistema para gobierno contextual de parámetros (BR-01, tabla 4/24).
 * <p>Mapea la tabla {@code modulo_sistema} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "modulo_sistema")
@DynamicInsert
@Getter
@Setter
public class ModuloSistema {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_modulo_sistema")
    private Integer id;

    @Column(name = "codigo", nullable = false, length = 30)
    @NotNull
    @Size(max = 30)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 60)
    @NotNull
    @Size(max = 60)
    private String nombre;

    @Column(name = "ruta_vista", nullable = false, length = 100)
    @NotNull
    @Size(max = 100)
    private String rutaVista;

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
        return o instanceof ModuloSistema other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return ModuloSistema.class.hashCode();
    }

    @Override
    public String toString() {
        return "ModuloSistema{id=" + id + '}';
    }
}
