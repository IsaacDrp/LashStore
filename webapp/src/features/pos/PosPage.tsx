import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Barcode,
  Plus,
  Minus,
  Trash2,
  ShoppingBag,
  Search,
  Receipt,
  AlertCircle,
} from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { ConfiguracionContextualDrawer } from '@/components/shared/ConfiguracionContextualDrawer';
import { PageHeader } from '@/components/shared/PageHeader';
import { ProductoThumb } from '@/components/shared/ProductoThumb';
import { SemaforoBadge } from '@/components/shared/SemaforoBadge';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Input, NativeSelect } from '@/components/ui/Input';
import { useToast } from '@/components/ui/ToastProvider';
import { inventarioApi, inventarioKeys } from '@/features/inventario/api';
import { ventasApi } from '@/features/pos/api';
import {
  calcularCambioEstimado,
  estimarTotalesCarrito,
  METODOS_PAGO,
  requiereReferenciaPago,
  type ItemCarritoLocal,
} from '@/features/pos/pos-utils';
import { TicketVentaCard } from '@/features/pos/TicketVentaCard';
import { obtenerMensajeError } from '@/lib/api-client';
import { cn } from '@/lib/cn';
import { formatearMoneda } from '@/lib/formatters';
import type { ProductoCatalogoDto } from '@/types/inventario';
import type { CodigoMetodoPago, VentaResponseDto } from '@/types/ventas';

