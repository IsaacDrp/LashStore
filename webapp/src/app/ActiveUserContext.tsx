import * as React from 'react';
import {
  obtenerUsuarioPorId,
  STORAGE_KEY_USUARIO_ACTIVO,
  USUARIOS_SEMILLA,
  type UsuarioOperativo,
} from '@/lib/usuarios-semilla';

interface ActiveUserContextValue {
  usuarioActivo: UsuarioOperativo;
  usuarios: readonly UsuarioOperativo[];
  seleccionarUsuario: (idUsuario: number) => void;
}

const ActiveUserContext = React.createContext<ActiveUserContextValue | null>(null);

function leerUsuarioInicial(): number {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY_USUARIO_ACTIVO);
    const parsed = raw ? Number(raw) : NaN;
    if (!Number.isNaN(parsed) && USUARIOS_SEMILLA.some((u) => u.idUsuario === parsed)) {
      return parsed;
    }
  } catch {
    // localStorage no disponible
  }
  return USUARIOS_SEMILLA[0].idUsuario;
}

export function ActiveUserProvider({ children }: { children: React.ReactNode }) {
  const [idUsuario, setIdUsuario] = React.useState<number>(leerUsuarioInicial);

  const seleccionarUsuario = React.useCallback((nuevoId: number) => {
    setIdUsuario(nuevoId);
    try {
      window.localStorage.setItem(STORAGE_KEY_USUARIO_ACTIVO, String(nuevoId));
    } catch {
      // Ignorar si localStorage está bloqueado
    }
  }, []);

  const usuarioActivo = React.useMemo(() => obtenerUsuarioPorId(idUsuario), [idUsuario]);

  return (
    <ActiveUserContext.Provider
      value={{
        usuarioActivo,
        usuarios: USUARIOS_SEMILLA,
        seleccionarUsuario,
      }}
    >
      {children}
    </ActiveUserContext.Provider>
  );
}

// eslint-disable-next-line react-refresh/only-export-components
export function useActiveUser() {
  const ctx = React.useContext(ActiveUserContext);
  if (!ctx) {
    throw new Error('useActiveUser debe utilizarse dentro de ActiveUserProvider');
  }
  return ctx;
}
