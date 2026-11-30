export type CodigoMetodoPago =
  | 'EFECTIVO'
  | 'TRANSFERENCIA'
  | 'TARJETA_DEBITO'
  | 'TARJETA_CREDITO';

export interface LineaVentaDirectaRequestDto {
  idProducto: number;
  cantidad: number;
}

export interface VentaDirectaRequestDto {
  idCajero: number;
  codigoMetodoPago: CodigoMetodoPago;
  clienteReferencia: string | null;
  referenciaPago: string | null;
  montoRecibido: number | null;
  lineas: LineaVentaDirectaRequestDto[];
}

export interface DetalleVentaResponseDto {
  idDetalleVenta: number;
  idProducto: number;
  nombreProducto: string;
  idLoteProducto: number;
  codigoLote: string;
  cantidad: number;
  precioVentaUnitario: number;
  descuentoUnitario: number;
  costoCompraUnitario: number;
  subtotalLinea: number;
}

export interface VentaResponseDto {
  idVenta: number;
  folio: string;
  codigoCanalVenta: string;
  codigoEstadoVenta: string;
  codigoMetodoPago: CodigoMetodoPago;
  clienteReferencia: string | null;
  referenciaPago: string | null;
  subtotal: number;
  impuesto: number;
  descuento: number;
  total: number;
  montoRecibido: number | null;
  cambioDevuelto: number | null;
  fechaPago: string;
  idAsesor: number | null;
  idCajero: number;
  idCajaSesion: number;
  detalles: DetalleVentaResponseDto[];
}
