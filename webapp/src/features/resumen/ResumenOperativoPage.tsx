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
import { cn } from '@/lib/cn';

const ESTACIONES = [
  {
    to: '/pos',
    titulo: 'Mostrador y cobro (POS)',
    detalle: 'Venta directa con partición automática por lote',
    Icon: ShoppingBag,
  },
  {
    to: '/inventario/productos',
    titulo: 'Recepción de lotes y frescura',
    detalle: 'Altas, rotación FEFO/FIFO y descuentos de urgencia',
    Icon: Package,
  },
  {
    to: '/configuracion',
    titulo: 'Gobierno y scheduler',
    detalle: 'Umbrales por módulo y programación del semáforo',
    Icon: SlidersHorizontal,
  },
];

function Metrica({
  titulo,
  valor,
  cargando,
  detalle,
  Icon,
  colorAlerta,
}: {
  titulo: string;
  valor: number;
  cargando: boolean;
  detalle: string;
  Icon?: typeof AlertTriangle;
  colorAlerta?: string;
}) {
  const enAlerta = Boolean(colorAlerta) && valor > 0;
  return (
    <div className="p-5">
      <div className="flex items-center justify-between">
        <p className="text-sm font-medium text-mauve">{titulo}</p>
        {Icon ? (
          <Icon
            className={cn('h-4 w-4', enAlerta ? colorAlerta : 'text-mauve-soft')}
            aria-hidden="true"
          />
        ) : null}
      </div>
      <p
        className={cn(
          'mt-2 text-3xl font-semibold tabular-nums',
          enAlerta ? colorAlerta : 'text-ink',
        )}
      >
        {cargando ? '—' : valor}
      </p>
      <p className="mt-1 text-xs text-mauve">{detalle}</p>
    </div>
  );
}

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

      {/* Métricas: solo se colorean cuando hay algo que atender */}
      <section className="grid grid-cols-1 divide-y divide-hairline overflow-hidden rounded-xl border border-hairline bg-white shadow-xs sm:grid-cols-2 sm:divide-x sm:divide-y-0 lg:grid-cols-4">
        <Metrica
          titulo="Catálogo activo"
          valor={totalVendibles}
          cargando={catalogoQuery.isLoading}
          detalle="Productos listos para mostrador"
        />
        <Metrica
          titulo="Stock vendible bajo"
          valor={conStockBajo.length}
          cargando={catalogoQuery.isLoading}
          detalle="En o debajo de su mínimo configurado"
          Icon={AlertTriangle}
          colorAlerta="text-semaforo-preventiva"
        />
        <Metrica
          titulo="Lotes en urgencia"
          valor={conLoteUrgencia.length}
          cargando={catalogoQuery.isLoading}
          detalle={
            conLotePreventiva.length === 1
              ? '1 adicional en alerta preventiva'
              : `${conLotePreventiva.length} adicionales en alerta preventiva`
          }
          Icon={Flame}
          colorAlerta="text-semaforo-urgencia"
        />
        <Metrica
          titulo="Bloqueados en retiro"
          valor={conBloqueadoRetiro.length}
          cargando={catalogoQuery.isLoading}
          detalle="Excluidos automáticamente de venta"
          Icon={Ban}
          colorAlerta="text-semaforo-retiro"
        />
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
                <Link
                  key={prod.idProducto}
                  to={`/inventario/productos/${prod.idProducto}/lotes`}
                  className="group flex flex-wrap items-center justify-between gap-3 px-5 py-3.5 transition-colors hover:bg-cotton"
                >
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-medium text-ink group-hover:text-ruby">
                        {prod.nombre}
                      </span>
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
                  <div className="flex items-center gap-3">
                    <p className="text-sm font-semibold text-ink tabular-nums">
                      {formatearMoneda(
                        prod.loteSugerido?.precioNetoUnitario ?? prod.precioVentaSugerido,
                      )}
                    </p>
                    <ArrowRight className="h-4 w-4 text-mauve-soft transition-colors group-hover:text-ruby" />
                  </div>
                </Link>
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
            {ESTACIONES.map(({ to, titulo, detalle, Icon }) => (
              <Link
                key={to}
                to={to}
                className="group flex items-center gap-3 px-5 py-3.5 transition-colors hover:bg-cotton"
              >
                <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-silk text-ruby-dark">
                  <Icon className="h-4 w-4" strokeWidth={1.8} />
                </span>
                <div className="min-w-0 flex-1">
                  <p className="text-sm font-semibold text-ink group-hover:text-ruby">{titulo}</p>
                  <p className="text-xs text-mauve">{detalle}</p>
                </div>
                <ArrowRight className="h-4 w-4 shrink-0 text-mauve-soft transition-colors group-hover:text-ruby" />
              </Link>
            ))}
          </div>
        </div>
      </section>
    </div>
  );
}
