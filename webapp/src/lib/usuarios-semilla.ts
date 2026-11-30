export type RolOperativo = 'ADMIN' | 'ALMACEN' | 'ASESOR' | 'CAJERO';

export interface UsuarioOperativo {
  idUsuario: number;
  username: string;
  nombreCompleto: string;
  rol: RolOperativo;
  etiquetaRol: string;
  tieneCajaAbiertaSemilla: boolean;
}

/**
 * Usuarios semilla definidos en doc/IADRP_DDL.sql (sección 8.2 y 8.3).
 * Selector temporal mientras se integra Spring Security en Iteración 5.
 */
export const USUARIOS_SEMILLA: readonly UsuarioOperativo[] = [
  {
    idUsuario: 1,
    username: 'admin',
    nombreCompleto: 'Isaac Abraham De Ramón Pérez',
    rol: 'ADMIN',
    etiquetaRol: 'Administrador',
    tieneCajaAbiertaSemilla: false,
  },
  {
    idUsuario: 2,
    username: 'almacen1',
    nombreCompleto: 'María López Santiago',
    rol: 'ALMACEN',
    etiquetaRol: 'Almacén',
    tieneCajaAbiertaSemilla: false,
  },
  {
    idUsuario: 3,
    username: 'asesor1',
    nombreCompleto: 'Sofía Hernández Morales',
    rol: 'ASESOR',
    etiquetaRol: 'Asesor',
    tieneCajaAbiertaSemilla: false,
  },
  {
    idUsuario: 4,
    username: 'cajero1',
    nombreCompleto: 'Carlos Gómez Juárez',
    rol: 'CAJERO',
    etiquetaRol: 'Cajero (Caja abierta)',
    tieneCajaAbiertaSemilla: true,
  },
] as const;

export const STORAGE_KEY_USUARIO_ACTIVO = 'lashstore.activeUserId';

export function obtenerUsuarioPorId(idUsuario: number): UsuarioOperativo {
  return (
    USUARIOS_SEMILLA.find((u) => u.idUsuario === idUsuario) ?? USUARIOS_SEMILLA[0]
  );
}
