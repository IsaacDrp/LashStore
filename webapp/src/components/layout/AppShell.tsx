import * as React from 'react';
import { NavLink, Outlet } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  LayoutDashboard,
  ShoppingBag,
  Package,
  Tags,
  Sparkles,
  SlidersHorizontal,
  ClipboardList,
  Camera,
  Menu,
  X,
  PanelLeftClose,
  PanelLeftOpen,
  UserCheck,
} from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { LashEmblem } from '@/components/shared/LashEmblem';
import { NativeSelect } from '@/components/ui/Input';
import { apiClient } from '@/lib/api-client';
import { cn } from '@/lib/cn';
import type { HealthResponseDto } from '@/types/api';

interface NavItem {
  to: string;
  label: string;
  icon: typeof LayoutDashboard;
  end?: boolean;
}

const NAV_GROUPS: Array<{ titulo: string; items: NavItem[] }> = [
  {
    titulo: 'Operación',
    items: [
      { to: '/', label: 'Resumen', icon: LayoutDashboard, end: true },
      { to: '/pos', label: 'Punto de Venta', icon: ShoppingBag },
      { to: '/inventario/productos', label: 'Inventario y Lotes', icon: Package },
    ],
  },
  {
    titulo: 'Catálogos',
    items: [
      { to: '/categorias', label: 'Categorías', icon: Tags },
      { to: '/marcas', label: 'Marcas', icon: Sparkles },
    ],
  },
  {
    titulo: 'Gobierno y Soporte',
    items: [
      { to: '/configuracion', label: 'Configuración', icon: SlidersHorizontal },
      { to: '/bitacora', label: 'Bitácora', icon: ClipboardList },
      { to: '/multimedia', label: 'Multimedia', icon: Camera },
    ],
  },
];

function useBackendHealth() {
  return useQuery({
    queryKey: ['actuator-health'],
    queryFn: () => apiClient.get<HealthResponseDto>('/actuator/health'),
    refetchInterval: 30_000,
    retry: false,
  });
}

