package mx.unam.dgtic.lashstore.service.catalogo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.domain.catalogo.Marca;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaRequestDto;
import mx.unam.dgtic.lashstore.dto.catalogo.MarcaResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraRegistroCommand;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.repository.catalogo.MarcaRepository;
import mx.unam.dgtic.lashstore.service.soporte.BitacoraAuditoriaService;
import mx.unam.dgtic.lashstore.service.soporte.ValidadorUsuarioOperativo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implementación CRUD con baja lógica y auditoría en bitácora para marcas (RF-05, ADR-004, BR-15).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarcaServiceImpl implements MarcaService {

    private static final String MODULO_INVENTARIO = "INVENTARIO";
    private static final String ENTIDAD = "marca";

    private final MarcaRepository marcaRepository;
    private final ValidadorUsuarioOperativo validadorUsuarioOperativo;
    private final BitacoraAuditoriaService bitacoraAuditoriaService;

    @Override
    @Transactional(readOnly = true)
    public List<MarcaResponseDto> obtenerTodas(boolean soloActivas) {
        List<Marca> marcas = soloActivas
                ? marcaRepository.findByActivoTrueOrderByIdAsc()
                : marcaRepository.findAllByOrderByIdAsc();
        return marcas.stream().map(MarcaServiceImpl::aDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MarcaResponseDto> buscarPorId(Integer idMarca) {
        if (idMarca == null) {
            return Optional.empty();
        }
        return marcaRepository.findById(idMarca).map(MarcaServiceImpl::aDto);
    }

    @Override
    @Transactional
    public MarcaResponseDto guardar(MarcaRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "operador");
        String nombre = solicitud.nombre().trim();
        String contacto = normalizarOpcional(solicitud.contacto());
        String telefono = normalizarOpcional(solicitud.telefono());

        marcaRepository.findByNombreIgnoreCase(nombre).ifPresent(existente -> {
            throw new ReglaNegocioException("Ya existe una marca registrada con el nombre '" + nombre + "'");
        });

        Marca entidad = new Marca();
        entidad.setNombre(nombre);
        entidad.setContacto(contacto);
        entidad.setTelefono(telefono);
        entidad.setActivo(Boolean.TRUE);

        Marca guardada = marcaRepository.saveAndFlush(entidad);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "CREAR_MARCA",
                ENTIDAD,
                String.valueOf(guardada.getId()),
                null,
                snapshot(guardada),
                usuario.getId(),
                null
        ));

        log.info("Marca creada: id={}, nombre='{}'", guardada.getId(), guardada.getNombre());
        return aDto(guardada);
    }

    @Override
    @Transactional
    public MarcaResponseDto actualizar(Integer idMarca, MarcaRequestDto solicitud) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(solicitud.idUsuario(), "operador");
        Marca entidad = marcaRepository.findById(idMarca)
                .orElseThrow(() -> new RecursoNoEncontradoException("Marca", idMarca));

        String nombre = solicitud.nombre().trim();
        String contacto = normalizarOpcional(solicitud.contacto());
        String telefono = normalizarOpcional(solicitud.telefono());

        marcaRepository.findByNombreIgnoreCase(nombre)
                .filter(existente -> !existente.getId().equals(idMarca))
                .ifPresent(duplicada -> {
                    throw new ReglaNegocioException("Ya existe otra marca con el nombre '" + nombre + "'");
                });

        Map<String, Object> anterior = snapshot(entidad);
        entidad.setNombre(nombre);
        entidad.setContacto(contacto);
        entidad.setTelefono(telefono);

        Marca guardada = marcaRepository.saveAndFlush(entidad);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "ACTUALIZAR_MARCA",
                ENTIDAD,
                String.valueOf(guardada.getId()),
                anterior,
                snapshot(guardada),
                usuario.getId(),
                null
        ));

        log.info("Marca actualizada: id={}, nombre='{}'", guardada.getId(), guardada.getNombre());
        return aDto(guardada);
    }

    @Override
    @Transactional
    public void eliminar(Integer idMarca, Integer idUsuario) {
        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(idUsuario, "operador");
        Marca entidad = marcaRepository.findById(idMarca)
                .orElseThrow(() -> new RecursoNoEncontradoException("Marca", idMarca));

        if (!Boolean.TRUE.equals(entidad.getActivo())) {
            return;
        }

        Map<String, Object> anterior = snapshot(entidad);
        entidad.setActivo(Boolean.FALSE);
        Marca guardada = marcaRepository.saveAndFlush(entidad);

        bitacoraAuditoriaService.registrarEvento(new BitacoraRegistroCommand(
                MODULO_INVENTARIO,
                "BAJA_LOGICA_MARCA",
                ENTIDAD,
                String.valueOf(guardada.getId()),
                anterior,
                snapshot(guardada),
                usuario.getId(),
                null
        ));

        log.info("Marca dada de baja lógica: id={}, nombre='{}'", guardada.getId(), guardada.getNombre());
    }

    private static MarcaResponseDto aDto(Marca m) {
        return new MarcaResponseDto(m.getId(), m.getNombre(), m.getContacto(), m.getTelefono(), m.getActivo());
    }

    private static Map<String, Object> snapshot(Marca m) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        mapa.put("nombre", m.getNombre());
        mapa.put("contacto", m.getContacto());
        mapa.put("telefono", m.getTelefono());
        mapa.put("activo", m.getActivo());
        return mapa;
    }

    private static String normalizarOpcional(String texto) {
        return texto == null ? "" : texto.trim();
    }
}
