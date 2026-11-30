import * as React from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { ArrowLeft, Plus, Percent, Layers, Camera, Trash2 } from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { ConfiguracionContextualDrawer } from '@/components/shared/ConfiguracionContextualDrawer';
import { EmptyState } from '@/components/shared/EmptyState';
import { PageHeader } from '@/components/shared/PageHeader';
import { ProductoThumb } from '@/components/shared/ProductoThumb';
import { SemaforoBadge } from '@/components/shared/SemaforoBadge';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Dialog, DialogContent } from '@/components/ui/Dialog';
import { Input, NativeSelect } from '@/components/ui/Input';
import { Switch } from '@/components/ui/Switch';
import { useToast } from '@/components/ui/ToastProvider';
import { inventarioApi, inventarioKeys } from '@/features/inventario/api';
import {
  crearRecepcionLoteSchema,
  descuentoUrgenciaSchema,
  type DescuentoUrgenciaFormValues,
} from '@/features/inventario/schemas';
import { esApiError, obtenerMensajeError } from '@/lib/api-client';
import { formatearFecha, formatearFechaHora, formatearMoneda, formatearPorcentaje } from '@/lib/formatters';
import type { CodigoEstadoAlerta, LoteAdministracionResponseDto } from '@/types/inventario';

interface RecepcionFormValues {
  codigoLote: string;
  fechaVencimiento?: string;
  stockInicial: number;
  costoCompraUnitario: number;
}

