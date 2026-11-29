package mx.unam.dgtic.lashstore.service.soporte;

import lombok.RequiredArgsConstructor;
import mx.unam.dgtic.lashstore.domain.seguridad.Usuario;
import mx.unam.dgtic.lashstore.exception.RecursoNoEncontradoException;
import mx.unam.dgtic.lashstore.exception.ReglaNegocioException;
import mx.unam.dgtic.lashstore.repository.seguridad.UsuarioRepository;
import org.springframework.stereotype.Component;

/**
 * Valida la existencia y vigencia ({@code activo = true}) de los usuarios recibidos en solicitudes
 * mientras la capa de autenticación RBAC permanece diferida a la Iteración 5 (ADR-005).
 */
@Component
@RequiredArgsConstructor
public class ValidadorUsuarioOperativo {

    private final UsuarioRepository usuarioRepository;

    public Usuario validarUsuarioActivo(Integer idUsuario, String etiquetaRol) {
        if (idUsuario == null) {
            throw new IllegalArgumentException("El identificador del usuario " + etiquetaRol + " es obligatorio");
        }
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", idUsuario));
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new ReglaNegocioException(
                    "El usuario " + etiquetaRol + " con identificador " + idUsuario + " está inactivo");
        }
        return usuario;
    }
}
