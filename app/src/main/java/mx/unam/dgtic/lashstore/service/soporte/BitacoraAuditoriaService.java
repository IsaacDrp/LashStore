package mx.unam.dgtic.lashstore.service.soporte;

import mx.unam.dgtic.lashstore.dto.soporte.BitacoraEventoResponseDto;
import mx.unam.dgtic.lashstore.dto.soporte.BitacoraRegistroCommand;
import mx.unam.dgtic.lashstore.dto.soporte.PaginaResponseDto;

import java.time.LocalDateTime;

/**
 * Servicio transversal para el registro inmutable ({@code Append-Only}) y consulta de eventos
 * en {@code bitacora_auditoria} (RF-04, BR-15, RNF-07).
 */
public interface BitacoraAuditoriaService {

    BitacoraEventoResponseDto registrarEvento(BitacoraRegistroCommand comando);

    PaginaResponseDto<BitacoraEventoResponseDto> consultarEventos(
            String codigoModulo,
            Integer idUsuario,
            String accion,
            String entidadAfectada,
            LocalDateTime fechaDesde,
            LocalDateTime fechaHasta,
            int pagina,
            int tamano);
}
