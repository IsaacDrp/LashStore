package mx.unam.dgtic.lashstore.exception;

/**
 * Excepción base para violaciones a reglas de negocio de Lash Store (traducida a HTTP 409).
 */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }

    public ReglaNegocioException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
