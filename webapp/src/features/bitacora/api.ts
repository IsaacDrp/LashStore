import { apiClient } from '@/lib/api-client';
import type { PaginaResponseDto } from '@/types/api';
import type { BitacoraEventoResponseDto } from '@/types/soporte';

export interface BitacoraFiltros {
  modulo?: string;
  idUsuario?: number | '';
  accion?: string;
  entidadAfectada?: string;
  fechaDesde?: string;
  fechaHasta?: string;
  pagina: number;
  tamano: number;
}

export const bitacoraKeys = {
  list: (filtros: BitacoraFiltros) => ['bitacora', filtros] as const,
};

export const bitacoraApi = {
  consultar: (filtros: BitacoraFiltros) =>
    apiClient.get<PaginaResponseDto<BitacoraEventoResponseDto>>('/api/bitacora', {
      modulo: filtros.modulo || undefined,
      idUsuario: filtros.idUsuario === '' ? undefined : filtros.idUsuario,
      accion: filtros.accion?.trim() || undefined,
      entidadAfectada: filtros.entidadAfectada?.trim() || undefined,
      fechaDesde: filtros.fechaDesde || undefined,
      fechaHasta: filtros.fechaHasta || undefined,
      pagina: filtros.pagina,
      tamano: filtros.tamano,
    }),
};
