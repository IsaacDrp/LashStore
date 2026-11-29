package mx.unam.dgtic.lashstore.dto.catalogo;

/**
 * Representación de respuesta de una marca / fabricante (RF-05, ADR-004).
 */
public record MarcaResponseDto(
        Integer idMarca,
        String nombre,
        String contacto,
        String telefono,
        Boolean activo
) {
}
