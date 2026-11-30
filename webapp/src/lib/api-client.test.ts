import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, apiClient, construirQuery } from './api-client';

describe('api-client', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('construye query params omitiendo valores vacíos o nulos', () => {
    expect(
      construirQuery({
        soloActivas: true,
        modulo: 'INVENTARIO',
        vacio: '',
        nulo: null,
        indefinido: undefined,
      }),
    ).toBe('?soloActivas=true&modulo=INVENTARIO');
  });

  it('parsea ErrorApiResponseDto en respuestas 400 con erroresCampo', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(
        JSON.stringify({
          timestamp: '2026-11-29T18:00:00',
          estado: 400,
          error: 'Bad Request',
          mensaje: 'Error de validación en los datos enviados',
          ruta: '/api/marcas',
          erroresCampo: {
            nombre: 'El nombre de la marca es obligatorio',
          },
        }),
        {
          status: 400,
          headers: { 'Content-Type': 'application/json' },
        },
      ),
    );

    await expect(apiClient.post('/api/marcas', { nombre: '' })).rejects.toSatisfy(
      (err: unknown) =>
        err instanceof ApiError &&
        err.estado === 400 &&
        err.mensaje === 'Error de validación en los datos enviados' &&
        err.erroresCampo.nombre === 'El nombre de la marca es obligatorio',
    );
  });

  it('retorna undefined en respuestas 204 No Content', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(null, { status: 204 }));
    const res = await apiClient.delete('/api/categorias/1', { idUsuario: 1 });
    expect(res).toBeUndefined();
  });

  it('parsea 409 Conflict de regla de negocio', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(
        JSON.stringify({
          timestamp: '2026-11-29T18:05:00',
          estado: 409,
          error: 'Conflict',
          mensaje: 'El cajero no tiene una sesión de caja abierta',
          ruta: '/api/ventas/directas',
          erroresCampo: {},
        }),
        {
          status: 409,
          headers: { 'Content-Type': 'application/json' },
        },
      ),
    );

    await expect(apiClient.post('/api/ventas/directas', {})).rejects.toMatchObject({
      estado: 409,
      mensaje: 'El cajero no tiene una sesión de caja abierta',
    });
  });
});
