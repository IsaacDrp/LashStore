import { apiClient } from '@/lib/api-client';
import type {
  CategoriaRequestDto,
  CategoriaResponseDto,
  MarcaRequestDto,
  MarcaResponseDto,
} from '@/types/catalogo';

export const catalogosKeys = {
  categorias: (soloActivas: boolean) => ['categorias', soloActivas] as const,
  marcas: (soloActivas: boolean) => ['marcas', soloActivas] as const,
};

export const categoriasApi = {
  listar: (soloActivas = true) =>
    apiClient.get<CategoriaResponseDto[]>('/api/categorias', { soloActivas }),
  crear: (payload: CategoriaRequestDto) =>
    apiClient.post<CategoriaResponseDto>('/api/categorias', payload),
  actualizar: (id: number, payload: CategoriaRequestDto) =>
    apiClient.put<CategoriaResponseDto>(`/api/categorias/${id}`, payload),
  eliminar: (id: number, idUsuario: number) =>
    apiClient.delete<void>(`/api/categorias/${id}`, { idUsuario }),
};

export const marcasApi = {
  listar: (soloActivas = true) =>
    apiClient.get<MarcaResponseDto[]>('/api/marcas', { soloActivas }),
  crear: (payload: MarcaRequestDto) =>
    apiClient.post<MarcaResponseDto>('/api/marcas', payload),
  actualizar: (id: number, payload: MarcaRequestDto) =>
    apiClient.put<MarcaResponseDto>(`/api/marcas/${id}`, payload),
  eliminar: (id: number, idUsuario: number) =>
    apiClient.delete<void>(`/api/marcas/${id}`, { idUsuario }),
};
