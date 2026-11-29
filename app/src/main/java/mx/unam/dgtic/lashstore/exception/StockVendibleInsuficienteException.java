package mx.unam.dgtic.lashstore.exception;

/**
 * Se lanza cuando la cantidad solicitada supera el stock vendible disponible (BR-05 / BR-08).
 */
public class StockVendibleInsuficienteException extends ReglaNegocioException {

    private final Integer idProducto;
    private final Integer solicitado;
    private final Integer disponible;

    public StockVendibleInsuficienteException(Integer idProducto, Integer solicitado, Integer disponible) {
        this(
                "Stock vendible insuficiente para el producto " + idProducto
                        + ": solicitado " + solicitado + ", disponible " + disponible,
                idProducto,
                solicitado,
                disponible
        );
    }

    public StockVendibleInsuficienteException(
            String mensaje,
            Integer idProducto,
            Integer solicitado,
            Integer disponible) {
        super(mensaje);
        this.idProducto = idProducto;
        this.solicitado = solicitado;
        this.disponible = disponible;
    }

    public Integer getIdProducto() {
        return idProducto;
    }

    public Integer getSolicitado() {
        return solicitado;
    }

    public Integer getDisponible() {
        return disponible;
    }
}
