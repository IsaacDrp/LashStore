import type { ErrorApiResponseDto } from '@/types/api';

export class ApiError extends Error {
  readonly estado: number;
  readonly error: string;
  readonly mensaje: string;
  readonly ruta: string;
  readonly timestamp?: string;
  readonly erroresCampo: Record<string, string>;

  constructor(payload: {
    estado: number;
    error: string;
    mensaje: string;
    ruta?: string;
    timestamp?: string;
    erroresCampo?: Record<string, string>;
  }) {
    super(payload.mensaje);
    this.name = 'ApiError';
    this.estado = payload.estado;
    this.error = payload.error;
    this.mensaje = payload.mensaje;
    this.ruta = payload.ruta ?? '';
    this.timestamp = payload.timestamp;
    this.erroresCampo = payload.erroresCampo ?? {};
  }
}

export function esApiError(error: unknown): error is ApiError {
  return error instanceof ApiError;
}

export function obtenerMensajeError(error: unknown, respaldo = 'Ocurrió un error inesperado'): string {
  if (error instanceof ApiError) {
    return error.mensaje || respaldo;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return respaldo;
}

type QueryParamValue = string | number | boolean | null | undefined;

export function construirQuery(params?: Record<string, QueryParamValue>): string {
  if (!params) return '';
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, String(value));
    }
  }
  const serialized = search.toString();
  return serialized ? `?${serialized}` : '';
}

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  query?: Record<string, QueryParamValue>;
  body?: unknown;
  formData?: FormData;
  signal?: AbortSignal;
}

async function parseErrorResponse(response: Response, path: string): Promise<ApiError> {
  const contentType = response.headers.get('content-type') ?? '';
  if (contentType.includes('application/json')) {
    try {
      const data = (await response.json()) as Partial<ErrorApiResponseDto>;
      if (typeof data.mensaje === 'string') {
        return new ApiError({
          estado: data.estado ?? response.status,
          error: data.error ?? response.statusText,
          mensaje: data.mensaje,
          ruta: data.ruta ?? path,
          timestamp: data.timestamp,
          erroresCampo: data.erroresCampo ?? {},
        });
      }
    } catch {
      // Fall back to generic status error below
    }
  }

  const fallbackByStatus: Record<number, string> = {
    400: 'La solicitud contiene datos inválidos',
    404: 'No se encontró el recurso solicitado',
    409: 'La operación entra en conflicto con el estado actual',
    500: 'Error interno del servidor al procesar la solicitud',
    502: 'No fue posible comunicarse con el servidor de Lash Store',
    503: 'El servicio de Lash Store no está disponible temporalmente',
  };

  return new ApiError({
    estado: response.status,
    error: response.statusText || 'Error HTTP',
    mensaje: fallbackByStatus[response.status] ?? `Error HTTP ${response.status}`,
    ruta: path,
  });
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { method = 'GET', query, body, formData, signal } = options;
  const url = `${path}${construirQuery(query)}`;

  const headers: HeadersInit = {
    Accept: 'application/json',
  };

  let requestBody: BodyInit | undefined;
  if (formData) {
    requestBody = formData;
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    requestBody = JSON.stringify(body);
  }

  let response: Response;
  try {
    response = await fetch(url, {
      method,
      headers,
      body: requestBody,
      signal,
    });
  } catch (networkError) {
    if (networkError instanceof DOMException && networkError.name === 'AbortError') {
      throw networkError;
    }
    throw new ApiError({
      estado: 0,
      error: 'NetworkError',
      mensaje: 'No se pudo conectar con el servidor. Verifica que el backend esté en ejecución.',
      ruta: path,
    });
  }

  if (!response.ok) {
    throw await parseErrorResponse(response, path);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  if (!text) {
    return undefined as T;
  }
  return JSON.parse(text) as T;
}

export const apiClient = {
  get: <T>(path: string, query?: Record<string, QueryParamValue>, signal?: AbortSignal) =>
    apiRequest<T>(path, { method: 'GET', query, signal }),
  post: <T>(path: string, body?: unknown, query?: Record<string, QueryParamValue>) =>
    apiRequest<T>(path, { method: 'POST', body, query }),
  put: <T>(path: string, body?: unknown, query?: Record<string, QueryParamValue>) =>
    apiRequest<T>(path, { method: 'PUT', body, query }),
  patch: <T>(path: string, body?: unknown, query?: Record<string, QueryParamValue>) =>
    apiRequest<T>(path, { method: 'PATCH', body, query }),
  delete: <T = void>(path: string, query?: Record<string, QueryParamValue>) =>
    apiRequest<T>(path, { method: 'DELETE', query }),
  postForm: <T>(path: string, formData: FormData, query?: Record<string, QueryParamValue>) =>
    apiRequest<T>(path, { method: 'POST', formData, query }),
  putForm: <T>(path: string, formData: FormData, query?: Record<string, QueryParamValue>) =>
    apiRequest<T>(path, { method: 'PUT', formData, query }),
};
