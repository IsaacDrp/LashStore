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
import lombok.Getter;
import lombok.Setter;
import mx.unam.dgtic.lashstore.domain.inventario.Merma;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.domain.ventas.DevolucionVenta;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * Metadatos de evidencia multimedia en Garage; origen exclusivo merma XOR devolución (RNF-03, tabla 22/24).
 * <p>Mapea la tabla {@code evidencia_archivo} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "evidencia_archivo")
@DynamicInsert
@Getter
@Setter
public class EvidenciaArchivo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_evidencia_archivo")
    private Integer id;

    /** Llave del objeto en el bucket Garage. */
    @Column(name = "object_key", nullable = false, length = 255)
    @NotNull
    @Size(max = 255)
    private String objectKey;

    @Column(name = "url_imgproxy", nullable = false, length = 500)
    @NotNull
    @Size(max = 500)
    private String urlImgproxy;

    @Column(name = "nombre_original", nullable = false, length = 150)
    @NotNull
    @Size(max = 150)
    private String nombreOriginal;

    @Column(name = "mime_type", nullable = false, length = 50)
    @Size(max = 50)
    private String mimeType = "image/webp";

    @Column(name = "tamano_bytes", nullable = false)
    @NotNull
    private Long tamanoBytes;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "hash_sha256", nullable = false, length = 64)
    @NotNull
    @Size(max = 64)
    private String hashSha256;

    @Column(name = "descripcion", length = 250)
    @Size(max = 250)
    private String descripcion = "";

    @Column(name = "fecha_carga", nullable = false)
    private LocalDateTime fechaCarga;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_merma")
    private Merma merma;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_devolucion_venta")
    private DevolucionVenta devolucionVenta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario_carga", nullable = false)
    @NotNull
    private Usuario usuarioCarga;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof EvidenciaArchivo other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return EvidenciaArchivo.class.hashCode();
    }

    @Override
    public String toString() {
        return "EvidenciaArchivo{id=" + id + '}';
    }
}
