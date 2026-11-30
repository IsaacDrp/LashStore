import { apiClient } from '@/lib/api-client';
import type {
  CodigoEstadoAlerta,
  DescuentoUrgenciaRequestDto,
  LoteAdministracionResponseDto,
  ProductoCatalogoDto,
  ProductoRequestDto,
  ProductoResponseDto,
  RecepcionLoteRequestDto,
} from '@/types/inventario';

export const inventarioKeys = {
  all: ['inventario'] as const,
  catalogo: (codigoBarras?: string) =>
    [...inventarioKeys.all, 'catalogo', codigoBarras ?? ''] as const,
  catalogoPorId: (id: number) => [...inventarioKeys.all, 'catalogo-id', id] as const,
  admin: (soloActivos: boolean) => [...inventarioKeys.all, 'admin', soloActivos] as const,
  detalle: (id: number) => [...inventarioKeys.all, 'detalle', id] as const,
  lotes: (
    idProducto: number,
    filtros?: { estadoAlerta?: CodigoEstadoAlerta | ''; incluirAgotados?: boolean; soloActivos?: boolean },
  ) => [...inventarioKeys.all, 'lotes', idProducto, filtros ?? {}] as const,
};

export const inventarioApi = {
  listarCatalogo: (codigoBarras?: string) =>
    apiClient.get<ProductoCatalogoDto[]>('/api/productos', {
      codigoBarras: codigoBarras?.trim() || undefined,
    }),
  obtenerCatalogoPorId: (id: number) =>
    apiClient.get<ProductoCatalogoDto>(`/api/productos/${id}`),
  buscarPorCodigoBarras: (codigoBarras: string) =>
    apiClient.get<ProductoCatalogoDto>(
      `/api/productos/codigo-barras/${encodeURIComponent(codigoBarras.trim())}`,
    ),
  listarAdmin: (soloActivos = false) =>
    apiClient.get<ProductoResponseDto[]>('/api/productos/admin', { soloActivos }),
  obtenerDetalle: (id: number) =>
    apiClient.get<ProductoResponseDto>(`/api/productos/${id}/detalle`),
  crearProducto: (payload: ProductoRequestDto) =>
    apiClient.post<ProductoResponseDto>('/api/productos', payload),
  actualizarProducto: (id: number, payload: ProductoRequestDto) =>
    apiClient.put<ProductoResponseDto>(`/api/productos/${id}`, payload),
  eliminarProducto: (id: number, idUsuario: number) =>
    apiClient.delete<void>(`/api/productos/${id}`, { idUsuario }),
  actualizarImagenProducto: (id: number, archivo: File, idUsuario: number) => {
    const formData = new FormData();
    formData.append('archivo', archivo);
    return apiClient.putForm<ProductoResponseDto>(`/api/productos/${id}/imagen`, formData, {
      idUsuario,
    });
  },
  eliminarImagenProducto: (id: number, idUsuario: number) =>
    apiClient.delete<ProductoResponseDto>(`/api/productos/${id}/imagen`, { idUsuario }),
  listarLotes: (
    idProducto: number,
    filtros?: { estadoAlerta?: CodigoEstadoAlerta | ''; incluirAgotados?: boolean; soloActivos?: boolean },
  ) =>
    apiClient.get<LoteAdministracionResponseDto[]>(`/api/productos/${idProducto}/lotes`, {
      estadoAlerta: filtros?.estadoAlerta || undefined,
      incluirAgotados: filtros?.incluirAgotados ?? true,
      soloActivos: filtros?.soloActivos ?? true,
    }),
  recibirLote: (idProducto: number, payload: RecepcionLoteRequestDto) =>
    apiClient.post<LoteAdministracionResponseDto>(
      `/api/productos/${idProducto}/lotes`,
      payload,
    ),
  configurarDescuentoUrgencia: (idLote: number, payload: DescuentoUrgenciaRequestDto) =>
    apiClient.patch<LoteAdministracionResponseDto>(
      `/api/lotes/${idLote}/descuento-urgencia`,
      payload,
    ),
};
