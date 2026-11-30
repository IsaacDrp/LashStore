import { describe, expect, it } from 'vitest';
import {
  calcularCambioEstimado,
  estimarTotalesCarrito,
  requiereReferenciaPago,
} from './pos-utils';
import type { ProductoCatalogoDto } from '@/types/inventario';

const productoConSplit: ProductoCatalogoDto = {
  idProducto: 1,
  codigoBarras: '7501234567890',
  nombre: 'Adhesivo Lash Master Gold 5ml',
  imagenUrl: null,
  esPerecedero: true,
  precioVentaSugerido: 350,
  stockMinimo: 5,
  stockFisicoTotal: 12,
  stockVendible: 12,
  stockBloqueadoRetiro: 0,
  alertaStockVendibleBajo: false,
  loteSugerido: null,
  lotesVendibles: [
    {
      idLoteProducto: 2,
      codigoLote: 'LOT-URG',
      fechaIngreso: '2026-10-01T10:00:00',
      fechaVencimiento: '2026-12-10',
      stockActual: 2,
      codigoEstadoAlerta: 'URGENCIA',
      porcentajeDescuentoUrgencia: 15,
      precioBrutoUnitario: 350,
      descuentoUnitario: 52.5,
      precioNetoUnitario: 297.5,
    },
    {
      idLoteProducto: 1,
      codigoLote: 'LOT-NORM',
      fechaIngreso: '2026-10-15T10:00:00',
      fechaVencimiento: '2027-02-20',
      stockActual: 10,
      codigoEstadoAlerta: 'NORMAL',
      porcentajeDescuentoUrgencia: 0,
      precioBrutoUnitario: 350,
      descuentoUnitario: 0,
      precioNetoUnitario: 350,
    },
  ],
};

describe('pos-utils', () => {
  it('estima correctamente totales en escenario Split-Batch multi-lote', () => {
    const res = estimarTotalesCarrito([{ producto: productoConSplit, cantidad: 3 }]);
    // 2 piezas con descuento 52.50 + 1 pieza sin descuento = 1050 bruto - 105 desc = 945 neto
    expect(res.subtotalBruto).toBe(1050);
    expect(res.descuentoTotal).toBe(105);
    expect(res.totalNeto).toBe(945);
    expect(res.totalPiezas).toBe(3);
  });

  it('calcula cambio en efectivo y valida obligatoriedad de referencia', () => {
    expect(calcularCambioEstimado(577.5, 600)).toBe(22.5);
    expect(requiereReferenciaPago('EFECTIVO')).toBe(false);
    expect(requiereReferenciaPago('TRANSFERENCIA')).toBe(true);
    expect(requiereReferenciaPago('TARJETA_DEBITO')).toBe(true);
    expect(requiereReferenciaPago('TARJETA_CREDITO')).toBe(true);
  });
});