export function AppShell() {
  const [sidebarColapsada, setSidebarColapsada] = React.useState(false);
  const [drawerMovilAbierto, setDrawerMovilAbierto] = React.useState(false);
  const { usuarioActivo, usuarios, seleccionarUsuario } = useActiveUser();
  const healthQuery = useBackendHealth();

  const backendUp = healthQuery.data?.status === 'UP';

  const renderNavLinks = (compacto: boolean, alNavegar?: () => void) => (
    <nav className="flex-1 space-y-5 overflow-y-auto px-3 py-4" aria-label="Navegación principal">
      {NAV_GROUPS.map((grupo) => (
        <div key={grupo.titulo}>
          {!compacto ? (
            <p className="px-3 pb-1.5 text-xs font-medium text-mauve-soft">{grupo.titulo}</p>
          ) : (
            <div className="mx-2 mb-2 border-t border-hairline/70" />
          )}
          <ul className="space-y-1">
            {grupo.items.map((item) => {
              const Icon = item.icon;
              return (
                <li key={item.to}>
                  <NavLink
                    to={item.to}
                    end={item.end}
                    onClick={alNavegar}
                    title={compacto ? item.label : undefined}
                    className={({ isActive }) =>
                      cn(
                        'flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors',
                        compacto && 'justify-center px-2',
                        isActive
                          ? 'bg-silk font-semibold text-ruby-dark'
                          : 'text-ink/75 hover:bg-cotton hover:text-ink',
                      )
                    }
                  >
                    <Icon className="h-4 w-4 shrink-0" strokeWidth={1.6} />
                    {!compacto ? <span className="truncate">{item.label}</span> : null}
                  </NavLink>
                </li>
              );
            })}
          </ul>
        </div>
      ))}
    </nav>
  );

  return (
    <div className="flex min-h-screen bg-cotton text-ink">
      {/* Sidebar escritorio */}
      <aside
        className={cn(
          'no-print hidden border-r border-hairline bg-white transition-all duration-200 lg:flex lg:flex-col',
          sidebarColapsada ? 'lg:w-[74px]' : 'lg:w-64',
        )}
      >
        <div className="flex h-16 items-center justify-between border-b border-hairline px-4">
          <div className={cn('flex items-center gap-2.5 overflow-hidden', sidebarColapsada && 'justify-center w-full')}>
            <LashEmblem width={sidebarColapsada ? 36 : 44} height={sidebarColapsada ? 18 : 22} className="text-ink" />
            {!sidebarColapsada ? (
              <div className="min-w-0 leading-tight">
                <p className="font-editorial text-xl font-semibold italic tracking-tight text-ink">
                  Lash Store
                </p>
                <p className="text-xs text-mauve">Texcoco</p>
              </div>
            ) : null}
          </div>
          {!sidebarColapsada ? (
            <button
              type="button"
              onClick={() => setSidebarColapsada(true)}
              aria-label="Colapsar menú lateral"
              className="rounded-lg p-1.5 text-mauve hover:bg-silk hover:text-ink cursor-pointer"
            >
              <PanelLeftClose className="h-4 w-4" />
            </button>
          ) : null}
        </div>

        {renderNavLinks(sidebarColapsada)}

        {sidebarColapsada ? (
          <div className="border-t border-hairline p-3">
            <button
              type="button"
              onClick={() => setSidebarColapsada(false)}
              aria-label="Expandir menú lateral"
              className="flex w-full items-center justify-center rounded-lg p-2 text-mauve hover:bg-silk hover:text-ink cursor-pointer"
            >
              <PanelLeftOpen className="h-4 w-4" />
            </button>
          </div>
        ) : null}
      </aside>

      {/* Drawer móvil */}
      {drawerMovilAbierto ? (
        <div className="no-print fixed inset-0 z-50 flex lg:hidden">
          <div
            className="fixed inset-0 bg-ink/35 backdrop-blur-[2px]"
            onClick={() => setDrawerMovilAbierto(false)}
          />
          <aside className="relative z-10 flex w-72 max-w-[85vw] flex-col border-r border-hairline bg-white shadow-xl">
            <div className="flex h-16 items-center justify-between border-b border-hairline px-4">
              <div className="flex items-center gap-2.5">
                <LashEmblem width={42} height={21} className="text-ink" />
                <div className="leading-tight">
                  <p className="font-editorial text-xl font-semibold italic text-ink">
                    Lash Store
                  </p>
                  <p className="text-xs text-mauve">Texcoco</p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setDrawerMovilAbierto(false)}
                aria-label="Cerrar navegación"
                className="rounded-lg p-1.5 text-mauve hover:bg-silk hover:text-ink cursor-pointer"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            {renderNavLinks(false, () => setDrawerMovilAbierto(false))}
          </aside>
        </div>
      ) : null}

      {/* Contenido principal */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="no-print sticky top-0 z-30 flex h-16 items-center justify-between gap-3 border-b border-hairline bg-white/80 px-4 backdrop-blur-md sm:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setDrawerMovilAbierto(true)}
              aria-label="Abrir navegación"
              className="rounded-lg p-2 text-ink hover:bg-silk lg:hidden cursor-pointer"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div className="flex items-center gap-2 lg:hidden">
              <LashEmblem width={34} height={17} className="text-ink" />
              <span className="font-editorial text-lg font-semibold italic">Lash Store</span>
            </div>
            <div
              className={cn(
                'hidden items-center gap-2 text-xs font-medium sm:inline-flex',
                backendUp || healthQuery.isLoading ? 'text-mauve' : 'text-semaforo-retiro',
              )}
              title="Estado de conexión con /actuator/health"
            >
              <span
                aria-hidden="true"
                className={cn(
                  'h-2 w-2 rounded-full',
                  healthQuery.isLoading
                    ? 'bg-mauve-soft'
                    : backendUp
                      ? 'bg-semaforo-normal'
                      : 'bg-semaforo-retiro',
                )}
              />
              <span>
                {healthQuery.isLoading
                  ? 'Verificando API...'
                  : backendUp
                    ? 'API en línea'
                    : 'API sin conexión'}
              </span>
            </div>
          </div>

          {/* Selector temporal de usuario operativo */}
          <div className="flex items-center gap-2">
            <label
              htmlFor="selector-usuario-operativo"
              className="hidden items-center gap-1.5 text-xs text-mauve md:flex"
            >
              <UserCheck className="h-3.5 w-3.5" />
              <span>Operador:</span>
            </label>
            <NativeSelect
              id="selector-usuario-operativo"
              aria-label="Usuario operativo activo"
              value={usuarioActivo.idUsuario}
              onChange={(e) => seleccionarUsuario(Number(e.target.value))}
              wrapperClassName="w-44 sm:w-56"
              className="h-8 text-xs"
            >
              {usuarios.map((u) => (
                <option key={u.idUsuario} value={u.idUsuario}>
                  {u.username} · {u.etiquetaRol}
                </option>
              ))}
            </NativeSelect>
          </div>
        </header>

        <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 lg:px-8">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
