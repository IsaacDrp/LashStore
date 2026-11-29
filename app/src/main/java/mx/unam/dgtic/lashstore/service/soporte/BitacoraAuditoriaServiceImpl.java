package mx.unam.dgtic.lashstore.service.soporte;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.unam.dgtic.lashstore.domain.seguridad.ModuloSistema;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.domain.soporte.BitacoraAuditoria;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraEventoResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraRegistroCommand;
import mx.unam.dgtic.lashstore.dto.soporte.PaginaResponseDto;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.repository.seguridad.ModuloSistemaRepository;
import mx.unam.dgtic.lashstore.repository.soporte.BitacoraAuditoriaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Implementación del servicio transversal de bitácora {@code Append-Only} (RF-04, BR-15).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BitacoraAuditoriaServiceImpl implements BitacoraAuditoriaService {

    private static final String IP_RESPALDO = "127.0.0.1";
    private static final int MAX_TAMANO_PAGINA = 100;
    private static final int MAX_LONGITUD_IP = 45;

    private final BitacoraAuditoriaRepository bitacoraAuditoriaRepository;
    private final ModuloSistemaRepository moduloSistemaRepository;
    private final ValidadorUsuarioOperativo validadorUsuarioOperativo;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    @Override
    @Transactional
    public BitacoraEventoResponseDto registrarEvento(BitacoraRegistroCommand comando) {
        if (comando == null) {
            throw new IllegalArgumentException("El comando de auditoría es obligatorio");
        }
        String codigoModulo = normalizarRequerido(comando.codigoModulo(), "El código del módulo es obligatorio")
                .toUpperCase(Locale.ROOT);
        String accion = normalizarRequerido(comando.accion(), "La acción de auditoría es obligatoria")
                .toUpperCase(Locale.ROOT);
        String entidad = normalizarRequerido(comando.entidadAfectada(), "La entidad afectada es obligatoria");
        String idRegistro = normalizarRequerido(comando.idRegistroAfectado(), "El identificador del registro afectado es obligatorio");

        ModuloSistema modulo = moduloSistemaRepository.findByCodigo(codigoModulo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Módulo del sistema", codigoModulo));

        Usuario usuario = validadorUsuarioOperativo.validarUsuarioActivo(comando.idUsuario(), "operador");
        Usuario autorizador = comando.idUsuarioAutorizador() != null
                ? validadorUsuarioOperativo.validarUsuarioActivo(comando.idUsuarioAutorizador(), "autorizador")
                : null;

        BitacoraAuditoria evento = new BitacoraAuditoria();
        evento.setFechaEvento(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        evento.setAccion(recortar(accion, 80));
        evento.setEntidadAfectada(recortar(entidad, 50));
        evento.setIdRegistroAfectado(recortar(idRegistro, 50));
        evento.setValorAnteriorJson(serializarJson(comando.valorAnterior()));
        evento.setValorNuevoJson(serializarJson(comando.valorNuevo()));
        evento.setIpOrigen(resolverIpOrigen());
        evento.setModuloSistema(modulo);
        evento.setUsuario(usuario);
        evento.setUsuarioAutorizador(autorizador);

        BitacoraAuditoria guardado = bitacoraAuditoriaRepository.save(evento);
        log.debug("Evento registrado en bitácora: id={}, modulo={}, accion={}, entidad={}, registro={}",
                guardado.getId(), codigoModulo, accion, entidad, idRegistro);
        return aDto(guardado);
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponseDto<BitacoraEventoResponseDto> consultarEventos(
            String codigoModulo,
            Integer idUsuario,
            String accion,
            String entidadAfectada,
            LocalDateTime fechaDesde,
            LocalDateTime fechaHasta,
            int pagina,
            int tamano) {
        if (pagina < 0) {
            throw new IllegalArgumentException("El número de página no puede ser negativo");
        }
        if (tamano < 1 || tamano > MAX_TAMANO_PAGINA) {
            throw new IllegalArgumentException(
                    "El tamaño de página debe estar entre 1 y " + MAX_TAMANO_PAGINA);
        }
        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la fecha final");
        }

        String moduloFiltro = normalizarFiltroMayusculas(codigoModulo);
        String accionFiltro = normalizarFiltroMayusculas(accion);
        String entidadFiltro = normalizarFiltro(entidadAfectada);

        Pageable pageable = PageRequest.of(
                pagina,
                tamano,
                Sort.by(Sort.Order.desc("fechaEvento"), Sort.Order.desc("id"))
        );

        Page<BitacoraAuditoria> resultado = bitacoraAuditoriaRepository.buscarConFiltros(
                moduloFiltro,
                idUsuario,
                accionFiltro,
                entidadFiltro,
                fechaDesde,
                fechaHasta,
                pageable
        );

        return new PaginaResponseDto<>(
                resultado.getContent().stream().map(this::aDto).toList(),
                resultado.getNumber(),
                resultado.getSize(),
                resultado.getTotalElements(),
                resultado.getTotalPages(),
                resultado.isLast()
        );
    }

    private BitacoraEventoResponseDto aDto(BitacoraAuditoria evento) {
        ModuloSistema modulo = evento.getModuloSistema();
        Usuario usuario = evento.getUsuario();
        Usuario autorizador = evento.getUsuarioAutorizador();
        return new BitacoraEventoResponseDto(
                evento.getId(),
                evento.getFechaEvento(),
                modulo.getCodigo(),
                modulo.getNombre(),
                evento.getAccion(),
                evento.getEntidadAfectada(),
                evento.getIdRegistroAfectado(),
                deserializarJson(evento.getValorAnteriorJson()),
                deserializarJson(evento.getValorNuevoJson()),
                evento.getIpOrigen(),
                usuario.getId(),
                usuario.getUsername(),
                autorizador != null ? autorizador.getId() : null,
                autorizador != null ? autorizador.getUsername() : null
        );
    }

    private String serializarJson(Object valor) {
        if (valor == null) {
            return null;
        }
        if (valor instanceof String texto) {
            String limpio = texto.trim();
            if (limpio.isEmpty()) {
                return null;
            }
            try {
                jsonMapper.readTree(limpio);
                return limpio;
            } catch (JacksonException ignored) {
                return jsonMapper.writeValueAsString(limpio);
            }
        }
        return jsonMapper.writeValueAsString(valor);
    }

    private Object deserializarJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return jsonMapper.readTree(json);
        } catch (JacksonException ex) {
            return json;
        }
    }

    private String resolverIpOrigen() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (!(attrs instanceof ServletRequestAttributes servletAttrs)) {
            return IP_RESPALDO;
        }
        HttpServletRequest request = servletAttrs.getRequest();
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        String candidata = null;
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            int coma = xForwardedFor.indexOf(',');
            candidata = (coma >= 0 ? xForwardedFor.substring(0, coma) : xForwardedFor).trim();
        }
        if (candidata == null || candidata.isBlank()) {
            candidata = request.getRemoteAddr();
        }
        if (candidata == null || candidata.isBlank()) {
            return IP_RESPALDO;
        }
        return recortar(candidata.trim(), MAX_LONGITUD_IP);
    }

    private static String normalizarRequerido(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
        return valor.trim();
    }

    private static String normalizarFiltro(String valor) {
        return (valor == null || valor.isBlank()) ? null : valor.trim();
    }

    private static String normalizarFiltroMayusculas(String valor) {
        return (valor == null || valor.isBlank()) ? null : valor.trim().toUpperCase(Locale.ROOT);
    }

    private static String recortar(String texto, int max) {
        return texto.length() <= max ? texto : texto.substring(0, max);
    }
}
