package mx.unam.dgtic.lashstore.dto.soporte;

import java.util.List;

/**
 * Contenedor estándar de paginación para consultas de API REST sin acoplarse a {@code PageImpl}.
 */
public record PaginaResponseDto<T>(
        List<T> contenido,
        int pagina,
        int tamano,
        long totalElementos,
        int totalPaginas,
        boolean ultima
) {
    public PaginaResponseDto {
        contenido = contenido == null ? List.of() : List.copyOf(contenido);
    }
}
