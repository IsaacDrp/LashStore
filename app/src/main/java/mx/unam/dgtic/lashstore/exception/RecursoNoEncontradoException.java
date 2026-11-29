package mx.unam.dgtic.lashstore.exception;

/**
 * Se lanza cuando un recurso solicitado no existe en el sistema (traducido a HTTP 404).
 */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }

    public RecursoNoEncontradoException(String recurso, Object identificador) {
        super(recurso + " no encontrado con identificador: " + identificador);
    }
}
