import { apiClient } from '@/lib/api-client';
import type {
  ConfiguracionActualizarRequestDto,
  ConfiguracionParametroDto,
  ConfiguracionRestaurarRequestDto,
  ModuloSistemaDto,
  SchedulerConfigActualizarRequestDto,
  SchedulerConfigResponseDto,
} from '@/types/soporte';

export const configuracionKeys = {
  all: ['configuracion'] as const,
  modulos: () => [...configuracionKeys.all, 'modulos'] as const,
  parametros: (modulo?: string) =>
    [...configuracionKeys.all, 'parametros', modulo ?? 'TODOS'] as const,
  scheduler: () => [...configuracionKeys.all, 'scheduler'] as const,
};

export const configuracionApi = {
  listarModulos: () => apiClient.get<ModuloSistemaDto[]>('/api/configuracion/modulos'),
  listarParametros: (modulo?: string) =>
    apiClient.get<ConfiguracionParametroDto[]>('/api/configuracion', { modulo }),
  actualizarParametro: (clave: string, payload: ConfiguracionActualizarRequestDto) =>
    apiClient.put<ConfiguracionParametroDto>(
      `/api/configuracion/${encodeURIComponent(clave)}`,
      payload,
    ),
  restaurarParametro: (clave: string, payload: ConfiguracionRestaurarRequestDto) =>
    apiClient.post<ConfiguracionParametroDto>(
      `/api/configuracion/${encodeURIComponent(clave)}/restaurar`,
      payload,
    ),
  obtenerScheduler: () => apiClient.get<SchedulerConfigResponseDto>('/api/configuracion/scheduler'),
  actualizarScheduler: (payload: SchedulerConfigActualizarRequestDto) =>
    apiClient.put<SchedulerConfigResponseDto>('/api/configuracion/scheduler', payload),
  restaurarScheduler: (payload: ConfiguracionRestaurarRequestDto) =>
    apiClient.post<SchedulerConfigResponseDto>('/api/configuracion/scheduler/restaurar', payload),
};
