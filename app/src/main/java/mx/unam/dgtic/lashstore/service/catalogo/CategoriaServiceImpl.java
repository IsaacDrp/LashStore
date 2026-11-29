package mx.unam.dgtic.lashstore.service.catalogo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.domain.catalogo.Categoria;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.CategoriaResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraRegistroCommand;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.repository.catalogo.CategoriaRepository;
import mx.unam.dgtic.lashstore.service.soporte.BitacoraAuditoriaService;
import mx.unam.dgtic.lashstore.service.soporte.ValidadorUsuarioOperativo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implementación CRUD con baja lógica y auditoría en bitácora para categorías (RF-05, BR-15).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoriaServiceImpl implements CategoriaService {

    private static final String MODULO_INVENTARIO = "INVENTARIO";
    private static final String ENTIDAD = "categoria";

    private final CategoriaRepository categoriaRepository;
    private final ValidadorUsuarioOperativo validadorUsuarioOperativo;
    private final BitacoraAuditoriaService bitacoraAuditoriaService;

    @Override
    @Transactional(readOnly = true)
    public List<CategoriaResponseDto> obtenerTodas(boolean soloActivas) {
        List<Categoria> categorias = soloActivas
                ? categoriaRepository.findByActivoTrueOrderByIdAsc()
                : categoriaRepository.findAllByOrderByIdAsc();
        return categorias.stream().map(CategoriaServiceImpl::aDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CategoriaResponseDto> buscarPorId(Integer idCategoria) {
        if (idCategoria == null) {
            return Optional.empty();
        }
        return categoriaRepository.findById(idCategoria).map(CategoriaServiceImpl::aDto);
    }

    @Override
    @Transactional
    public CategoriaResponseDto guardar(CategoriaRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "operador");
        String nombre = solicitud.nombre().trim();
        String descripcion = normalizarOpcional(solicitud.descripcion());

        categoriaRepository.findByNombreIgnoreCase(nombre).ifPresent(existente -> {
            throw new ReglaNegocioException("Ya existe una categoría registrada con el nombre '" + nombre + "'");
        });

        Categoria entidad = new Categoria();
        entidad.setNombre(nombre);
        entidad.setDescripcion(descripcion);
        entidad.setActivo(Boolean.TRUE);

        Categoria guardada = categoriaRepository.saveAndFlush(entidad);
        CategoriaResponseDto respuesta = aDto(guardada);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "CREAR_CATEGORIA",
                ENTIDAD,
                String.valueOf(guardada.getId()),
                null,
                snapshot(guardada),
                usuario.getId(),
                null
        ));

        log.info("Categoría creada: id={}, nombre='{}'", guardada.getId(), guardada.getNombre());
        return respuesta;
    }

    @Override
    @Transactional
    public CategoriaResponseDto actualizar(Integer idCategoria, CategoriaRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "operador");
        Categoria entidad = categoriaRepository.findById(idCategoria)
                .orElseThrow(() -> new RecursoNoEncontradoException("Categoría", idCategoria));

        String nombre = solicitud.nombre().trim();
        String descripcion = normalizarOpcional(solicitud.descripcion());

        categoriaRepository.findByNombreIgnoreCase(nombre)
                .filter(existente -> !existente.getId().equals(idCategoria))
                .ifPresent(duplicada -> {
                    throw new ReglaNegocioException("Ya existe otra categoría con el nombre '" + nombre + "'");
                });

        Map<String, Object> anterior = snapshot(entidad);
        entidad.setNombre(nombre);
        entidad.setDescripcion(descripcion);

        Categoria guardada = categoriaRepository.saveAndFlush(entidad);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "ACTUALIZAR_CATEGORIA",
                ENTIDAD,
                String.valueOf(guardada.getId()),
                anterior,
                snapshot(guardada),
                usuario.getId(),
                null
        ));

        log.info("Categoría actualizada: id={}, nombre='{}'", guardada.getId(), guardada.getNombre());
        return aDto(guardada);
    }

    @Override
    @Transactional
    public void eliminar(Integer idCategoria, Integer idUsuario) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(idUsuario, "operador");
        Categoria entidad = categoriaRepository.findById(idCategoria)
                .orElseThrow(() -> new RecursoNoEncontradoException("Categoría", idCategoria));

        if (!Boolean.TRUE.equals(entidad.getActivo())) {
            return;
        }

        Map<String, Object> anterior = snapshot(entidad);
        entidad.setActivo(Boolean.FALSE);
        Categoria guardada = categoriaRepository.saveAndFlush(entidad);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "BAJA_LOGICA_CATEGORIA",
                ENTIDAD,
                String.valueOf(guardada.getId()),
                anterior,
                snapshot(guardada),
                usuario.getId(),
                null
        ));

        log.info("Categoría dada de baja lógica: id={}, nombre='{}'", guardada.getId(), guardada.getNombre());
    }

    private static CategoriaResponseDto aDto(Categoria c) {
        return new CategoriaResponseDto(c.getId(), c.getNombre(), c.getDescripcion(), c.getActivo());
    }

    private static Map<String, Object> snapshot(Categoria c) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        mapa.put("nombre", c.getNombre());
        mapa.put("descripcion", c.getDescripcion());
        mapa.put("activo", c.getActivo());
        return mapa;
    }

    private static String normalizarOpcional(String texto) {
        return texto == null ? "" : texto.trim();
    }
}
