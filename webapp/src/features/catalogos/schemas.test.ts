import { describe, expect, it } from 'vitest';
import { categoriaFormSchema, marcaFormSchema } from './schemas';

describe('catalogos schemas', () => {
  it('valida nombre obligatorio y longitud en categorías', () => {
    const invalida = categoriaFormSchema.safeParse({ nombre: '   ', descripcion: '' });
    expect(invalida.success).toBe(false);

    const valida = categoriaFormSchema.safeParse({
      nombre: 'Pegamentos y Adhesivos',
      descripcion: 'Adhesivos grado médico',
    });
    expect(valida.success).toBe(true);
  });

  it('acepta teléfono vacío o con formato válido y rechaza caracteres inválidos', () => {
    expect(
      marcaFormSchema.safeParse({ nombre: 'Diyday', contacto: '', telefono: '' }).success,
    ).toBe(true);
    expect(
      marcaFormSchema.safeParse({ nombre: 'Diyday', contacto: 'Ana', telefono: '+52 558-505-4284' })
        .success,
    ).toBe(true);
    expect(
      marcaFormSchema.safeParse({ nombre: 'Diyday', contacto: 'Ana', telefono: 'abc123' }).success,
    ).toBe(false);
  });
});
