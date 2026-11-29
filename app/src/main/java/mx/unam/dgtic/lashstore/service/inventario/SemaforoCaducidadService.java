package mx.unam.dgtic.lashstore.service.inventario;

import java.time.LocalDate;
import java.util.Collection;

/**
 * Motor híbrido del semáforo de caducidad en 4 estados ({@code NORMAL}, {@code PREVENTIVA},
 * {@code URGENCIA}, {@code RETIRO}) con precedencia de umbrales por producto sobre los globales
 * (RF-07, BR-04, BR-05, RNF-02, ADR-007).
 */
public interface SemaforoCaducidadService {

    int ESTADO_NORMAL = 1;
    int ESTADO_PREVENTIVA = 2;
    int ESTADO_URGENCIA = 3;
    int ESTADO_RETIRO = 4;

    int calcularIdEstadoAlerta(
            boolean esPerecedero,
            LocalDate fechaVencimiento,
            LocalDate hoy,
            int diasAlertaPreventiva,
            int diasAdvertenciaUrgencia);

    String obtenerCodigoPorId(int idEstadoAlerta);

    int sincronizarTodosLosLotesActivos();

    int sincronizarLotesPorProductos(Collection<Integer> idsProductos);
}
