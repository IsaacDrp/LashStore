/**
 * Contratos base compartidos con el backend Spring Boot.
 * Espejo 1:1 de ErrorApiResponseDto y PaginaResponseDto.
 */

export interface ErrorApiResponseDto {
  timestamp: string;
  estado: number;
  error: string;
  mensaje: string;
  ruta: string;
  erroresCampo: Record<string, string>;
}

export interface PaginaResponseDto<T> {
  contenido: T[];
  pagina: number;
  tamano: number;
  totalElementos: number;
  totalPaginas: number;
  ultima: boolean;
}

export interface HealthResponseDto {
  status: 'UP' | 'DOWN' | 'OUT_OF_SERVICE' | 'UNKNOWN';
}
