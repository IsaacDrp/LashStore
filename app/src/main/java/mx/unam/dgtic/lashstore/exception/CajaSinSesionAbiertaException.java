package mx.unam.dgtic.lashstore.exception;

/**
 * Se lanza cuando una operación de caja, cobro o devolución requiere una sesión ABIERTA y no existe (BR-13 / RF-15).
 */
public class CajaSinSesionAbiertaException extends ReglaNegocioException {

    public CajaSinSesionAbiertaException() {
        super("No existe una sesión de caja abierta para realizar la operación");
    }

    public CajaSinSesionAbiertaException(String mensaje) {
        super(mensaje);
    }
}
