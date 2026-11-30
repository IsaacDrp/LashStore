import { apiClient } from '@/lib/api-client';
import type { ArchivoMultimediaResponseDto } from '@/types/soporte';

export const multimediaApi = {
  subirImagenPrueba: (params: {
    archivo: File;
    idUsuario: number;
    descripcion?: string;
    idMerma?: number;
  }) => {
    const formData = new FormData();
    formData.append('archivo', params.archivo);
    formData.append('idUsuario', String(params.idUsuario));
    if (params.descripcion?.trim()) {
      formData.append('descripcion', params.descripcion.trim());
    }
    if (params.idMerma !== undefined && !Number.isNaN(params.idMerma)) {
      formData.append('idMerma', String(params.idMerma));
    }
    return apiClient.postForm<ArchivoMultimediaResponseDto>('/api/multimedia/prueba', formData);
  },
};
