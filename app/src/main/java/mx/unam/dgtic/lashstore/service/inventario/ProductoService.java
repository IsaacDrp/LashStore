package mx.unam.dgtic.lashstore.service.inventario;

import mx.unam.dgtic.lashstore.dto.inventario.ProductoRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.ProductoResponseDto;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

/**
 * Servicio administrativo CRUD con baja lógica para productos del catálogo (RF-05, BR-04, BR-15).
 */
public interface ProductoService {

    List<ProductoResponseDto> obtenerTodosAdmin(boolean soloActivos);

    Optional<ProductoResponseDto> buscarDetallePorId(Integer idProducto);

    ProductoResponseDto guardar(ProductoRequestDto solicitud);

    ProductoResponseDto actualizar(Integer idProducto, ProductoRequestDto solicitud);

    ProductoResponseDto actualizarImagen(Integer idProducto, MultipartFile archivo, Integer idUsuario);

    ProductoResponseDto eliminarImagen(Integer idProducto, Integer idUsuario);

    void eliminar(Integer idProducto, Integer idUsuario);
}
