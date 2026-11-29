package mx.unam.dgtic.lashstore.dto.soporte;

/**
 * Comando interno para registrar un evento inmutable en {@code bitacora_auditoria} (RF-04, BR-15).
 */
public record BitacoraRegistroCommand(
        String codigoModulo,
        String accion,
        String entidadAfectada,
        String idRegistroAfectado,
        Object valorAnterior,
        Object valorNuevo,
        Integer idUsuario,
        Integer idUsuarioAutorizador
) {
}
