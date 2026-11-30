import type { ProductoCatalogoDto } from '@/types/inventario';
import type { CodigoMetodoPago } from '@/types/ventas';

export interface ItemCarritoLocal {
  producto: ProductoCatalogoDto;
  cantidad: number;
}

export interface MetodoPagoOption {
  codigo: CodigoMetodoPago;
  nombre: string;
  requiereReferencia: boolean;
}

export const METODOS_PAGO: readonly MetodoPagoOption[] = [
  { codigo: 'EFECTIVO', nombre: 'Efectivo', requiereReferencia: false },
  { codigo: 'TRANSFERENCIA', nombre: 'Transferencia Bancaria', requiereReferencia: true },
  { codigo: 'TARJETA_DEBITO', nombre: 'Tarjeta de Débito', requiereReferencia: true },
  { codigo: 'TARJETA_CREDITO', nombre: 'Tarjeta de Crédito', requiereReferencia: true },
] as const;

export function requiereReferenciaPago(metodo: CodigoMetodoPago): boolean {
  return metodo !== 'EFECTIVO';
}

/**
 * Estima subtotal, descuento y total en pantalla simulando la partición Split-Batch
 * sobre `lotesVendibles` ordenados por FEFO/FIFO. El cálculo definitivo siempre lo
 * ejecuta el backend de forma transaccional.
 */
export function estimarTotalesCarrito(items: ItemCarritoLocal[]): {
  subtotalBruto: number;
  descuentoTotal: number;
  totalNeto: number;
  totalPiezas: number;
} {
  let subtotalBruto = 0;
  let descuentoTotal = 0;
  let totalPiezas = 0;

  for (const item of items) {
    let restante = item.cantidad;
    totalPiezas += item.cantidad;

    for (const lote of item.producto.lotesVendibles) {
      if (restante <= 0) break;
      const tomar = Math.min(restante, lote.stockActual);
      subtotalBruto += tomar * lote.precioBrutoUnitario;
      descuentoTotal += tomar * lote.descuentoUnitario;
      restante -= tomar;
    }

    if (restante > 0) {
      subtotalBruto += restante * item.producto.precioVentaSugerido;
    }
  }

  const totalNeto = Math.max(0, Number((subtotalBruto - descuentoTotal).toFixed(2)));
  return {
    subtotalBruto: Number(subtotalBruto.toFixed(2)),
    descuentoTotal: Number(descuentoTotal.toFixed(2)),
    totalNeto,
    totalPiezas,
  };
}

export function calcularCambioEstimado(totalNeto: number, montoRecibido: number | null): number {
  if (montoRecibido === null || Number.isNaN(montoRecibido)) return 0;
  return Number((montoRecibido - totalNeto).toFixed(2));
}
