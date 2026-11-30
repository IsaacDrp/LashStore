import { z } from 'zod';

const optionalNonNegativeIntString = z
  .string()
  .trim()
  .refine(
    (val) => val === '' || (/^\d+$/.test(val) && Number(val) >= 0),
    'Debe ser un entero mayor o igual a 0',
  );

export function parseOptionalInt(val: string | undefined): number | null {
  if (!val || val.trim() === '') return null;
  const n = Number(val.trim());
  return Number.isNaN(n) ? null : n;
}

export const productoFormSchema = z
  .object({
    codigoBarras: z
      .string()
      .trim()
      .min(1, 'El código de barras es obligatorio')
      .max(50, 'El código de barras no puede exceder 50 caracteres'),
    nombre: z
      .string()
      .trim()
      .min(1, 'El nombre del producto es obligatorio')
      .max(100, 'El nombre del producto no puede exceder 100 caracteres'),
    descripcion: z
      .string()
      .trim()
      .max(250, 'La descripción del producto no puede exceder 250 caracteres')
      .optional()
      .or(z.literal('')),
    precioCompraUltimo: z.coerce
      .number({ invalid_type_error: 'Ingresa un precio de compra válido' })
      .min(0, 'El precio de compra no puede ser negativo')
      .max(99999999.99, 'El precio de compra excede el máximo permitido'),
    precioVentaSugerido: z.coerce
      .number({ invalid_type_error: 'Ingresa un precio de venta válido' })
      .min(0, 'El precio de venta no puede ser negativo')
      .max(99999999.99, 'El precio de venta excede el máximo permitido'),
    stockMinimo: optionalNonNegativeIntString,
    esPerecedero: z.boolean(),
    diasAlertaPreventiva: optionalNonNegativeIntString,
    diasAdvertenciaUrgencia: optionalNonNegativeIntString,
    idCategoria: z.coerce.number().int().min(1, 'La categoría del producto es obligatoria'),
    idMarca: z.coerce.number().int().min(1, 'La marca del producto es obligatoria'),
  })
  .superRefine((data, ctx) => {
    const prev = parseOptionalInt(data.diasAlertaPreventiva);
    const urg = parseOptionalInt(data.diasAdvertenciaUrgencia);
    if (
      data.esPerecedero &&
      prev !== null &&
      urg !== null &&
      urg >= prev &&
      !(prev === 0 && urg === 0)
    ) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        path: ['diasAdvertenciaUrgencia'],
        message: 'Los días de urgencia deben ser menores que los días de alerta preventiva',
      });
    }
  });

export type ProductoFormValues = z.infer<typeof productoFormSchema>;

export function crearRecepcionLoteSchema(esPerecedero: boolean) {
  return z
    .object({
      codigoLote: z
        .string()
        .trim()
        .min(1, 'El código de lote es obligatorio')
        .max(50, 'El código de lote no puede exceder 50 caracteres'),
      fechaVencimiento: z.string().trim().optional().or(z.literal('')),
      stockInicial: z.coerce
        .number({ invalid_type_error: 'Ingresa una cantidad válida' })
        .int('El stock inicial debe ser un número entero')
        .min(1, 'El stock inicial debe ser mayor que cero'),
      costoCompraUnitario: z.coerce
        .number({ invalid_type_error: 'Ingresa un costo unitario válido' })
        .min(0, 'El costo unitario no puede ser negativo')
        .max(99999999.99, 'El costo unitario excede el máximo permitido'),
    })
    .superRefine((data, ctx) => {
      if (esPerecedero && !data.fechaVencimiento) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['fechaVencimiento'],
          message: 'La fecha de vencimiento es obligatoria para productos perecederos',
        });
      }
      if (!esPerecedero && data.fechaVencimiento) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          path: ['fechaVencimiento'],
          message: 'Los productos no perecederos no llevan fecha de vencimiento',
        });
      }
    });
}

export const descuentoUrgenciaSchema = z.object({
  porcentajeDescuento: z.coerce
    .number({ invalid_type_error: 'Ingresa un porcentaje válido' })
    .min(0, 'El porcentaje de descuento no puede ser menor a 0.00')
    .max(90, 'El porcentaje de descuento no puede superar 90.00'),
});

export type DescuentoUrgenciaFormValues = z.infer<typeof descuentoUrgenciaSchema>;
