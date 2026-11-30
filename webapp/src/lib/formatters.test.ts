import { describe, expect, it } from 'vitest';
import { formatearBytes, formatearFecha, formatearMoneda, formatearPorcentaje } from './formatters';

describe('formatters', () => {
  it('formatea moneda en MXN', () => {
    expect(formatearMoneda(350)).toContain('350.00');
    expect(formatearMoneda(null)).toBe('$0.00');
  });

  it('formatea fechas ISO locales sin perder el día', () => {
    const texto = formatearFecha('2026-12-15');
    expect(texto).toContain('15');
    expect(texto).toContain('2026');
  });

  it('formatea porcentajes y tamaños de archivo', () => {
    expect(formatearPorcentaje(15)).toBe('15%');
    expect(formatearPorcentaje(12.5)).toBe('12.50%');
    expect(formatearBytes(2048)).toBe('2.0 KB');
  });
});
