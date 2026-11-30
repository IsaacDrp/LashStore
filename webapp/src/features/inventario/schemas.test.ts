import { describe, expect, it } from 'vitest';
import {
  crearRecepcionLoteSchema,
  descuentoUrgenciaSchema,
  productoFormSchema,
} from './schemas';

describe('inventario schemas', () => {
  it('exige fecha de vencimiento cuando el producto es perecedero', () => {
    const schema = crearRecepcionLoteSchema(true);
    const sinFecha = schema.safeParse({
      codigoLote: 'LOT-01',
      fechaVencimiento: '',
      stockInicial: 5,
      costoCompraUnitario: 120,
    });
    expect(sinFecha.success).toBe(false);

    const conFecha = schema.safeParse({
      codigoLote: 'LOT-01',
      fechaVencimiento: '2027-01-15',
      stockInicial: 5,
      costoCompraUnitario: 120,
    });
    expect(conFecha.success).toBe(true);
  });

  it('rechaza fecha de vencimiento cuando el producto NO es perecedero', () => {
    const schema = crearRecepcionLoteSchema(false);
    expect(
      schema.safeParse({
        codigoLote: 'LOT-PINZA-02',
        fechaVencimiento: '',
        stockInicial: 10,
        costoCompraUnitario: 80,
      }).success,
    ).toBe(true);

    expect(
      schema.safeParse({
        codigoLote: 'LOT-PINZA-02',
        fechaVencimiento: '2027-01-15',
        stockInicial: 10,
        costoCompraUnitario: 80,
      }).success,
    ).toBe(false);
  });

  it('limita el descuento de urgencia entre 0 y 90%', () => {
    expect(descuentoUrgenciaSchema.safeParse({ porcentajeDescuento: 15 }).success).toBe(true);
    expect(descuentoUrgenciaSchema.safeParse({ porcentajeDescuento: 95 }).success).toBe(false);
    expect(descuentoUrgenciaSchema.safeParse({ porcentajeDescuento: -1 }).success).toBe(false);
  });

  it('valida que urgencia sea menor que preventiva en producto perecedero', () => {
    const invalido = productoFormSchema.safeParse({
      codigoBarras: '750111',
      nombre: 'Adhesivo Test',
      precioCompraUltimo: 100,
      precioVentaSugerido: 250,
      stockMinimo: '2',
      esPerecedero: true,
      diasAlertaPreventiva: '30',
      diasAdvertenciaUrgencia: '45',
      idCategoria: 1,
      idMarca: 1,
    });
    expect(invalido.success).toBe(false);
  });
});
