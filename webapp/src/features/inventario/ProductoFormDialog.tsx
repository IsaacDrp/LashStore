import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Camera } from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ProductoThumb } from '@/components/shared/ProductoThumb';
import { Button } from '@/components/ui/Button';
import { Dialog, DialogContent } from '@/components/ui/Dialog';
import { Input, NativeSelect, Textarea } from '@/components/ui/Input';
import { Switch } from '@/components/ui/Switch';
import { useToast } from '@/components/ui/ToastProvider';
import { catalogosKeys, categoriasApi, marcasApi } from '@/features/catalogos/api';
import { inventarioApi, inventarioKeys } from '@/features/inventario/api';
import {
  parseOptionalInt,
  productoFormSchema,
  type ProductoFormValues,
} from '@/features/inventario/schemas';
import { esApiError, obtenerMensajeError } from '@/lib/api-client';
import type { ProductoResponseDto } from '@/types/inventario';

interface ProductoFormDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  producto: ProductoResponseDto | null;
}

export function ProductoFormDialog({
  open,
  onOpenChange,
  producto,
}: ProductoFormDialogProps) {
  const { usuarioActivo } = useActiveUser();
  const { notify } = useToast();
  const queryClient = useQueryClient();

  const [archivoImagen, setArchivoImagen] = React.useState<File | null>(null);
  const [previewImagen, setPreviewImagen] = React.useState<string | null>(null);

  React.useEffect(() => {
    return () => {
      if (previewImagen) URL.revokeObjectURL(previewImagen);
    };
  }, [previewImagen]);

  const categoriasQuery = useQuery({
    queryKey: catalogosKeys.categorias(true),
    queryFn: () => categoriasApi.listar(true),
    enabled: open,
  });

  const marcasQuery = useQuery({
    queryKey: catalogosKeys.marcas(true),
    queryFn: () => marcasApi.listar(true),
    enabled: open,
  });

  const form = useForm<ProductoFormValues>({
    resolver: zodResolver(productoFormSchema),
    defaultValues: {
      codigoBarras: '',
      nombre: '',
      descripcion: '',
      precioCompraUltimo: 0,
      precioVentaSugerido: 0,
      stockMinimo: '0',
      esPerecedero: true,
      diasAlertaPreventiva: '',
      diasAdvertenciaUrgencia: '',
      idCategoria: 0,
      idMarca: 0,
    },
  });

  React.useEffect(() => {
    if (!open) return;
    setArchivoImagen(null);
    setPreviewImagen((prev) => {
      if (prev) URL.revokeObjectURL(prev);
      return null;
    });
    if (producto) {
      form.reset({
        codigoBarras: producto.codigoBarras,
        nombre: producto.nombre,
        descripcion: producto.descripcion ?? '',
        precioCompraUltimo: producto.precioCompraUltimo,
        precioVentaSugerido: producto.precioVentaSugerido,
        stockMinimo: producto.stockMinimo !== null ? String(producto.stockMinimo) : '0',
        esPerecedero: producto.esPerecedero,
        diasAlertaPreventiva:
          producto.diasAlertaPreventiva !== null ? String(producto.diasAlertaPreventiva) : '',
        diasAdvertenciaUrgencia:
          producto.diasAdvertenciaUrgencia !== null ? String(producto.diasAdvertenciaUrgencia) : '',
        idCategoria: producto.idCategoria,
        idMarca: producto.idMarca,
      });
    } else {
      form.reset({
        codigoBarras: '',
        nombre: '',
        descripcion: '',
        precioCompraUltimo: 0,
        precioVentaSugerido: 0,
        stockMinimo: '5',
        esPerecedero: true,
        diasAlertaPreventiva: '',
        diasAdvertenciaUrgencia: '',
        idCategoria: categoriasQuery.data?.[0]?.idCategoria ?? 0,
        idMarca: marcasQuery.data?.[0]?.idMarca ?? 0,
      });
    }
  }, [open, producto, form, categoriasQuery.data, marcasQuery.data]);

  const esPerecedero = form.watch('esPerecedero');

  const mutation = useMutation({
    mutationFn: async (values: ProductoFormValues) => {
      const payload = {
        codigoBarras: values.codigoBarras.trim(),
        nombre: values.nombre.trim(),
        descripcion: values.descripcion?.trim() || null,
        precioCompraUltimo: values.precioCompraUltimo,
        precioVentaSugerido: values.precioVentaSugerido,
        stockMinimo: parseOptionalInt(values.stockMinimo),
        esPerecedero: values.esPerecedero,
        diasAlertaPreventiva: values.esPerecedero
          ? parseOptionalInt(values.diasAlertaPreventiva)
          : 0,
        diasAdvertenciaUrgencia: values.esPerecedero
          ? parseOptionalInt(values.diasAdvertenciaUrgencia)
          : 0,
        idCategoria: values.idCategoria,
        idMarca: values.idMarca,
        idUsuario: usuarioActivo.idUsuario,
      };
      const guardado = producto
        ? await inventarioApi.actualizarProducto(producto.idProducto, payload)
        : await inventarioApi.crearProducto(payload);

      if (archivoImagen) {
        return inventarioApi.actualizarImagenProducto(
          guardado.idProducto,
          archivoImagen,
          usuarioActivo.idUsuario,
        );
      }
      return guardado;
    },
    onSuccess: (guardado) => {
      void queryClient.invalidateQueries({ queryKey: inventarioKeys.all });
      onOpenChange(false);
      notify({
        tone: 'success',
        titulo: producto ? 'Producto actualizado' : 'Producto registrado',
        descripcion: guardado.nombre,
      });
    },
    onError: (err) => {
      if (esApiError(err)) {
        for (const [campo, mensaje] of Object.entries(err.erroresCampo)) {
          if (campo in form.getValues()) {
            form.setError(campo as keyof ProductoFormValues, { message: mensaje });
          }
        }
      }
      notify({
        tone: 'error',
        titulo: 'No se pudo guardar el producto',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent
        title={producto ? 'Editar producto' : 'Nuevo producto'}
        description={`Registrado por ${usuarioActivo.username}. Los umbrales vacíos heredan la configuración global del módulo INVENTARIO.`}
        className="max-w-2xl"
      >
        <form
          onSubmit={form.handleSubmit((values) => mutation.mutate(values))}
          className="space-y-4"
          noValidate
        >
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-codigo">
                Código de barras *
              </label>
              <Input
                id="prod-codigo"
                {...form.register('codigoBarras')}
                placeholder="Ej. 7501234567890"
              />
              {form.formState.errors.codigoBarras ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.codigoBarras.message}
                </p>
              ) : null}
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-nombre">
                Nombre del producto *
              </label>
              <Input
                id="prod-nombre"
                {...form.register('nombre')}
                placeholder="Ej. Adhesivo Lash Master Gold 5ml"
              />
              {form.formState.errors.nombre ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.nombre.message}
                </p>
              ) : null}
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-desc">
              Descripción
            </label>
            <Textarea
              id="prod-desc"
              {...form.register('descripcion')}
              placeholder="Características técnicas, presentación o recomendaciones"
            />
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-cat">
                Categoría *
              </label>
              <NativeSelect id="prod-cat" {...form.register('idCategoria')}>
                <option value={0}>Selecciona una categoría</option>
                {(categoriasQuery.data ?? []).map((c) => (
                  <option key={c.idCategoria} value={c.idCategoria}>
                    {c.nombre}
                  </option>
                ))}
              </NativeSelect>
              {form.formState.errors.idCategoria ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.idCategoria.message}
                </p>
              ) : null}
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-marca">
                Marca *
              </label>
              <NativeSelect id="prod-marca" {...form.register('idMarca')}>
                <option value={0}>Selecciona una marca</option>
                {(marcasQuery.data ?? []).map((m) => (
                  <option key={m.idMarca} value={m.idMarca}>
                    {m.nombre}
                  </option>
                ))}
              </NativeSelect>
              {form.formState.errors.idMarca ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.idMarca.message}
                </p>
              ) : null}
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-3">
            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-compra">
                Último costo (MXN) *
              </label>
              <Input
                id="prod-compra"
                type="number"
                step="0.01"
                min="0"
                {...form.register('precioCompraUltimo')}
              />
              {form.formState.errors.precioCompraUltimo ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.precioCompraUltimo.message}
                </p>
              ) : null}
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-venta">
                Precio venta (MXN) *
              </label>
              <Input
                id="prod-venta"
                type="number"
                step="0.01"
                min="0"
                {...form.register('precioVentaSugerido')}
              />
              {form.formState.errors.precioVentaSugerido ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.precioVentaSugerido.message}
                </p>
              ) : null}
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-minimo">
                Stock mínimo
              </label>
              <Input
                id="prod-minimo"
                type="number"
                step="1"
                min="0"
                {...form.register('stockMinimo')}
              />
            </div>
          </div>

          <div className="rounded-xl border border-hairline bg-silk/35 p-4">
            <div className="flex items-center justify-between gap-3">
              <div>
                <p className="text-sm font-semibold text-ink">
                  Producto perecedero (Rotación FEFO)
                </p>
                <p className="text-xs text-mauve">
                  Actívalo para adhesivos, serums y químicos con fecha de caducidad. Desactívalo
                  para pinzas y herramientas (FIFO).
                </p>
              </div>
              <Controller
                control={form.control}
                name="esPerecedero"
                render={({ field }) => (
                  <Switch
                    checked={field.value}
                    onCheckedChange={field.onChange}
                    aria-label="Producto perecedero"
                  />
                )}
              />
            </div>

            {esPerecedero ? (
              <div className="mt-4 grid gap-4 border-t border-hairline/80 pt-3 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-prev">
                    Días alerta preventiva (opcional)
                  </label>
                  <Input
                    id="prod-prev"
                    type="number"
                    min="0"
                    placeholder="Hereda global (ej. 60)"
                    {...form.register('diasAlertaPreventiva')}
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="prod-urg">
                    Días advertencia urgencia (opcional)
                  </label>
                  <Input
                    id="prod-urg"
                    type="number"
                    min="0"
                    placeholder="Hereda global (ej. 30)"
                    {...form.register('diasAdvertenciaUrgencia')}
                  />
                  {form.formState.errors.diasAdvertenciaUrgencia ? (
                    <p className="mt-1 text-xs text-semaforo-retiro">
                      {form.formState.errors.diasAdvertenciaUrgencia.message}
                    </p>
                  ) : null}
                </div>
              </div>
            ) : null}
          </div>

          <div className="flex items-center gap-4 rounded-xl border border-hairline bg-silk/25 p-3">
            <ProductoThumb
              src={previewImagen ?? producto?.imagenUrl}
              alt={producto?.nombre ?? 'Fotografía de producto'}
              size="md"
            />
            <div className="min-w-0 flex-1">
              <p className="text-xs font-semibold text-ink">Fotografía del producto (opcional)</p>
              <p className="truncate text-[11px] text-mauve">
                {archivoImagen
                  ? archivoImagen.name
                  : producto?.imagenUrl
                    ? 'Imagen actual configurada'
                    : 'JPG, PNG o WebP (máx. 10 MB)'}
              </p>
            </div>
            <label className="inline-flex h-8 cursor-pointer items-center gap-1.5 rounded-lg border border-hairline bg-white/85 px-3 text-xs font-medium text-ink hover:bg-silk/70">
              <Camera className="h-3.5 w-3.5 text-mauve" />
              <span>{archivoImagen || producto?.imagenUrl ? 'Cambiar' : 'Elegir'}</span>
              <input
                type="file"
                accept="image/*"
                capture="environment"
                className="sr-only"
                onChange={(e) => {
                  const file = e.target.files?.[0] ?? null;
                  if (!file) return;
                  if (!file.type.startsWith('image/') || file.size > 10 * 1024 * 1024) {
                    notify({
                      tone: 'error',
                      titulo: 'Archivo no válido',
                      descripcion: 'Selecciona una imagen JPG, PNG o WebP menor a 10 MB.',
                    });
                    return;
                  }
                  if (previewImagen) URL.revokeObjectURL(previewImagen);
                  setArchivoImagen(file);
                  setPreviewImagen(URL.createObjectURL(file));
                }}
              />
            </label>
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <Button variant="outline" onClick={() => onOpenChange(false)}>
              Cancelar
            </Button>
            <Button type="submit" disabled={mutation.isPending}>
              {mutation.isPending ? 'Guardando...' : 'Guardar producto'}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
