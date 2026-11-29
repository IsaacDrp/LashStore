package mx.unam.dgtic.lashstore.dto.soporte;

import java.time.LocalDateTime;

/**
 * Evento de auditoría expuesto por el módulo {@code GLOBAL} en consultas de bitácora (RF-04, BR-15).
 */
public record BitacoraEventoResponseDto(
        Long idBitacoraAuditoria,
        LocalDateTime fechaEvento,
        String codigoModulo,
        String nombreModulo,
        String accion,
        String entidadAfectada,
        String idRegistroAfectado,
        Object valorAnterior,
        Object valorNuevo,
        String ipOrigen,
        Integer idUsuario,
        String usernameUsuario,
        Integer idUsuarioAutorizador,
        String usernameAutorizador
) {
}
