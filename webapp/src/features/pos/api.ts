import { apiClient } from '@/lib/api-client';
import type { VentaDirectaRequestDto, VentaResponseDto } from '@/types/ventas';

export const ventasApi = {
  liquidarVentaDirecta: (payload: VentaDirectaRequestDto) =>
    apiClient.post<VentaResponseDto>('/api/ventas/directas', payload),
  obtenerPorFolio: (folio: string) =>
    apiClient.get<VentaResponseDto>(`/api/ventas/${encodeURIComponent(folio.trim())}`),
};
