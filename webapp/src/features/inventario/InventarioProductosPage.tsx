import * as React from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Plus,
  Search,
  Package,
  Layers,
  Pencil,
  Trash2,
  AlertTriangle,
} from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { ConfiguracionContextualDrawer } from '@/components/shared/ConfiguracionContextualDrawer';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { EmptyState } from '@/components/shared/EmptyState';
import { PageHeader } from '@/components/shared/PageHeader';
import { ProductoThumb } from '@/components/shared/ProductoThumb';
import { SemaforoBadge } from '@/components/shared/SemaforoBadge';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Switch } from '@/components/ui/Switch';
import { useToast } from '@/components/ui/ToastProvider';
import { inventarioApi, inventarioKeys } from '@/features/inventario/api';
import { ProductoFormDialog } from '@/features/inventario/ProductoFormDialog';
import { obtenerMensajeError } from '@/lib/api-client';
import { cn } from '@/lib/cn';
import { formatearFecha, formatearMoneda, formatearPorcentaje } from '@/lib/formatters';
import type { ProductoResponseDto } from '@/types/inventario';

type ModoVista = 'vendible' | 'admin';

export function InventarioProductosPage() {
  const { usuarioActivo } = useActiveUser();
  const { notify } = useToast();
  const queryClient = useQueryClient();

  const [modo, setModo] = React.useState<ModoVista>('vendible');
  const [busqueda, setBusqueda] = React.useState('');
  const [soloActivosAdmin, setSoloActivosAdmin] = React.useState(false);
  const [modalFormAbierto, setModalFormAbierto] = React.useState(false);
  const [editando, setEditando] = React.useState<ProductoResponseDto | null>(null);
  const [porEliminar, setPorEliminar] = React.useState<ProductoResponseDto | null>(null);

  const catalogoQuery = useQuery({
    queryKey: inventarioKeys.catalogo(),
    queryFn: () => inventarioApi.listarCatalogo(),
    enabled: modo === 'vendible',
  });

  const adminQuery = useQuery({
    queryKey: inventarioKeys.admin(soloActivosAdmin),
    queryFn: () => inventarioApi.listarAdmin(soloActivosAdmin),
    enabled: modo === 'admin',
  });

  const eliminarMutation = useMutation({
    mutationFn: (prod: ProductoResponseDto) =>
      inventarioApi.eliminarProducto(prod.idProducto, usuarioActivo.idUsuario),
    onSuccess: (_, prod) => {
      void queryClient.invalidateQueries({ queryKey: inventarioKeys.all });
      setPorEliminar(null);
      notify({
        tone: 'info',
        titulo: 'Producto desactivado',
        descripcion: `${prod.nombre} fue dado de baja conservando su historial.`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo desactivar el producto',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const vendiblesFiltrados = React.useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return (catalogoQuery.data ?? []).filter(
      (p) =>
        !q ||
        p.nombre.toLowerCase().includes(q) ||
        p.codigoBarras.toLowerCase().includes(q) ||
        (p.loteSugerido?.codigoLote.toLowerCase().includes(q) ?? false),
    );
  }, [catalogoQuery.data, busqueda]);

  const adminFiltrados = React.useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return (adminQuery.data ?? []).filter(
      (p) =>
        !q ||
        p.nombre.toLowerCase().includes(q) ||
        p.codigoBarras.toLowerCase().includes(q) ||
        p.nombreCategoria.toLowerCase().includes(q) ||
        p.nombreMarca.toLowerCase().includes(q),
    );
  }, [adminQuery.data, busqueda]);

  const abrirNuevo = () => {
    setEditando(null);
    setModalFormAbierto(true);
  };

  const abrirEditar = (prod: ProductoResponseDto) => {
    setEditando(prod);
    setModalFormAbierto(true);
  };

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Almacén y Rotación por Frescura"
        titulo="Inventario y Lotes"
        descripcion="Separación entre existencia física y stock vendible, sugerencia automática FEFO/FIFO y gestión administrativa."
        acciones={
          <>
            <ConfiguracionContextualDrawer
              codigoModulo="INVENTARIO"
              etiquetaModulo="Inventario"
              triggerLabel="Umbrales del módulo"
            />
            <Button onClick={abrirNuevo}>
              <Plus className="h-4 w-4" /> Nuevo producto
            </Button>
          </>
        }
      />

      {/* Conmutador de vista y búsqueda */}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div
          role="tablist"
          aria-label="Modo de vista de inventario"
          className="inline-flex rounded-lg bg-hairline/70 p-1"
        >
          <button
            type="button"
            role="tab"
            aria-selected={modo === 'vendible'}
            onClick={() => setModo('vendible')}
            className={cn(
              'rounded-md px-3.5 py-1.5 text-sm font-medium transition-colors cursor-pointer',
              modo === 'vendible'
                ? 'bg-white text-ink shadow-xs'
                : 'text-mauve hover:text-ink',
            )}
          >
            Catálogo Vendible (FEFO/FIFO)
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={modo === 'admin'}
            onClick={() => setModo('admin')}
            className={cn(
              'rounded-md px-3.5 py-1.5 text-sm font-medium transition-colors cursor-pointer',
              modo === 'admin'
                ? 'bg-white text-ink shadow-xs'
                : 'text-mauve hover:text-ink',
            )}
          >
            Administración de Productos
          </button>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <div className="relative w-full sm:w-72">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-mauve" />
            <Input
              value={busqueda}
              onChange={(e) => setBusqueda(e.target.value)}
              placeholder="Buscar por nombre, código o lote..."
              className="pl-9"
            />
          </div>
          {modo === 'admin' ? (
            <label className="flex items-center gap-2 text-xs font-medium text-ink cursor-pointer">
              <Switch checked={soloActivosAdmin} onCheckedChange={setSoloActivosAdmin} />
              <span>Solo activos</span>
            </label>
          ) : null}
        </div>
      </div>

      {/* Vista 1: Catálogo Vendible */}
      {modo === 'vendible' ? (
        <>
          {catalogoQuery.isError ? <ApiErrorAlert error={catalogoQuery.error} /> : null}
          {catalogoQuery.isLoading ? (
            <p className="py-10 text-sm text-mauve">Consultando catálogo vendible...</p>
          ) : vendiblesFiltrados.length === 0 ? (
            <EmptyState
              icono={<Package className="h-8 w-8" />}
              titulo="Sin productos en catálogo"
              descripcion="No se encontraron productos que coincidan con tu búsqueda."
            />
          ) : (
            <div className="overflow-x-auto rounded-xl border border-hairline bg-white shadow-xs">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-hairline bg-cotton text-xs font-medium text-mauve">
                    <th className="px-4 py-3 font-semibold">Producto</th>
                    <th className="px-4 py-3 font-semibold">Rotación</th>
                    <th className="px-4 py-3 font-semibold">Stock Vendible</th>
                    <th className="px-4 py-3 font-semibold">Lote Sugerido</th>
                    <th className="px-4 py-3 text-right font-semibold">Precio Neto</th>
                    <th className="px-4 py-3 text-right font-semibold">Lotes</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-hairline">
                  {vendiblesFiltrados.map((prod) => (
                    <tr key={prod.idProducto} className="transition-colors hover:bg-cotton">
                      <td className="px-4 py-3">
                        <div className="flex items-center gap-3">
                          <ProductoThumb src={prod.imagenUrl} alt={prod.nombre} size="sm" />
                          <div>
                            <p className="font-medium text-ink">{prod.nombre}</p>
                            <p className="text-xs text-mauve tabular-nums">{prod.codigoBarras}</p>
                          </div>
                        </div>
                      </td>
                      <td className="px-4 py-3">
                        <Badge variant={prod.esPerecedero ? 'mauve' : 'neutral'}>
                          {prod.esPerecedero ? 'FEFO · Perecedero' : 'FIFO · Herramienta'}
                        </Badge>
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex flex-wrap items-center gap-1.5">
                          <span className="text-base font-semibold text-ink tabular-nums">
                            {prod.stockVendible}
                          </span>
                          <span className="text-xs text-mauve">
                            / físico {prod.stockFisicoTotal}
                          </span>
                          {prod.alertaStockVendibleBajo ? (
                            <Badge variant="warning">
                              <AlertTriangle className="h-3 w-3" /> Bajo (mín. {prod.stockMinimo})
                            </Badge>
                          ) : null}
                          {prod.stockBloqueadoRetiro > 0 ? (
                            <Badge variant="danger">
                              {prod.stockBloqueadoRetiro} en retiro
                            </Badge>
                          ) : null}
                        </div>
                      </td>
                      <td className="px-4 py-3">
                        {prod.loteSugerido ? (
                          <div className="space-y-1">
                            <div className="flex flex-wrap items-center gap-1.5">
                              <code className="text-xs font-semibold text-ink">
                                {prod.loteSugerido.codigoLote}
                              </code>
                              <SemaforoBadge
                                estado={prod.loteSugerido.codigoEstadoAlerta}
                                compacto
                              />
                            </div>
                            <p className="text-xs text-mauve">
                              {prod.loteSugerido.fechaVencimiento
                                ? `Vence: ${formatearFecha(prod.loteSugerido.fechaVencimiento)}`
                                : 'Sin caducidad'}
                              {prod.loteSugerido.porcentajeDescuentoUrgencia > 0
                                ? ` · Desc. ${formatearPorcentaje(prod.loteSugerido.porcentajeDescuentoUrgencia)}`
                                : ''}
                            </p>
                          </div>
                        ) : (
                          <span className="text-xs text-mauve">Sin lotes disponibles</span>
                        )}
                      </td>
                      <td className="px-4 py-3 text-right tabular-nums">
                        {prod.loteSugerido && prod.loteSugerido.descuentoUnitario > 0 ? (
                          <div>
                            <p className="font-semibold text-semaforo-urgencia">
                              {formatearMoneda(prod.loteSugerido.precioNetoUnitario)}
                            </p>
                            <p className="text-xs text-mauve line-through">
                              {formatearMoneda(prod.loteSugerido.precioBrutoUnitario)}
                            </p>
                          </div>
                        ) : (
                          <p className="font-semibold text-ink">
                            {formatearMoneda(prod.precioVentaSugerido)}
                          </p>
                        )}
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Button asChild size="sm" variant="outline">
                          <Link to={`/inventario/productos/${prod.idProducto}/lotes`}>
                            <Layers className="h-3.5 w-3.5" /> Gestionar
                          </Link>
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      ) : (
        /* Vista 2: Administración de Productos */
        <>
          {adminQuery.isError ? <ApiErrorAlert error={adminQuery.error} /> : null}
          {adminQuery.isLoading ? (
            <p className="py-10 text-sm text-mauve">Cargando catálogo administrativo...</p>
          ) : adminFiltrados.length === 0 ? (
            <EmptyState
              icono={<Package className="h-8 w-8" />}
              titulo="Sin productos registrados"
              descripcion="Agrega tu primer producto cosmético o herramienta al catálogo."
              accion={<Button onClick={abrirNuevo}>Nuevo producto</Button>}
            />
          ) : (
            <div className="overflow-x-auto rounded-xl border border-hairline bg-white shadow-xs">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-hairline bg-cotton text-xs font-medium text-mauve">
                    <th className="px-4 py-3 font-semibold">Producto</th>
                    <th className="px-4 py-3 font-semibold">Categoría / Marca</th>
                    <th className="px-4 py-3 text-right font-semibold">Compra / Venta</th>
                    <th className="px-4 py-3 font-semibold">Umbrales (días)</th>
                    <th className="px-4 py-3 font-semibold">Estado</th>
                    <th className="px-4 py-3 text-right font-semibold">Acciones</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-hairline">
                  {adminFiltrados.map((prod) => (
                    <tr key={prod.idProducto} className="transition-colors hover:bg-cotton">
                      <td className="px-4 py-3">
                        <div className="flex items-center gap-3">
                          <ProductoThumb src={prod.imagenUrl} alt={prod.nombre} size="sm" />
                          <div>
                            <p className="font-medium text-ink">{prod.nombre}</p>
                            <p className="text-xs text-mauve tabular-nums">
                              {prod.codigoBarras} · Stock físico: {prod.stockTotal} (mín.{' '}
                              {prod.stockMinimo})
                            </p>
                          </div>
                        </div>
                      </td>
                      <td className="px-4 py-3 text-xs text-mauve">
                        <p className="font-medium text-ink">{prod.nombreCategoria}</p>
                        <p>{prod.nombreMarca}</p>
                      </td>
                      <td className="px-4 py-3 text-right text-xs tabular-nums">
                        <p className="text-mauve">{formatearMoneda(prod.precioCompraUltimo)}</p>
                        <p className="font-semibold text-ink">
                          {formatearMoneda(prod.precioVentaSugerido)}
                        </p>
                      </td>
                      <td className="px-4 py-3 text-xs text-mauve">
                        {prod.esPerecedero ? (
                          <span>
                            Prev: {prod.diasAlertaPreventiva ?? 'Global'} · Urg:{' '}
                            {prod.diasAdvertenciaUrgencia ?? 'Global'}
                          </span>
                        ) : (
                          <span>No perecedero (FIFO)</span>
                        )}
                      </td>
                      <td className="px-4 py-3">
                        <Badge variant={prod.activo ? 'success' : 'neutral'}>
                          {prod.activo ? 'Activo' : 'Inactivo'}
                        </Badge>
                      </td>
                      <td className="px-4 py-3 text-right">
                        <div className="inline-flex items-center gap-1">
                          <Button asChild size="sm" variant="ghost" title="Ver lotes">
                            <Link to={`/inventario/productos/${prod.idProducto}/lotes`}>
                              <Layers className="h-3.5 w-3.5" />
                            </Link>
                          </Button>
                          <Button
                            size="sm"
                            variant="ghost"
                            onClick={() => abrirEditar(prod)}
                            aria-label={`Editar ${prod.nombre}`}
                          >
                            <Pencil className="h-3.5 w-3.5" />
                          </Button>
                          {prod.activo ? (
                            <Button
                              size="sm"
                              variant="ghost"
                              onClick={() => setPorEliminar(prod)}
                              aria-label={`Desactivar ${prod.nombre}`}
                              className="text-semaforo-retiro hover:text-semaforo-retiro"
                            >
                              <Trash2 className="h-3.5 w-3.5" />
                            </Button>
                          ) : null}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}

      <ProductoFormDialog
        open={modalFormAbierto}
        onOpenChange={setModalFormAbierto}
        producto={editando}
      />

      <ConfirmDialog
        open={Boolean(porEliminar)}
        onOpenChange={(open) => !open && setPorEliminar(null)}
        titulo="Desactivar producto"
        descripcion={`¿Deseas desactivar "${porEliminar?.nombre ?? ''}"? Sus lotes y ventas históricas permanecerán intactos.`}
        textoConfirmar="Desactivar"
        cargando={eliminarMutation.isPending}
        onConfirmar={() => porEliminar && eliminarMutation.mutate(porEliminar)}
      />
    </div>
  );
}
