package mx.unam.dgtic.lashstore.service.inventario;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.domain.soporte.ConfiguracionSistema;
import mx.unam.dgtic.lashstore.repository.soporte.ConfiguracionSistemaRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Implementación transaccional del motor híbrido del semáforo de caducidad siguiendo el
 * protocolo único de bloqueo pesimista {@code ADR-007} ({@code producto ASC -> lote_producto ASC}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SemaforoCaducidadServiceImpl implements SemaforoCaducidadService {

    private static final String CLAVE_DIAS_PREVENTIVA = "DIAS_ALERTA_PREVENTIVA";
    private static final String CLAVE_DIAS_URGENCIA = "DIAS_ADVERTENCIA_URGENCIA";
    private static final int DEFAULT_DIAS_PREVENTIVA = 60;
    private static final int DEFAULT_DIAS_URGENCIA = 30;

    private final JdbcClient jdbcClient;
    private final ConfiguracionSistemaRepository configuracionSistemaRepository;
    private final EntityManager entityManager;
    private final Clock clock;

    @Override
    public int calcularIdEstadoAlerta(
            boolean esPerecedero,
            LocalDate fechaVencimiento,
            LocalDate hoy,
            int diasAlertaPreventiva,
            int diasAdvertenciaUrgencia) {
        if (!esPerecedero) {
            return ESTADO_NORMAL;
        }
        if (fechaVencimiento == null) {
            throw new IllegalArgumentException("La fecha de vencimiento es obligatoria para productos perecederos");
        }
        if (hoy == null) {
            throw new IllegalArgumentException("La fecha de referencia es obligatoria");
        }
        long diasRestantes = ChronoUnit.DAYS.between(hoy, fechaVencimiento);
        if (diasRestantes <= 0) {
            return ESTADO_RETIRO;
        }
        if (diasRestantes <= diasAdvertenciaUrgencia) {
            return ESTADO_URGENCIA;
        }
        if (diasRestantes <= diasAlertaPreventiva) {
            return ESTADO_PREVENTIVA;
        }
        return ESTADO_NORMAL;
    }

    @Override
    public String obtenerCodigoPorId(int idEstadoAlerta) {
        return switch (idEstadoAlerta) {
            case ESTADO_NORMAL -> "NORMAL";
            case ESTADO_PREVENTIVA -> "PREVENTIVA";
            case ESTADO_URGENCIA -> "URGENCIA";
            case ESTADO_RETIRO -> "RETIRO";
            default -> throw new IllegalArgumentException("Identificador de estado de alerta desconocido: " + idEstadoAlerta);
        };
    }

    @Override
    @Transactional
    public int sincronizarTodosLosLotesActivos() {
        List<LoteEvaluacionRow> candidatos = jdbcClient.sql("""
                SELECT lp.id_lote_producto,
                       lp.id_producto,
                       lp.fecha_vencimiento,
                       lp.id_estado_alerta,
                       p.es_perecedero,
                       p.dias_alerta_preventiva,
                       p.dias_advertencia_urgencia
                FROM lote_producto lp
                JOIN producto p ON p.id_producto = lp.id_producto
                WHERE lp.activo = TRUE
                  AND p.es_perecedero = TRUE
                  AND lp.id_estado_alerta <> 4
                ORDER BY lp.id_producto ASC, lp.id_lote_producto ASC
                """)
                .query(SemaforoCaducidadServiceImpl::mapearEvaluacion)
                .list();

        return sincronizarCandidatos(candidatos);
    }

    @Override
    @Transactional
    public int sincronizarLotesPorProductos(Collection<Integer> idsProductos) {
        if (idsProductos == null || idsProductos.isEmpty()) {
            return 0;
        }
        List<Integer> idsOrdenados = new ArrayList<>(new TreeSet<>(idsProductos));
        List<LoteEvaluacionRow> candidatos = jdbcClient.sql("""
                SELECT lp.id_lote_producto,
                       lp.id_producto,
                       lp.fecha_vencimiento,
                       lp.id_estado_alerta,
                       p.es_perecedero,
                       p.dias_alerta_preventiva,
                       p.dias_advertencia_urgencia
                FROM lote_producto lp
                JOIN producto p ON p.id_producto = lp.id_producto
                WHERE lp.id_producto IN (:idsProductos)
                  AND lp.activo = TRUE
                  AND p.es_perecedero = TRUE
                  AND lp.id_estado_alerta <> 4
                ORDER BY lp.id_producto ASC, lp.id_lote_producto ASC
                """)
                .param("idsProductos", idsOrdenados)
                .query(SemaforoCaducidadServiceImpl::mapearEvaluacion)
                .list();

        return sincronizarCandidatos(candidatos);
    }

    private int sincronizarCandidatos(List<LoteEvaluacionRow> candidatos) {
        if (candidatos.isEmpty()) {
            return 0;
        }
        UmbralesGlobales globales = cargarUmbralesGlobales();
        LocalDate hoy = LocalDate.now(clock);

        Set<Integer> idsProductosDesfasados = new TreeSet<>();
        Set<Integer> idsLotesDesfasados = new TreeSet<>();

        for (LoteEvaluacionRow row : candidatos) {
            int preventivaEfectiva = resolverUmbral(row.diasAlertaPreventivaProducto(), globales.preventiva());
            int urgenciaEfectiva = resolverUmbral(row.diasAdvertenciaUrgenciaProducto(), globales.urgencia());
            int estadoCalculado = calcularIdEstadoAlerta(
                    row.esPerecedero(),
                    row.fechaVencimiento(),
                    hoy,
                    preventivaEfectiva,
                    urgenciaEfectiva
            );
            if (estadoCalculado != row.idEstadoAlertaActual()) {
                idsProductosDesfasados.add(row.idProducto());
                idsLotesDesfasados.add(row.idLoteProducto());
            }
        }

        if (idsLotesDesfasados.isEmpty()) {
            return 0;
        }

        // Paso 1 ADR-007: Bloqueo de producto por PK ascendente
        List<ProductoUmbralBloqueado> productosBloqueados = jdbcClient.sql("""
                SELECT id_producto, es_perecedero, dias_alerta_preventiva, dias_advertencia_urgencia
                FROM producto
                WHERE id_producto IN (:idsProductos)
                ORDER BY id_producto ASC
                FOR UPDATE
                """)
                .param("idsProductos", new ArrayList<>(idsProductosDesfasados))
                .query((rs, rowNum) -> new ProductoUmbralBloqueado(
                        rs.getInt("id_producto"),
                        rs.getBoolean("es_perecedero"),
                        rs.getObject("dias_alerta_preventiva", Integer.class),
                        rs.getObject("dias_advertencia_urgencia", Integer.class)
                ))
                .list();

        Map<Integer, ProductoUmbralBloqueado> productosPorId = new LinkedHashMap<>();
        for (ProductoUmbralBloqueado p : productosBloqueados) {
            productosPorId.put(p.idProducto(), p);
        }

        // Paso 2 ADR-007: Bloqueo de lote_producto estrictamente por PK ascendente
        List<LoteBloqueadoRow> lotesBloqueados = jdbcClient.sql("""
                SELECT id_lote_producto, id_producto, codigo_lote, fecha_vencimiento, id_estado_alerta
                FROM lote_producto
                WHERE id_lote_producto IN (:idsLotes)
                  AND activo = TRUE
                  AND id_estado_alerta <> 4
                ORDER BY id_lote_producto ASC
                FOR UPDATE
                """)
                .param("idsLotes", new ArrayList<>(idsLotesDesfasados))
                .query((rs, rowNum) -> {
                    Date fechaSql = rs.getDate("fecha_vencimiento");
                    return new LoteBloqueadoRow(
                            rs.getInt("id_lote_producto"),
                            rs.getInt("id_producto"),
                            rs.getString("codigo_lote"),
                            fechaSql != null ? fechaSql.toLocalDate() : null,
                            rs.getInt("id_estado_alerta")
                    );
                })
                .list();

        int actualizados = 0;
        for (LoteBloqueadoRow lote : lotesBloqueados) {
            ProductoUmbralBloqueado prod = productosPorId.get(lote.idProducto());
            if (prod == null || !prod.esPerecedero() || lote.fechaVencimiento() == null) {
                continue;
            }
            int preventivaEfectiva = resolverUmbral(prod.diasAlertaPreventiva(), globales.preventiva());
            int urgenciaEfectiva = resolverUmbral(prod.diasAdvertenciaUrgencia(), globales.urgencia());
            int estadoNuevo = calcularIdEstadoAlerta(
                    true,
                    lote.fechaVencimiento(),
                    hoy,
                    preventivaEfectiva,
                    urgenciaEfectiva
            );
            if (estadoNuevo != lote.idEstadoAlertaActual()) {
                jdbcClient.sql("""
                        UPDATE lote_producto
                        SET id_estado_alerta = :nuevoEstado
                        WHERE id_lote_producto = :idLote
                        """)
                        .param("nuevoEstado", estadoNuevo)
                        .param("idLote", lote.idLoteProducto())
                        .update();
                actualizados++;
                log.info("Semáforo actualizado: lote={} ({}), producto={}, estadoAnterior={}, estadoNuevo={}",
                        lote.idLoteProducto(),
                        lote.codigoLote(),
                        lote.idProducto(),
                        obtenerCodigoPorId(lote.idEstadoAlertaActual()),
                        obtenerCodigoPorId(estadoNuevo));
            }
        }

        if (actualizados > 0) {
            entityManager.clear();
        }
        return actualizados;
    }

    private UmbralesGlobales cargarUmbralesGlobales() {
        int preventiva = configuracionSistemaRepository.findByClave(CLAVE_DIAS_PREVENTIVA)
                .map(ConfiguracionSistema::getValor)
                .map(SemaforoCaducidadServiceImpl::parsearEnteroPositivo)
                .orElse(DEFAULT_DIAS_PREVENTIVA);
        int urgencia = configuracionSistemaRepository.findByClave(CLAVE_DIAS_URGENCIA)
                .map(ConfiguracionSistema::getValor)
                .map(SemaforoCaducidadServiceImpl::parsearEnteroPositivo)
                .orElse(DEFAULT_DIAS_URGENCIA);
        return new UmbralesGlobales(preventiva, urgencia);
    }

    private static int resolverUmbral(Integer umbralProducto, int umbralGlobal) {
        return (umbralProducto != null && umbralProducto > 0) ? umbralProducto : umbralGlobal;
    }

    private static Integer parsearEnteroPositivo(String valor) {
        try {
            int parsed = Integer.parseInt(valor.trim());
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static LoteEvaluacionRow mapearEvaluacion(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Date fechaSql = rs.getDate("fecha_vencimiento");
        return new LoteEvaluacionRow(
                rs.getInt("id_lote_producto"),
                rs.getInt("id_producto"),
                fechaSql != null ? fechaSql.toLocalDate() : null,
                rs.getInt("id_estado_alerta"),
                rs.getBoolean("es_perecedero"),
                rs.getObject("dias_alerta_preventiva", Integer.class),
                rs.getObject("dias_advertencia_urgencia", Integer.class)
        );
    }

    private record UmbralesGlobales(int preventiva, int urgencia) {
    }

    private record LoteEvaluacionRow(
            int idLoteProducto,
            int idProducto,
            LocalDate fechaVencimiento,
            int idEstadoAlertaActual,
            boolean esPerecedero,
            Integer diasAlertaPreventivaProducto,
            Integer diasAdvertenciaUrgenciaProducto) {
    }

    private record ProductoUmbralBloqueado(
            int idProducto,
            boolean esPerecedero,
            Integer diasAlertaPreventiva,
            Integer diasAdvertenciaUrgencia) {
    }

    private record LoteBloqueadoRow(
            int idLoteProducto,
            int idProducto,
            String codigoLote,
            LocalDate fechaVencimiento,
            int idEstadoAlertaActual) {
    }
}
