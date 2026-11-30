import { z } from 'zod';

export const categoriaFormSchema = z.object({
  nombre: z
    .string()
    .trim()
    .min(1, 'El nombre de la categoría es obligatorio')
    .max(50, 'El nombre de la categoría no puede exceder 50 caracteres'),
  descripcion: z
    .string()
    .trim()
    .max(250, 'La descripción de la categoría no puede exceder 250 caracteres')
    .optional()
    .or(z.literal('')),
});

export type CategoriaFormValues = z.infer<typeof categoriaFormSchema>;

export const TELEFONO_REGEX = /^$|^[0-9+\-\s()]{7,20}$/;

export const marcaFormSchema = z.object({
  nombre: z
    .string()
    .trim()
    .min(1, 'El nombre de la marca es obligatorio')
    .max(50, 'El nombre de la marca no puede exceder 50 caracteres'),
  contacto: z
    .string()
    .trim()
    .max(100, 'El contacto de la marca no puede exceder 100 caracteres')
    .optional()
    .or(z.literal('')),
  telefono: z
    .string()
    .trim()
    .max(20, 'El teléfono no puede exceder 20 caracteres')
    .regex(TELEFONO_REGEX, 'El teléfono tiene un formato inválido')
    .optional()
    .or(z.literal('')),
});

export type MarcaFormValues = z.infer<typeof marcaFormSchema>;
