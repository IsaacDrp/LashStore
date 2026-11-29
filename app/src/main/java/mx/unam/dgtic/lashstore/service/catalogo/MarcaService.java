package mx.unam.dgtic.lashstore.service.catalogo;

import mx.unam.dgtic.lashstore.dto.catalogo.MarcaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaResponseDto;

import java.util.List;
import java.util.Optional;

/**
 * Servicio de administración de marcas y contacto directo de proveedor/fabricante (RF-05, ADR-004).
 */
public interface MarcaService {

    List<MarcaResponseDto> obtenerTodas(boolean soloActivas);

    Optional<MarcaResponseDto> buscarPorId(Integer idMarca);

    MarcaResponseDto guardar(MarcaRequestDto solicitud);

    MarcaResponseDto actualizar(Integer idMarca, MarcaRequestDto solicitud);

    void eliminar(Integer idMarca, Integer idUsuario);
}