export function PosPage() {
  const { usuarioActivo, seleccionarUsuario } = useActiveUser();
  const { notify } = useToast();
  const queryClient = useQueryClient();

  const [tab, setTab] = React.useState<'venta' | 'folio'>('venta');
  const [busqueda, setBusqueda] = React.useState('');
  const [codigoBarrasInput, setCodigoBarrasInput] = React.useState('');
  const [carrito, setCarrito] = React.useState<ItemCarritoLocal[]>([]);

  // Campos de cobro
  const [metodoPago, setMetodoPago] = React.useState<CodigoMetodoPago>('EFECTIVO');
  const [clienteReferencia, setClienteReferencia] = React.useState('');
  const [referenciaPago, setReferenciaPago] = React.useState('');
  const [montoRecibidoInput, setMontoRecibidoInput] = React.useState('');
  const [ultimaVenta, setUltimaVenta] = React.useState<VentaResponseDto | null>(null);

  // Consulta por folio
  const [folioInput, setFolioInput] = React.useState('');
  const [ventaConsultada, setVentaConsultada] = React.useState<VentaResponseDto | null>(null);
  const [errorFolio, setErrorFolio] = React.useState<unknown>(null);

  const catalogoQuery = useQuery({
    queryKey: inventarioKeys.catalogo(),
    queryFn: () => inventarioApi.listarCatalogo(),
  });

  const agregarAlCarrito = (producto: ProductoCatalogoDto) => {
    if (producto.stockVendible <= 0) {
      notify({
        tone: 'error',
        titulo: 'Sin existencias vendibles',
        descripcion: `${producto.nombre} no tiene unidades vendibles disponibles.`,
      });
      return;
    }

    setCarrito((prev) => {
      const existente = prev.find((i) => i.producto.idProducto === producto.idProducto);
      if (existente) {
        if (existente.cantidad >= producto.stockVendible) {
          notify({
            tone: 'info',
            titulo: 'Stock máximo alcanzado',
            descripcion: `Solo hay ${producto.stockVendible} piezas vendibles de ${producto.nombre}.`,
          });
          return prev;
        }
        return prev.map((i) =>
          i.producto.idProducto === producto.idProducto
            ? { ...i, cantidad: i.cantidad + 1 }
            : i,
        );
      }
      return [...prev, { producto, cantidad: 1 }];
    });
  };

  const cambiarCantidad = (idProducto: number, delta: number) => {
    setCarrito((prev) =>
      prev
        .map((item) => {
          if (item.producto.idProducto !== idProducto) return item;
          const nueva = Math.min(item.producto.stockVendible, item.cantidad + delta);
          return { ...item, cantidad: nueva };
        })
        .filter((item) => item.cantidad > 0),
    );
  };

  const escanearMutation = useMutation({
    mutationFn: (codigo: string) => inventarioApi.buscarPorCodigoBarras(codigo),
    onSuccess: (prod) => {
      agregarAlCarrito(prod);
      setCodigoBarrasInput('');
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'Código de barras no encontrado',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const totales = React.useMemo(() => estimarTotalesCarrito(carrito), [carrito]);
  const montoRecibidoNumero =
    montoRecibidoInput.trim() === '' ? null : Number(montoRecibidoInput);
  const cambioEstimado = calcularCambioEstimado(totales.totalNeto, montoRecibidoNumero);
  const necesitaReferencia = requiereReferenciaPago(metodoPago);

  const cobrarMutation = useMutation({
    mutationFn: () =>
      ventasApi.liquidarVentaDirecta({
        idCajero: usuarioActivo.idUsuario,
        codigoMetodoPago: metodoPago,
        clienteReferencia: clienteReferencia.trim() || null,
        referenciaPago: necesitaReferencia ? referenciaPago.trim() || null : null,
        montoRecibido: metodoPago === 'EFECTIVO' ? montoRecibidoNumero : null,
        lineas: carrito.map((item) => ({
          idProducto: item.producto.idProducto,
          cantidad: item.cantidad,
        })),
      }),
    onSuccess: (venta) => {
      setUltimaVenta(venta);
      setCarrito([]);
      setClienteReferencia('');
      setReferenciaPago('');
      setMontoRecibidoInput('');
      void queryClient.invalidateQueries({ queryKey: inventarioKeys.all });
      notify({
        tone: 'success',
        titulo: `Venta ${venta.folio} liquidada`,
        descripcion: `Total cobrado: ${formatearMoneda(venta.total)}`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo completar el cobro',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const consultarFolioMutation = useMutation({
    mutationFn: (folio: string) => ventasApi.obtenerPorFolio(folio),
    onSuccess: (venta) => {
      setErrorFolio(null);
      setVentaConsultada(venta);
    },
    onError: (err) => {
      setVentaConsultada(null);
      setErrorFolio(err);
    },
  });

  const productosFiltrados = React.useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return (catalogoQuery.data ?? []).filter(
      (p) =>
        !q ||
        p.nombre.toLowerCase().includes(q) ||
        p.codigoBarras.toLowerCase().includes(q),
    );
  }, [catalogoQuery.data, busqueda]);

  const handleCobrar = (e: React.FormEvent) => {
    e.preventDefault();
    if (carrito.length === 0) return;
    if (necesitaReferencia && !referenciaPago.trim()) {
      notify({
        tone: 'error',
        titulo: 'Referencia bancaria obligatoria',
        descripcion: 'Captura el folio o número de autorización antes de cobrar.',
      });
      return;
    }
    if (
      metodoPago === 'EFECTIVO' &&
      montoRecibidoNumero !== null &&
      montoRecibidoNumero < totales.totalNeto
    ) {
      notify({
        tone: 'error',
        titulo: 'Monto recibido insuficiente',
        descripcion: `El total estimado es ${formatearMoneda(totales.totalNeto)}.`,
      });
      return;
    }
    cobrarMutation.mutate();
  };

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          eyebrow="Caja y Mostrador"
          titulo="Punto de Venta (POS)"
          descripcion="Venta directa con partición automática por lote (Split-Batch FEFO/FIFO) y consulta de tickets por folio."
          acciones={
            <ConfiguracionContextualDrawer
              codigoModulo="CAJA_POS"
              etiquetaModulo="Caja y POS"
              triggerLabel="Reglas de caja"
            />
          }
        />
      </div>

      {/* Aviso útil si el operador activo no tiene sesión de caja abierta semilla */}
      {!usuarioActivo.tieneCajaAbiertaSemilla ? (
        <div className="no-print flex flex-wrap items-center justify-between gap-3 rounded-xl border border-semaforo-preventiva/25 bg-semaforo-preventiva-bg px-4 py-3 text-sm text-ink">
          <div className="flex items-center gap-2">
            <AlertCircle className="h-4 w-4 shrink-0 text-semaforo-preventiva" />
            <span>
              Estás operando como <strong>{usuarioActivo.username}</strong>. En los datos semilla
              solo <strong>cajero1 (ID 4)</strong> tiene una sesión de caja abierta para cobrar.
            </span>
          </div>
          <Button size="sm" variant="secondary" onClick={() => seleccionarUsuario(4)}>
            Cambiar a cajero1 (ID 4)
          </Button>
        </div>
      ) : null}

      {/* Tabs Venta directa / Consulta por folio */}
      <div className="no-print inline-flex rounded-lg bg-hairline/70 p-1">
        <button
          type="button"
          onClick={() => setTab('venta')}
          className={cn(
            'inline-flex items-center gap-1.5 rounded-md px-3.5 py-1.5 text-sm font-medium transition-colors cursor-pointer',
            tab === 'venta' ? 'bg-white text-ink shadow-xs' : 'text-mauve hover:text-ink',
          )}
        >
          <ShoppingBag className="h-3.5 w-3.5" /> Venta Directa
        </button>
        <button
          type="button"
          onClick={() => setTab('folio')}
          className={cn(
            'inline-flex items-center gap-1.5 rounded-md px-3.5 py-1.5 text-sm font-medium transition-colors cursor-pointer',
            tab === 'folio' ? 'bg-white text-ink shadow-xs' : 'text-mauve hover:text-ink',
          )}
        >
          <Receipt className="h-3.5 w-3.5" /> Consultar Folio
        </button>
      </div>

      {tab === 'venta' ? (
        <div className="grid gap-6 lg:grid-cols-12">
          {/* Columna izquierda: Escáner + catálogo rápido */}
          <div className="no-print space-y-4 lg:col-span-7">
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (codigoBarrasInput.trim()) {
                  escanearMutation.mutate(codigoBarrasInput.trim());
                }
              }}
              className="flex gap-2"
            >
              <div className="relative flex-1">
                <Barcode className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-mauve" />
                <Input
                  value={codigoBarrasInput}
                  onChange={(e) => setCodigoBarrasInput(e.target.value)}
                  placeholder="Escanea o escribe código de barras y presiona Enter..."
                  className="pl-9"
                />
              </div>
              <Button type="submit" variant="secondary" disabled={escanearMutation.isPending}>
                Agregar
              </Button>
            </form>

            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-mauve" />
              <Input
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
                placeholder="Filtrar productos vendibles por nombre o código..."
                className="pl-9"
              />
            </div>

            {catalogoQuery.isError ? <ApiErrorAlert error={catalogoQuery.error} /> : null}

            <div className="divide-y divide-hairline overflow-hidden rounded-xl border border-hairline bg-white shadow-xs">
              {catalogoQuery.isLoading ? (
                <p className="p-6 text-sm text-mauve">Cargando catálogo vendible...</p>
              ) : productosFiltrados.length === 0 ? (
                <p className="p-6 text-sm text-mauve">No hay productos que coincidan.</p>
              ) : (
                productosFiltrados.map((prod) => {
                  const sinStock = prod.stockVendible <= 0;
                  const precio =
                    prod.loteSugerido?.precioNetoUnitario ?? prod.precioVentaSugerido;
                  return (
                    <div
                      key={prod.idProducto}
                      className="flex items-center justify-between gap-3 px-4 py-3 transition-colors hover:bg-cotton"
                    >
                      <div className="flex min-w-0 flex-1 items-center gap-3">
                        <ProductoThumb src={prod.imagenUrl} alt={prod.nombre} size="sm" />
                        <div className="min-w-0 flex-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <p className="font-medium text-ink">{prod.nombre}</p>
                            {prod.loteSugerido ? (
                              <SemaforoBadge
                                estado={prod.loteSugerido.codigoEstadoAlerta}
                                compacto
                              />
                            ) : null}
                          </div>
                          <p className="mt-0.5 text-xs text-mauve">
                            {prod.codigoBarras} · Stock vendible:{' '}
                            <strong className={sinStock ? 'text-semaforo-retiro' : 'text-ink'}>
                              {prod.stockVendible}
                            </strong>
                            {prod.loteSugerido ? ` · Lote ${prod.loteSugerido.codigoLote}` : ''}
                          </p>
                        </div>
                      </div>
                      <div className="flex items-center gap-3">
                        <div className="text-right tabular-nums">
                          <p className="text-sm font-semibold text-ink">
                            {formatearMoneda(precio)}
                          </p>
                          {prod.loteSugerido && prod.loteSugerido.descuentoUnitario > 0 ? (
                            <p className="text-xs text-mauve line-through">
                              {formatearMoneda(prod.loteSugerido.precioBrutoUnitario)}
                            </p>
                          ) : null}
                        </div>
                        <Button
                          size="sm"
                          variant="outline"
                          disabled={sinStock}
                          onClick={() => agregarAlCarrito(prod)}
                        >
                          <Plus className="h-3.5 w-3.5" /> Agregar
                        </Button>
                      </div>
                    </div>
                  );
                })
              )}
            </div>
          </div>

          {/* Columna derecha: Carrito y cobro */}
          <div className="no-print space-y-4 lg:col-span-5">
            <div className="rounded-xl border border-hairline bg-white shadow-xs p-5">
              <div className="flex items-center justify-between border-b border-hairline pb-3">
                <div>
                  <h2 className="font-editorial text-2xl font-semibold text-ink">
                    Carrito ({totales.totalPiezas})
                  </h2>
                </div>
                {carrito.length > 0 ? (
                  <Button size="sm" variant="ghost" onClick={() => setCarrito([])}>
                    <Trash2 className="h-3.5 w-3.5" /> Vaciar
                  </Button>
                ) : null}
              </div>

              {carrito.length === 0 ? (
                <p className="py-8 text-center text-sm text-mauve">
                  Agrega productos desde el catálogo o escanea un código de barras.
                </p>
              ) : (
                <div className="divide-y divide-hairline">
                  {carrito.map((item) => (
                    <div
                      key={item.producto.idProducto}
                      className="flex items-center justify-between gap-2 py-3"
                    >
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-sm font-medium text-ink">
                          {item.producto.nombre}
                        </p>
                        <p className="text-xs text-mauve">
                          Disp: {item.producto.stockVendible} ·{' '}
                          {formatearMoneda(
                            item.producto.loteSugerido?.precioNetoUnitario ??
                              item.producto.precioVentaSugerido,
                          )}
                        </p>
                      </div>
                      <div className="flex items-center gap-1.5">
                        <Button
                          size="icon"
                          variant="outline"
                          className="h-7 w-7"
                          onClick={() => cambiarCantidad(item.producto.idProducto, -1)}
                          aria-label={`Disminuir ${item.producto.nombre}`}
                        >
                          <Minus className="h-3 w-3" />
                        </Button>
                        <span className="w-7 text-center text-sm font-semibold tabular-nums">
                          {item.cantidad}
                        </span>
                        <Button
                          size="icon"
                          variant="outline"
                          className="h-7 w-7"
                          disabled={item.cantidad >= item.producto.stockVendible}
                          onClick={() => cambiarCantidad(item.producto.idProducto, 1)}
                          aria-label={`Aumentar ${item.producto.nombre}`}
                        >
                          <Plus className="h-3 w-3" />
                        </Button>
                      </div>
                    </div>
                  ))}
                </div>
              )}

              {/* Resumen de totales */}
              <div className="mt-3 space-y-1 border-t border-hairline pt-3 text-sm tabular-nums">
                <div className="flex justify-between text-xs text-mauve">
                  <span>Subtotal bruto</span>
                  <span>{formatearMoneda(totales.subtotalBruto)}</span>
                </div>
                {totales.descuentoTotal > 0 ? (
                  <div className="flex justify-between text-xs text-semaforo-urgencia">
                    <span>Descuento estimado (urgencia)</span>
                    <span>-{formatearMoneda(totales.descuentoTotal)}</span>
                  </div>
                ) : null}
                <div className="flex justify-between pt-1 text-lg font-bold text-ink">
                  <span>Total estimado</span>
                  <span>{formatearMoneda(totales.totalNeto)}</span>
                </div>
              </div>

              {/* Formulario de liquidación */}
              <form onSubmit={handleCobrar} className="mt-4 space-y-3 border-t border-hairline pt-4">
                <div>
                  <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="pos-metodo">
                    Método de pago
                  </label>
                  <NativeSelect
                    id="pos-metodo"
                    value={metodoPago}
                    onChange={(e) => setMetodoPago(e.target.value as CodigoMetodoPago)}
                  >
                    {METODOS_PAGO.map((m) => (
                      <option key={m.codigo} value={m.codigo}>
                        {m.nombre}
                      </option>
                    ))}
                  </NativeSelect>
                </div>

                {metodoPago === 'EFECTIVO' ? (
                  <div>
                    <label
                      className="mb-1 block text-xs font-semibold text-ink"
                      htmlFor="pos-recibido"
                    >
                      Monto recibido (MXN)
                    </label>
                    <Input
                      id="pos-recibido"
                      type="number"
                      step="0.01"
                      min="0"
                      value={montoRecibidoInput}
                      onChange={(e) => setMontoRecibidoInput(e.target.value)}
                      placeholder={totales.totalNeto.toFixed(2)}
                    />
                    {montoRecibidoNumero !== null && totales.totalNeto > 0 ? (
                      <p
                        className={cn(
                          'mt-1 text-xs font-semibold tabular-nums',
                          cambioEstimado >= 0
                            ? 'text-semaforo-normal'
                            : 'text-semaforo-retiro',
                        )}
                      >
                        {cambioEstimado >= 0
                          ? `Cambio estimado: ${formatearMoneda(cambioEstimado)}`
                          : `Faltan ${formatearMoneda(Math.abs(cambioEstimado))}`}
                      </p>
                    ) : null}
                  </div>
                ) : (
                  <div>
                    <label
                      className="mb-1 block text-xs font-semibold text-ink"
                      htmlFor="pos-ref-pago"
                    >
                      Referencia bancaria / autorización *
                    </label>
                    <Input
                      id="pos-ref-pago"
                      value={referenciaPago}
                      onChange={(e) => setReferenciaPago(e.target.value)}
                      placeholder="Ej. SPEI-982341 o Auth 4412"
                      maxLength={100}
                    />
                  </div>
                )}

                <div>
                  <label
                    className="mb-1 block text-xs font-semibold text-ink"
                    htmlFor="pos-cliente"
                  >
                    Referencia de cliente (opcional)
                  </label>
                  <Input
                    id="pos-cliente"
                    value={clienteReferencia}
                    onChange={(e) => setClienteReferencia(e.target.value)}
                    placeholder="Ej. Mostrador - Valeria Studio"
                    maxLength={100}
                  />
                </div>

                {cobrarMutation.isError ? <ApiErrorAlert error={cobrarMutation.error} /> : null}

                <Button
                  type="submit"
                  size="lg"
                  className="w-full"
                  disabled={carrito.length === 0 || cobrarMutation.isPending}
                >
                  {cobrarMutation.isPending
                    ? 'Procesando cobro...'
                    : `Cobrar ${formatearMoneda(totales.totalNeto)}`}
                </Button>
              </form>
            </div>
          </div>

          {/* Ticket recién generado */}
          {ultimaVenta ? (
            <div className="lg:col-span-12">
              <TicketVentaCard venta={ultimaVenta} />
            </div>
          ) : null}
        </div>
      ) : (
        /* Consulta de venta por folio */
        <div className="space-y-5">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (folioInput.trim()) {
                consultarFolioMutation.mutate(folioInput.trim());
              }
            }}
            className="no-print flex max-w-lg gap-2"
          >
            <Input
              value={folioInput}
              onChange={(e) => setFolioInput(e.target.value)}
              placeholder="Ingresa el folio de venta (ej. VTA-SEED-001)"
            />
            <Button type="submit" disabled={consultarFolioMutation.isPending}>
              {consultarFolioMutation.isPending ? 'Buscando...' : 'Buscar'}
            </Button>
          </form>

          {errorFolio ? <ApiErrorAlert error={errorFolio} /> : null}

          {ventaConsultada ? (
            <TicketVentaCard venta={ventaConsultada} />
          ) : (
            <div className="no-print flex items-center gap-2 text-xs text-mauve">
              <Badge variant="mauve">Tip</Badge>
              <span>
                Puedes probar con el folio semilla <code>VTA-SEED-001</code>.
              </span>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