export function ProductoLotesPage() {
  const { id } = useParams();
  const idProducto = Number(id);
  const { usuarioActivo } = useActiveUser();
  const { notify } = useToast();
  const queryClient = useQueryClient();

  const [estadoAlerta, setEstadoAlerta] = React.useState<CodigoEstadoAlerta | ''>('');
  const [incluirAgotados, setIncluirAgotados] = React.useState(true);
  const [soloActivos, setSoloActivos] = React.useState(true);
  const [modalRecepcion, setModalRecepcion] = React.useState(false);
  const [loteDescuento, setLoteDescuento] = React.useState<LoteAdministracionResponseDto | null>(
    null,
  );

  const productoQuery = useQuery({
    queryKey: inventarioKeys.detalle(idProducto),
    queryFn: () => inventarioApi.obtenerDetalle(idProducto),
    enabled: Number.isFinite(idProducto) && idProducto > 0,
  });

  const catalogoQuery = useQuery({
    queryKey: inventarioKeys.catalogoPorId(idProducto),
    queryFn: () => inventarioApi.obtenerCatalogoPorId(idProducto),
    enabled: Number.isFinite(idProducto) && idProducto > 0,
  });

  const lotesQuery = useQuery({
    queryKey: inventarioKeys.lotes(idProducto, { estadoAlerta, incluirAgotados, soloActivos }),
    queryFn: () =>
      inventarioApi.listarLotes(idProducto, { estadoAlerta, incluirAgotados, soloActivos }),
    enabled: Number.isFinite(idProducto) && idProducto > 0,
  });

  const esPerecedero = productoQuery.data?.esPerecedero ?? true;

  const recepcionSchema = React.useMemo(
    () => crearRecepcionLoteSchema(esPerecedero),
    [esPerecedero],
  );

  const recepcionForm = useForm<RecepcionFormValues>({
    resolver: zodResolver(recepcionSchema),
    defaultValues: {
      codigoLote: '',
      fechaVencimiento: '',
      stockInicial: 1,
      costoCompraUnitario: productoQuery.data?.precioCompraUltimo ?? 0,
    },
  });

  const descuentoForm = useForm<DescuentoUrgenciaFormValues>({
    resolver: zodResolver(descuentoUrgenciaSchema),
    defaultValues: { porcentajeDescuento: 15 },
  });

  const abrirRecepcion = () => {
    recepcionForm.reset({
      codigoLote: '',
      fechaVencimiento: '',
      stockInicial: 10,
      costoCompraUnitario: productoQuery.data?.precioCompraUltimo ?? 0,
    });
    setModalRecepcion(true);
  };

  const abrirDescuento = (lote: LoteAdministracionResponseDto) => {
    setLoteDescuento(lote);
    descuentoForm.reset({
      porcentajeDescuento: lote.porcentajeDescuentoUrgencia || 15,
    });
  };

  const recibirMutation = useMutation({
    mutationFn: (values: RecepcionFormValues) =>
      inventarioApi.recibirLote(idProducto, {
        codigoLote: values.codigoLote.trim(),
        fechaVencimiento: esPerecedero ? values.fechaVencimiento || null : null,
        stockInicial: values.stockInicial,
        costoCompraUnitario: values.costoCompraUnitario,
        idUsuario: usuarioActivo.idUsuario,
      }),
    onSuccess: (lote) => {
      void queryClient.invalidateQueries({ queryKey: inventarioKeys.all });
      setModalRecepcion(false);
      notify({
        tone: 'success',
        titulo: `Lote ${lote.codigoLote} recibido`,
        descripcion: `Estado asignado: ${lote.codigoEstadoAlerta} · +${lote.stockInicial} piezas`,
      });
    },
    onError: (err) => {
      if (esApiError(err)) {
        for (const [campo, mensaje] of Object.entries(err.erroresCampo)) {
          if (campo in recepcionForm.getValues()) {
            recepcionForm.setError(campo as keyof RecepcionFormValues, { message: mensaje });
          }
        }
      }
      notify({
        tone: 'error',
        titulo: 'No se pudo registrar el lote',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const descuentoMutation = useMutation({
    mutationFn: ({ idLote, porcentaje }: { idLote: number; porcentaje: number }) =>
      inventarioApi.configurarDescuentoUrgencia(idLote, {
        porcentajeDescuento: porcentaje,
        idUsuario: usuarioActivo.idUsuario,
      }),
    onSuccess: (lote) => {
      void queryClient.invalidateQueries({ queryKey: inventarioKeys.all });
      setLoteDescuento(null);
      notify({
        tone: 'success',
        titulo: 'Descuento de urgencia aplicado',
        descripcion: `Lote ${lote.codigoLote}: ${formatearPorcentaje(lote.porcentajeDescuentoUrgencia)}`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo aplicar el descuento',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const subirImagenMutation = useMutation({
    mutationFn: (archivo: File) =>
      inventarioApi.actualizarImagenProducto(idProducto, archivo, usuarioActivo.idUsuario),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: inventarioKeys.all });
      notify({
        tone: 'success',
        titulo: 'Fotografía actualizada',
        descripcion: 'La imagen del producto se guardó en Garage y se sirve vía imgproxy.',
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo actualizar la fotografía',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const eliminarImagenMutation = useMutation({
    mutationFn: () =>
      inventarioApi.eliminarImagenProducto(idProducto, usuarioActivo.idUsuario),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: inventarioKeys.all });
      notify({
        tone: 'info',
        titulo: 'Fotografía eliminada',
        descripcion: 'El producto volvió a mostrarse sin imagen.',
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo quitar la fotografía',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const handleSeleccionFoto = (file: File | null) => {
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      notify({
        tone: 'error',
        titulo: 'Archivo no válido',
        descripcion: 'Solo se permiten imágenes JPG, PNG o WebP.',
      });
      return;
    }
    if (file.size > 10 * 1024 * 1024) {
      notify({
        tone: 'error',
        titulo: 'Imagen demasiado grande',
        descripcion: 'El tamaño máximo permitido es 10 MB.',
      });
      return;
    }
    subirImagenMutation.mutate(file);
  };

  const producto = productoQuery.data;
  const catalogo = catalogoQuery.data;

  return (
    <div className="space-y-6">
      <div>
        <Link
          to="/inventario/productos"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-mauve hover:text-ruby"
        >
          <ArrowLeft className="h-3.5 w-3.5" /> Volver a Inventario
        </Link>
      </div>

      <PageHeader
        eyebrow={
          producto
            ? `${producto.nombreCategoria} · ${producto.nombreMarca} · ${producto.codigoBarras}`
            : 'Gestión de Lotes'
        }
        titulo={producto?.nombre ?? 'Cargando producto...'}
        descripcion={
          producto
            ? producto.esPerecedero
              ? 'Producto perecedero con rotación inteligente por frescura (FEFO) y semáforo en 4 estados.'
              : 'Herramienta no perecedera con rotación por antigüedad de ingreso (FIFO).'
            : undefined
        }
        acciones={
          <>
            <ConfiguracionContextualDrawer
              codigoModulo="INVENTARIO"
              etiquetaModulo="Inventario"
              triggerLabel="Umbrales globales"
            />
            <Button onClick={abrirRecepcion} disabled={!producto}>
              <Plus className="h-4 w-4" /> Recibir lote
            </Button>
          </>
        }
      />

      {productoQuery.isError ? <ApiErrorAlert error={productoQuery.error} /> : null}

      {producto ? (
        <section className="flex flex-col gap-4 rounded-xl border border-hairline bg-white/75 p-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-4">
            <ProductoThumb src={producto.imagenUrl} alt={producto.nombre} size="lg" />
            <div>
              <p className="eyebrow">Fotografía del Producto</p>
              <p className="mt-0.5 text-sm font-medium text-ink">
                {producto.imagenUrl
                  ? 'Imagen activa optimizada en WebP (Garage + imgproxy)'
                  : 'Sin fotografía asignada'}
              </p>
              <div className="mt-2.5 flex flex-wrap items-center gap-2">
                <label className="inline-flex h-8 cursor-pointer items-center gap-1.5 rounded-lg border border-hairline bg-white/85 px-3 text-xs font-medium text-ink transition-colors hover:bg-silk/70">
                  <Camera className="h-3.5 w-3.5 text-mauve" />
                  <span>
                    {subirImagenMutation.isPending
                      ? 'Subiendo...'
                      : producto.imagenUrl
                        ? 'Cambiar foto'
                        : 'Subir foto'}
                  </span>
                  <input
                    type="file"
                    accept="image/*"
                    capture="environment"
                    className="sr-only"
                    disabled={subirImagenMutation.isPending}
                    onChange={(e) => {
                      handleSeleccionFoto(e.target.files?.[0] ?? null);
                      e.target.value = '';
                    }}
                  />
                </label>
                {producto.imagenUrl ? (
                  <Button
                    size="sm"
                    variant="ghost"
                    className="text-semaforo-retiro hover:text-semaforo-retiro"
                    disabled={eliminarImagenMutation.isPending}
                    onClick={() => eliminarImagenMutation.mutate()}
                  >
                    <Trash2 className="h-3.5 w-3.5" /> Quitar
                  </Button>
                ) : null}
              </div>
            </div>
          </div>
        </section>
      ) : null}

      {producto ? (
        <section className="grid grid-cols-2 divide-x divide-hairline overflow-hidden rounded-xl border border-hairline bg-white shadow-xs sm:grid-cols-4">
          <div className="p-4">
            <p className="text-sm font-medium text-mauve">Stock Vendible</p>
            <p className="mt-1 text-2xl font-semibold text-ink tabular-nums">
              {catalogo?.stockVendible ?? '—'}
            </p>
            <p className="text-xs text-mauve">Mínimo: {producto.stockMinimo}</p>
          </div>
          <div className="p-4">
            <p className="text-sm font-medium text-mauve">Stock Físico Total</p>
            <p className="mt-1 text-2xl font-semibold text-ink tabular-nums">
              {producto.stockTotal}
            </p>
            <p className="text-xs text-mauve">
              Retiro: {catalogo?.stockBloqueadoRetiro ?? 0}
            </p>
          </div>
          <div className="p-4">
            <p className="text-sm font-medium text-mauve">Precio Sugerido</p>
            <p className="mt-1 text-2xl font-semibold text-ink tabular-nums">
              {formatearMoneda(producto.precioVentaSugerido)}
            </p>
            <p className="text-xs text-mauve">
              Último costo: {formatearMoneda(producto.precioCompraUltimo)}
            </p>
          </div>
          <div className="p-4">
            <p className="text-sm font-medium text-mauve">Umbrales propios</p>
            <p className="mt-1 text-sm font-semibold text-ink">
              {producto.esPerecedero
                ? `Prev: ${producto.diasAlertaPreventiva ?? 'Global'} d · Urg: ${producto.diasAdvertenciaUrgencia ?? 'Global'} d`
                : 'No aplica (FIFO)'}
            </p>
            <Badge variant={producto.esPerecedero ? 'mauve' : 'neutral'} className="mt-1.5">
              {producto.esPerecedero ? 'FEFO' : 'FIFO'}
            </Badge>
          </div>
        </section>
      ) : null}

      {/* Filtros de lotes */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-3">
          <NativeSelect
            aria-label="Filtrar por estado de semáforo"
            value={estadoAlerta}
            onChange={(e) => setEstadoAlerta(e.target.value as CodigoEstadoAlerta | '')}
            className="w-52"
          >
            <option value="">Todos los estados</option>
            <option value="NORMAL">Óptima (NORMAL)</option>
            <option value="PREVENTIVA">Preventiva</option>
            <option value="URGENCIA">Urgencia</option>
            <option value="RETIRO">Retiro / Caducado</option>
          </NativeSelect>

          <label className="flex items-center gap-2 text-xs font-medium text-ink cursor-pointer">
            <Switch checked={incluirAgotados} onCheckedChange={setIncluirAgotados} />
            <span>Incluir agotados</span>
          </label>

          <label className="flex items-center gap-2 text-xs font-medium text-ink cursor-pointer">
            <Switch checked={soloActivos} onCheckedChange={setSoloActivos} />
            <span>Solo activos</span>
          </label>
        </div>
      </div>

      {lotesQuery.isError ? <ApiErrorAlert error={lotesQuery.error} /> : null}

      {lotesQuery.isLoading ? (
        <p className="py-10 text-sm text-mauve">Cargando lotes del producto...</p>
      ) : (lotesQuery.data ?? []).length === 0 ? (
        <EmptyState
          icono={<Layers className="h-8 w-8" />}
          titulo="Sin lotes con los filtros actuales"
          descripcion="Recibe un nuevo lote de mercancía o ajusta los filtros de estado."
          accion={<Button onClick={abrirRecepcion}>Recibir primer lote</Button>}
        />
      ) : (
        <div className="overflow-x-auto rounded-xl border border-hairline bg-white shadow-xs">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-hairline bg-cotton text-xs font-medium text-mauve">
                <th className="px-4 py-3 font-semibold">Código Lote</th>
                <th className="px-4 py-3 font-semibold">Semáforo</th>
                <th className="px-4 py-3 font-semibold">Vencimiento</th>
                <th className="px-4 py-3 text-right font-semibold">Stock</th>
                <th className="px-4 py-3 text-right font-semibold">Costo Unit.</th>
                <th className="px-4 py-3 text-right font-semibold">Desc. Urgencia</th>
                <th className="px-4 py-3 text-right font-semibold">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-hairline">
              {(lotesQuery.data ?? []).map((lote) => {
                const esUrgencia = lote.codigoEstadoAlerta === 'URGENCIA';
                return (
                  <tr key={lote.idLoteProducto} className="transition-colors hover:bg-cotton">
                    <td className="px-4 py-3">
                      <code className="font-semibold text-ink">{lote.codigoLote}</code>
                      <p className="text-xs text-mauve">
                        Ingreso: {formatearFechaHora(lote.fechaIngreso)}
                      </p>
                    </td>
                    <td className="px-4 py-3">
                      <SemaforoBadge estado={lote.codigoEstadoAlerta} />
                    </td>
                    <td className="px-4 py-3 text-xs">
                      <p className="font-medium text-ink">
                        {lote.fechaVencimiento ? formatearFecha(lote.fechaVencimiento) : 'No aplica'}
                      </p>
                      {lote.diasRestantes !== null ? (
                        <p className="text-mauve">
                          {lote.diasRestantes <= 0
                            ? `Vencido (${lote.diasRestantes} d)`
                            : `${lote.diasRestantes} días restantes`}
                        </p>
                      ) : null}
                    </td>
                    <td className="px-4 py-3 text-right tabular-nums">
                      <span className="font-semibold text-ink">{lote.stockActual}</span>
                      <span className="text-xs text-mauve"> / {lote.stockInicial}</span>
                    </td>
                    <td className="px-4 py-3 text-right tabular-nums text-ink">
                      {formatearMoneda(lote.costoCompraUnitario)}
                    </td>
                    <td className="px-4 py-3 text-right tabular-nums">
                      {lote.porcentajeDescuentoUrgencia > 0 ? (
                        <div>
                          <Badge variant="urgency">
                            {formatearPorcentaje(lote.porcentajeDescuentoUrgencia)}
                          </Badge>
                          {lote.idUsuarioAutorizaDescuento ? (
                            <p className="mt-0.5 text-xs text-mauve">
                              Autorizó ID {lote.idUsuarioAutorizaDescuento}
                            </p>
                          ) : null}
                        </div>
                      ) : (
                        <span className="text-xs text-mauve">0%</span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <Button
                        size="sm"
                        variant={esUrgencia ? 'secondary' : 'ghost'}
                        disabled={!esUrgencia}
                        onClick={() => abrirDescuento(lote)}
                        title={
                          esUrgencia
                            ? 'Asignar o editar descuento de liquidación por urgencia'
                            : 'El descuento solo puede configurarse en lotes en estado URGENCIA'
                        }
                      >
                        <Percent className="h-3.5 w-3.5" />
                        <span>Descuento</span>
                      </Button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {/* Modal Recepción Directa de Lote */}
      <Dialog open={modalRecepcion} onOpenChange={setModalRecepcion}>
        <DialogContent
          title="Recibir lote de mercancía"
          description={`Producto: ${producto?.nombre ?? ''}. Registrado por ${usuarioActivo.username}.`}
        >
          <form
            onSubmit={recepcionForm.handleSubmit((values) => recibirMutation.mutate(values))}
            className="space-y-4"
            noValidate
          >
            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="lote-codigo">
                Código de lote *
              </label>
              <Input
                id="lote-codigo"
                {...recepcionForm.register('codigoLote')}
                placeholder="Ej. LOT-2026-11A"
              />
              {recepcionForm.formState.errors.codigoLote ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {recepcionForm.formState.errors.codigoLote.message}
                </p>
              ) : null}
            </div>

            {esPerecedero ? (
              <div>
                <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="lote-vence">
                  Fecha de vencimiento *
                </label>
                <Input
                  id="lote-vence"
                  type="date"
                  {...recepcionForm.register('fechaVencimiento')}
                />
                {recepcionForm.formState.errors.fechaVencimiento ? (
                  <p className="mt-1 text-xs text-semaforo-retiro">
                    {recepcionForm.formState.errors.fechaVencimiento.message}
                  </p>
                ) : null}
              </div>
            ) : (
              <div className="rounded-lg border border-hairline bg-silk/35 px-3 py-2 text-xs text-mauve">
                Producto no perecedero: no requiere fecha de vencimiento (se enviará <code>null</code>).
              </div>
            )}

            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="lote-stock">
                  Stock inicial *
                </label>
                <Input
                  id="lote-stock"
                  type="number"
                  min="1"
                  step="1"
                  {...recepcionForm.register('stockInicial')}
                />
                {recepcionForm.formState.errors.stockInicial ? (
                  <p className="mt-1 text-xs text-semaforo-retiro">
                    {recepcionForm.formState.errors.stockInicial.message}
                  </p>
                ) : null}
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="lote-costo">
                  Costo unitario (MXN) *
                </label>
                <Input
                  id="lote-costo"
                  type="number"
                  min="0"
                  step="0.01"
                  {...recepcionForm.register('costoCompraUnitario')}
                />
                {recepcionForm.formState.errors.costoCompraUnitario ? (
                  <p className="mt-1 text-xs text-semaforo-retiro">
                    {recepcionForm.formState.errors.costoCompraUnitario.message}
                  </p>
                ) : null}
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" onClick={() => setModalRecepcion(false)}>
                Cancelar
              </Button>
              <Button type="submit" disabled={recibirMutation.isPending}>
                {recibirMutation.isPending ? 'Registrando...' : 'Registrar lote'}
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>

      {/* Modal Descuento de Urgencia */}
      <Dialog
        open={Boolean(loteDescuento)}
        onOpenChange={(open) => !open && setLoteDescuento(null)}
      >
        <DialogContent
          title={`Descuento de urgencia · ${loteDescuento?.codigoLote ?? ''}`}
          description={`Autorizado por ${usuarioActivo.username} (${usuarioActivo.rol}). Rango permitido: 0.00% a 90.00%.`}
          className="max-w-md"
        >
          <form
            onSubmit={descuentoForm.handleSubmit(
              (values) =>
                loteDescuento &&
                descuentoMutation.mutate({
                  idLote: loteDescuento.idLoteProducto,
                  porcentaje: values.porcentajeDescuento,
                }),
            )}
            className="space-y-4"
            noValidate
          >
            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="desc-pct">
                Porcentaje de descuento (%) *
              </label>
              <Input
                id="desc-pct"
                type="number"
                step="0.01"
                min="0"
                max="90"
                {...descuentoForm.register('porcentajeDescuento')}
              />
              {descuentoForm.formState.errors.porcentajeDescuento ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {descuentoForm.formState.errors.porcentajeDescuento.message}
                </p>
              ) : null}
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" onClick={() => setLoteDescuento(null)}>
                Cancelar
              </Button>
              <Button type="submit" disabled={descuentoMutation.isPending}>
                {descuentoMutation.isPending ? 'Aplicando...' : 'Aplicar descuento'}
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  );
}
