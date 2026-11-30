export type CodigoEstadoAlerta = 'NORMAL' | 'PREVENTIVA' | 'URGENCIA' | 'RETIRO';

export interface LoteVendibleDto {
  idLoteProducto: number;
  codigoLote: string;
  fechaIngreso: string;
  fechaVencimiento: string | null;
  stockActual: number;
  codigoEstadoAlerta: CodigoEstadoAlerta;
  porcentajeDescuentoUrgencia: number;
  precioBrutoUnitario: number;
  descuentoUnitario: number;
  precioNetoUnitario: number;
}

export interface ProductoCatalogoDto {
  idProducto: number;
  codigoBarras: string;
  nombre: string;
  imagenUrl: string | null;
  esPerecedero: boolean;
  precioVentaSugerido: number;
  stockMinimo: number;
  stockFisicoTotal: number;
  stockVendible: number;
  stockBloqueadoRetiro: number;
  alertaStockVendibleBajo: boolean;
  loteSugerido: LoteVendibleDto | null;
  lotesVendibles: LoteVendibleDto[];
}

export interface ProductoRequestDto {
  codigoBarras: string;
  nombre: string;
  descripcion: string | null;
  precioCompraUltimo: number;
  precioVentaSugerido: number;
  stockMinimo: number | null;
  esPerecedero: boolean;
  diasAlertaPreventiva: number | null;
  diasAdvertenciaUrgencia: number | null;
  idCategoria: number;
  idMarca: number;
  idUsuario: number;
}

export interface ProductoResponseDto {
  idProducto: number;
  codigoBarras: string;
  nombre: string;
  descripcion: string | null;
  precioCompraUltimo: number;
  precioVentaSugerido: number;
  stockTotal: number;
  stockMinimo: number;
  esPerecedero: boolean;
  diasAlertaPreventiva: number | null;
  diasAdvertenciaUrgencia: number | null;
  activo: boolean;
  idCategoria: number;
  nombreCategoria: string;
  idMarca: number;
  nombreMarca: string;
  imagenUrl: string | null;
}

export interface LoteAdministracionResponseDto {
  idLoteProducto: number;
  idProducto: number;
  nombreProducto: string;
  esPerecedero: boolean;
  codigoLote: string;
  fechaIngreso: string;
  fechaVencimiento: string | null;
  diasRestantes: number | null;
  stockInicial: number;
  stockActual: number;
  costoCompraUnitario: number;
  codigoEstadoAlerta: CodigoEstadoAlerta;
  porcentajeDescuentoUrgencia: number;
  idUsuarioAutorizaDescuento: number | null;
  activo: boolean;
}

export interface RecepcionLoteRequestDto {
  codigoLote: string;
  fechaVencimiento: string | null;
  stockInicial: number;
  costoCompraUnitario: number;
  idUsuario: number;
}

export interface DescuentoUrgenciaRequestDto {
  porcentajeDescuento: number;
  idUsuario: number;
}
