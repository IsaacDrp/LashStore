package mx.unam.dgtic.lashstore.service.inventario;

import mx.unam.dgtic.lashstore.dto.inventario.DescuentoUrgenciaRequestDto;
import mx.unam.dgtic.lashstore.dto.inventario.LoteAdministracionResponseDto;
import mx.unam.dgtic.lashstore.dto.inventario.RecepcionLoteRequestDto;

import java.util.List;
import java.util.Optional;

/**
 * Servicio transaccional de recepción directa de lotes, consulta administrativa FEFO/FIFO y
 * configuración de descuentos de liquidación en estado {@code URGENCIA} (RF-06, RF-08, ADR-004, ADR-007).
 */
public interface LoteProductoService {

    LoteAdministracionResponseDto recibirLote(Integer idProducto, RecepcionLoteRequestDto solicitud);

    List<LoteAdministracionResponseDto> listarLotesPorProducto(
            Integer idProducto,
            String estadoAlerta,
            boolean incluirAgotados,
            boolean soloActivos);

    Optional<LoteAdministracionResponseDto> buscarLotePorId(Integer idLoteProducto);

    LoteAdministracionResponseDto configurarDescuentoUrgencia(
            Integer idLoteProducto,
            DescuentoUrgenciaRequestDto solicitud);

    void eliminarLote(Integer idLoteProducto, Integer idUsuario);
}
