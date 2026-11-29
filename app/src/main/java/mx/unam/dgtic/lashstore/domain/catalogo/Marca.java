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
 * Marca / fabricante con datos de contacto del proveedor (ADR-004, tabla 6/24).
 * <p>Mapea la tabla {@code marca} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "marca")
@DynamicInsert
@Getter
@Setter
public class Marca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_marca")
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 50)
    @NotNull
    @Size(max = 50)
    private String nombre;

    @Column(name = "contacto", length = 100)
    @Size(max = 100)
    private String contacto = "";

    @Column(name = "telefono", length = 20)
    @Size(max = 20)
    private String telefono = "";

    @Column(name = "activo", nullable = false)
    private Boolean activo = Boolean.TRUE;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Marca other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Marca.class.hashCode();
    }

    @Override
    public String toString() {
        return "Marca{id=" + id + '}';
    }
}
