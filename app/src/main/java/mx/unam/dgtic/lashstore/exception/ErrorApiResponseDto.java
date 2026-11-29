package mx.unam.dgtic.lashstore.exception;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Respuesta estándar de error HTTP expuesta por los endpoints REST de Lash Store.
 */
public record ErrorApiResponseDto(
        LocalDateTime timestamp,
        int estado,
        String error,
        String mensaje,
        String ruta,
        Map<String, String> erroresCampo
) {
}
