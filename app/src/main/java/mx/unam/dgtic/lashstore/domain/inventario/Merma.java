package mx.unam.dgtic.lashstore.domain.inventario;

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
import mx.unam.dgtic.lashstore.domain.catalogo.EstadoMerma;
import mx.unam.dgtic.lashstore.domain.catalogo.MotivoMerma;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import org.hibernate.annotations.DynamicInsert;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Merma diferible con SLA de evidencia (BR-10, BR-11, tabla 16/24).
 * <p>Mapea la tabla {@code merma} de {@code doc/IADRP_DDL.sql}. Con
 * {@code @DynamicInsert} las columnas nulas se omiten del INSERT para que apliquen los DEFAULT de la BD.
 */
@Entity
@Table(name = "merma")
@DynamicInsert
@Getter
@Setter
public class Merma {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_merma")
    private Integer id;

    @Column(name = "cantidad", nullable = false)
    @NotNull
    private Integer cantidad;

    @Column(name = "costo_unitario_historico", nullable = false, precision = 10, scale = 2)
    @NotNull
    private BigDecimal costoUnitarioHistorico;

    @Column(name = "monto_total_perdida", nullable = false, precision = 10, scale = 2)
    @NotNull
    private BigDecimal montoTotalPerdida;

    @Column(name = "observaciones", length = 500)
    @Size(max = 500)
    private String observaciones = "";

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;

    @Column(name = "fecha_limite_evidencia", nullable = false)
    @NotNull
    private LocalDateTime fechaLimiteEvidencia;

    @Column(name = "fecha_completado")
    private LocalDateTime fechaCompletado;

    @Column(name = "alerta_admin_enviada", nullable = false)
    private Boolean alertaAdminEnviada = Boolean.FALSE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_motivo_merma", nullable = false)
    private MotivoMerma motivoMerma;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_estado_merma", nullable = false)
    private EstadoMerma estadoMerma;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    @NotNull
    private Producto producto;

    /** La FK compuesta (id_producto, id_lote_producto) en BD impide asociar un lote de otro producto. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_lote_producto", nullable = false)
    @NotNull
    private LoteProducto loteProducto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    @NotNull
    private Usuario usuario;

    /** Firma ADMIN en AJUSTE_FALTANTE o regularización de INCUMPLIDA. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_autoriza_merma")
    private Usuario usuarioAutorizaMerma;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Merma other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Merma.class.hashCode();
    }

    @Override
    public String toString() {
        return "Merma{id=" + id + '}';
    }
}
