export interface CategoriaRequestDto {
  nombre: string;
  descripcion: string | null;
  idUsuario: number;
}

export interface CategoriaResponseDto {
  idCategoria: number;
  nombre: string;
  descripcion: string | null;
  activo: boolean;
}

export interface MarcaRequestDto {
  nombre: string;
  contacto: string | null;
  telefono: string | null;
  idUsuario: number;
}

export interface MarcaResponseDto {
  idMarca: number;
  nombre: string;
  contacto: string | null;
  telefono: string | null;
  activo: boolean;
}
