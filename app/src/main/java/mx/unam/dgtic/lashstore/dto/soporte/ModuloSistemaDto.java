package mx.unam.dgtic.lashstore.dto.soporte;

/**
 * Representa un módulo administrable del sistema para gobierno contextual (BR-01, RF-03).
 */
public record ModuloSistemaDto(
        Integer idModuloSistema,
        String codigo,
        String nombre,
        String rutaVista,
        String descripcion,
        Boolean activo
) {
}
