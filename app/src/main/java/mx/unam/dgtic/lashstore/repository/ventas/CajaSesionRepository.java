package mx.unam.dgtic.lashstore.repository.ventas;

import mx.unam.dgtic.lashstore.domain.ventas.CajaSesion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Sesiones de caja.
 * <p>Los triggers de BD rechazan DELETE y cualquier cambio de importes en una sesión CERRADA (BR-13).
 */
public interface CajaSesionRepository extends JpaRepository<CajaSesion, Integer> {

    /** Sesión ABIERTA del cajero, resuelta por la columna generada con índice UNIQUE. */
    Optional<CajaSesion> findByCajeroAbiertoUq(Integer idCajero);
}
