package mx.unam.dgtic.lashstore.service.ventas;

import mx.unam.dgtic.lashstore.dto.ventas.VentaDirectaRequestDto;
import mx.unam.dgtic.lashstore.dto.ventas.VentaResponseDto;

import java.util.Optional;

/**
 * Contrato de negocio para liquidación inmediata en mostrador y consulta de ventas (RF-13, ADR-007).
 */
public interface VentaDirectaService {

    /**
     * Liquida de forma atómica una venta directa en mostrador aplicando el protocolo
     * de bloqueo pesimista por clave primaria (ADR-007) y asignación Split-Batch FEFO/FIFO (BR-08).
     */
    VentaResponseDto liquidarVentaDirecta(VentaDirectaRequestDto solicitud);

    /**
     * Consulta una venta registrada y sus renglones de detalle por folio único.
     */
    Optional<VentaResponseDto> buscarPorFolio(String folio);
}
