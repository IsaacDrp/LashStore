package mx.unam.dgtic.lashstore.dto.soporte;

import java.time.LocalDateTime;

/**
 * Parámetro configurable por módulo expuesto en la vista administrativa correspondiente (RF-03, BR-01).
 */
public record ConfiguracionParametroDto(
        Integer idConfiguracion,
        String clave,
        String valor,
        String tipoDato,
        String rangoValido,
        String valorDefecto,
        Boolean editableEnVista,
        String descripcion,
        LocalDateTime fechaActualizacion,
        String codigoModulo,
        String nombreModulo,
        Integer idUsuarioModifico
) {
}
