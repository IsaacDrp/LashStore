import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ActiveUserProvider } from '@/app/ActiveUserContext';
import { AppShell } from '@/components/layout/AppShell';
import { ToastProvider } from '@/components/ui/ToastProvider';
import { BitacoraPage } from '@/features/bitacora/BitacoraPage';
import { CategoriasPage } from '@/features/catalogos/CategoriasPage';
import { MarcasPage } from '@/features/catalogos/MarcasPage';
import { ConfiguracionPage } from '@/features/configuracion/ConfiguracionPage';
import { InventarioProductosPage } from '@/features/inventario/InventarioProductosPage';
import { ProductoLotesPage } from '@/features/inventario/ProductoLotesPage';
import { MultimediaPage } from '@/features/multimedia/MultimediaPage';
import { PosPage } from '@/features/pos/PosPage';
import { ResumenOperativoPage } from '@/features/resumen/ResumenOperativoPage';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 20_000,
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
});

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <ActiveUserProvider>
        <ToastProvider>
          <BrowserRouter>
            <Routes>
              <Route element={<AppShell />}>
                <Route path="/" element={<ResumenOperativoPage />} />
                <Route path="/categorias" element={<CategoriasPage />} />
                <Route path="/marcas" element={<MarcasPage />} />
                <Route path="/inventario/productos" element={<InventarioProductosPage />} />
                <Route path="/inventario/productos/:id/lotes" element={<ProductoLotesPage />} />
                <Route path="/pos" element={<PosPage />} />
                <Route path="/configuracion" element={<ConfiguracionPage />} />
                <Route path="/bitacora" element={<BitacoraPage />} />
                <Route path="/multimedia" element={<MultimediaPage />} />
                <Route path="*" element={<Navigate to="/" replace />} />
              </Route>
            </Routes>
          </BrowserRouter>
        </ToastProvider>
      </ActiveUserProvider>
    </QueryClientProvider>
  );
}

export default App;
