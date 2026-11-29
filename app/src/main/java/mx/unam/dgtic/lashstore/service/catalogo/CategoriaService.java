package mx.unam.dgtic.lashstore.service.catalogo;

import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaResponseDto;

import java.util.List;
import java.util.Optional;

/**
 * Servicio de administración de categorías del catálogo cosmético (RF-05).
 */
public interface CategoriaService {

    List<CategoriaResponseDto> obtenerTodas(boolean soloActivas);

    Optional<CategoriaResponseDto> buscarPorId(Integer idCategoria);

    CategoriaResponseDto guardar(CategoriaRequestDto solicitud);

    CategoriaResponseDto actualizar(Integer idCategoria, CategoriaRequestDto solicitud);

    void eliminar(Integer idCategoria, Integer idUsuario);
}
