package mx.unam.dgtic.lashstore.dto.catalogo;

/**
 * Representación de respuesta de una categoría del catálogo (RF-05).
 */
public record CategoriaResponseDto(
        Integer idCategoria,
        String nombre,
        String descripcion,
        Boolean activo
) {
}
