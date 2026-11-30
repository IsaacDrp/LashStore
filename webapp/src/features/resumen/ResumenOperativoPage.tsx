import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  ShoppingBag,
  Package,
  AlertTriangle,
  Flame,
  Ban,
  ArrowRight,
  SlidersHorizontal,
} from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { PageHeader } from '@/components/shared/PageHeader';
import { SemaforoBadge } from '@/components/shared/SemaforoBadge';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { inventarioApi, inventarioKeys } from '@/features/inventario/api';
import { formatearMoneda } from '@/lib/formatters';

export function ResumenOperativoPage() {
  const { usuarioActivo } = useActiveUser();

  const catalogoQuery = useQuery({
    queryKey: inventarioKeys.catalogo(),
    queryFn: () => inventarioApi.listarCatalogo(),
  });

  const productos = catalogoQuery.data ?? [];
  const totalVendibles = productos.length;
  const conStockBajo = productos.filter((p) => p.alertaStockVendibleBajo);
  const conBloqueadoRetiro = productos.filter((p) => p.stockBloqueadoRetiro > 0);
  const conLoteUrgencia = productos.filter(
    (p) => p.loteSugerido?.codigoEstadoAlerta === 'URGENCIA',
  );
  const conLotePreventiva = productos.filter(
    (p) => p.loteSugerido?.codigoEstadoAlerta === 'PREVENTIVA',
  );

  return (
    <div className="space-y-8">
      <PageHeader
        eyebrow="Operación Diaria · Lash Store Texcoco"
        titulo="Resumen Operativo"
        descripcion={`Sesión de trabajo activa como ${usuarioActivo.nombreCompleto} (${usuarioActivo.etiquetaRol}). Control de frescura por lote y punto de venta en mostrador.`}
        acciones={
          <>
            <Button asChild>
              <Link to="/pos">
                <ShoppingBag className="h-4 w-4" />
                Ir al Punto de Venta
              </Link>
            </Button>
            <Button asChild variant="outline">
              <Link to="/inventario/productos">
                <Package className="h-4 w-4" />
                Gestionar Inventario
              </Link>
            </Button>
          </>
        }
      />

      {catalogoQuery.isError ? <ApiErrorAlert error={catalogoQuery.error} /> : null}

      {/* Métricas editoriales separadas por filetes finos */}
      <section className="grid grid-cols-1 divide-y divide-hairline overflow-hidden rounded-xl border border-hairline bg-white shadow-xs sm:grid-cols-2 sm:divide-x sm:divide-y-0 lg:grid-cols-4">
        <div className="p-5">
          <p className="text-sm font-medium text-mauve">Catálogo Activo</p>
          <p className="mt-2 text-3xl font-semibold text-ink tabular-nums">
            {catalogoQuery.isLoading ? '—' : totalVendibles}
          </p>
          <p className="mt-1 text-xs text-mauve">Productos listos para mostrador</p>
        </div>

        <div className="p-5">
          <div className="flex items-center justify-between">
            <p className="text-sm font-medium text-mauve">Stock Vendible Bajo</p>
            <AlertTriangle className="h-4 w-4 text-semaforo-preventiva" />
          </div>
          <p className="mt-2 text-3xl font-semibold text-semaforo-preventiva tabular-nums">
            {catalogoQuery.isLoading ? '—' : conStockBajo.length}
          </p>
          <p className="mt-1 text-xs text-mauve">En o debajo de su mínimo configurado</p>
        </div>

        <div className="p-5">
          <div className="flex items-center justify-between">
            <p className="text-sm font-medium text-mauve">Lotes en Urgencia</p>
            <Flame className="h-4 w-4 text-semaforo-urgencia" />
          </div>
          <p className="mt-2 text-3xl font-semibold text-semaforo-urgencia tabular-nums">
            {catalogoQuery.isLoading ? '—' : conLoteUrgencia.length}
          </p>
          <p className="mt-1 text-xs text-mauve">
            {conLotePreventiva.length} adicionales en alerta preventiva
          </p>
        </div>

        <div className="p-5">
          <div className="flex items-center justify-between">
            <p className="text-sm font-medium text-mauve">Bloqueados en Retiro</p>
            <Ban className="h-4 w-4 text-semaforo-retiro" />
          </div>
          <p className="mt-2 text-3xl font-semibold text-semaforo-retiro tabular-nums">
            {catalogoQuery.isLoading ? '—' : conBloqueadoRetiro.length}
          </p>
          <p className="mt-1 text-xs text-mauve">Excluidos automáticamente de venta</p>
        </div>
      </section>

      {/* Productos prioritarios de atención */}
      <section className="grid gap-8 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <div className="mb-3 flex items-end justify-between">
            <div>
              <h2 className="font-editorial text-2xl font-semibold text-ink">
                Productos con atención prioritaria
              </h2>
            </div>
            <Link
              to="/inventario/productos"
              className="inline-flex items-center gap-1 text-xs font-semibold text-ruby hover:underline"
            >
              Ver inventario completo <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          </div>

          {catalogoQuery.isLoading ? (
            <p className="rounded-xl border border-hairline bg-white px-5 py-8 text-sm text-mauve shadow-xs">Cargando estado del inventario...</p>
          ) : productos.length === 0 ? (
            <p className="rounded-xl border border-hairline bg-white px-5 py-8 text-sm text-mauve shadow-xs">No hay productos registrados todavía.</p>
          ) : (
            <div className="divide-y divide-hairline overflow-hidden rounded-xl border border-hairline bg-white shadow-xs">
              {productos.slice(0, 6).map((prod) => (
                <div
                  key={prod.idProducto}
                  className="flex flex-wrap items-center justify-between gap-3 px-5 py-3.5"
                >
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <Link
                        to={`/inventario/productos/${prod.idProducto}/lotes`}
                        className="font-medium text-ink hover:text-ruby"
                      >
                        {prod.nombre}
                      </Link>
                      {prod.alertaStockVendibleBajo ? (
                        <Badge variant="warning">Stock bajo</Badge>
                      ) : null}
                      {prod.loteSugerido ? (
                        <SemaforoBadge estado={prod.loteSugerido.codigoEstadoAlerta} compacto />
                      ) : null}
                    </div>
                    <p className="mt-0.5 text-xs text-mauve">
                      Código {prod.codigoBarras} · Vendible:{' '}
                      <strong className="text-ink">{prod.stockVendible}</strong>
                      {prod.stockBloqueadoRetiro > 0
                        ? ` · Retiro: ${prod.stockBloqueadoRetiro}`
                        : ''}
                      {prod.loteSugerido
                        ? ` · Lote sugerido: ${prod.loteSugerido.codigoLote}`
                        : ' · Sin lote vendible'}
                    </p>
                  </div>
                  <div className="text-right">
                    <p className="text-sm font-semibold text-ink tabular-nums">
                      {formatearMoneda(
                        prod.loteSugerido?.precioNetoUnitario ?? prod.precioVentaSugerido,
                      )}
                    </p>
                    <Link
                      to={`/inventario/productos/${prod.idProducto}/lotes`}
                      className="text-xs text-mauve hover:text-ruby"
                    >
                      Ver lotes →
                    </Link>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Accesos directos */}
        <div>
          <div className="mb-3">
            <h2 className="font-editorial text-2xl font-semibold text-ink">
              Estaciones de trabajo
            </h2>
          </div>

          <div className="divide-y divide-hairline overflow-hidden rounded-xl border border-hairline bg-white shadow-xs">
            <Link
              to="/pos"
              className="flex items-center justify-between px-5 py-3.5 transition-colors hover:bg-cotton hover:text-ruby"
            >
              <div>
                <p className="text-sm font-semibold">Mostrador y Cobro (POS)</p>
                <p className="text-xs text-mauve">
                  Venta directa con partición automática por lote
                </p>
              </div>
              <ArrowRight className="h-4 w-4 text-mauve" />
            </Link>

            <Link
              to="/inventario/productos"
              className="flex items-center justify-between px-5 py-3.5 transition-colors hover:bg-cotton hover:text-ruby"
            >
              <div>
                <p className="text-sm font-semibold">Recepción de Lotes y Frescura</p>
                <p className="text-xs text-mauve">
                  Altas, rotación FEFO/FIFO y descuentos de urgencia
                </p>
              </div>
              <ArrowRight className="h-4 w-4 text-mauve" />
            </Link>

            <Link
              to="/configuracion"
              className="flex items-center justify-between px-5 py-3.5 transition-colors hover:bg-cotton hover:text-ruby"
            >
              <div className="flex items-center gap-2">
                <SlidersHorizontal className="h-4 w-4 text-mauve" />
                <div>
                  <p className="text-sm font-semibold">Gobierno y Scheduler</p>
                  <p className="text-xs text-mauve">
                    Umbrales por módulo y programación del semáforo
                  </p>
                </div>
              </div>
              <ArrowRight className="h-4 w-4 text-mauve" />
            </Link>
          </div>
        </div>
      </section>
    </div>
  );
}
