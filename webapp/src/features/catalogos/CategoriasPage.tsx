import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Plus, Pencil, Trash2, Search, Tags } from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { EmptyState } from '@/components/shared/EmptyState';
import { PageHeader } from '@/components/shared/PageHeader';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Dialog, DialogContent } from '@/components/ui/Dialog';
import { Input, Textarea } from '@/components/ui/Input';
import { Switch } from '@/components/ui/Switch';
import { useToast } from '@/components/ui/ToastProvider';
import { catalogosKeys, categoriasApi } from '@/features/catalogos/api';
import { categoriaFormSchema, type CategoriaFormValues } from '@/features/catalogos/schemas';
import { esApiError, obtenerMensajeError } from '@/lib/api-client';
import type { CategoriaResponseDto } from '@/types/catalogo';

export function CategoriasPage() {
  const { usuarioActivo } = useActiveUser();
  const { notify } = useToast();
  const queryClient = useQueryClient();

  const [soloActivas, setSoloActivas] = React.useState(true);
  const [busqueda, setBusqueda] = React.useState('');
  const [modalAbierto, setModalAbierto] = React.useState(false);
  const [editando, setEditando] = React.useState<CategoriaResponseDto | null>(null);
  const [porEliminar, setPorEliminar] = React.useState<CategoriaResponseDto | null>(null);

  const query = useQuery({
    queryKey: catalogosKeys.categorias(soloActivas),
    queryFn: () => categoriasApi.listar(soloActivas),
  });

  const form = useForm<CategoriaFormValues>({
    resolver: zodResolver(categoriaFormSchema),
    defaultValues: { nombre: '', descripcion: '' },
  });

  const abrirCrear = () => {
    setEditando(null);
    form.reset({ nombre: '', descripcion: '' });
    setModalAbierto(true);
  };

  const abrirEditar = (cat: CategoriaResponseDto) => {
    setEditando(cat);
    form.reset({ nombre: cat.nombre, descripcion: cat.descripcion ?? '' });
    setModalAbierto(true);
  };

  const guardarMutation = useMutation({
    mutationFn: (values: CategoriaFormValues) => {
      const payload = {
        nombre: values.nombre.trim(),
        descripcion: values.descripcion?.trim() || null,
        idUsuario: usuarioActivo.idUsuario,
      };
      return editando
        ? categoriasApi.actualizar(editando.idCategoria, payload)
        : categoriasApi.crear(payload);
    },
    onSuccess: (guardada) => {
      void queryClient.invalidateQueries({ queryKey: ['categorias'] });
      setModalAbierto(false);
      notify({
        tone: 'success',
        titulo: editando ? 'Categoría actualizada' : 'Categoría creada',
        descripcion: guardada.nombre,
      });
    },
    onError: (err) => {
      if (esApiError(err)) {
        for (const [campo, mensaje] of Object.entries(err.erroresCampo)) {
          if (campo === 'nombre' || campo === 'descripcion') {
            form.setError(campo, { message: mensaje });
          }
        }
      }
      notify({
        tone: 'error',
        titulo: 'No se pudo guardar la categoría',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const eliminarMutation = useMutation({
    mutationFn: (cat: CategoriaResponseDto) =>
      categoriasApi.eliminar(cat.idCategoria, usuarioActivo.idUsuario),
    onSuccess: (_, cat) => {
      void queryClient.invalidateQueries({ queryKey: ['categorias'] });
      setPorEliminar(null);
      notify({
        tone: 'info',
        titulo: 'Categoría desactivada',
        descripcion: `${cat.nombre} fue dada de baja conservando su historial.`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo desactivar la categoría',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const filtradas = React.useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return (query.data ?? []).filter(
      (c) =>
        !q ||
        c.nombre.toLowerCase().includes(q) ||
        (c.descripcion ?? '').toLowerCase().includes(q),
    );
  }, [query.data, busqueda]);

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Catálogo Cosmético"
        titulo="Categorías"
        descripcion="Clasificación de insumos de pestañas, adhesivos, cuidado facial y herramientas."
        acciones={
          <Button onClick={abrirCrear}>
            <Plus className="h-4 w-4" /> Nueva categoría
          </Button>
        }
      />

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="relative w-full max-w-sm">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-mauve" />
          <Input
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Buscar categoría por nombre o descripción..."
            className="pl-9"
          />
        </div>
        <label className="flex items-center gap-2 text-xs font-medium text-ink cursor-pointer">
          <Switch checked={soloActivas} onCheckedChange={setSoloActivas} />
          <span>Mostrar solo activas</span>
        </label>
      </div>

      {query.isError ? <ApiErrorAlert error={query.error} /> : null}

      {query.isLoading ? (
        <p className="py-10 text-sm text-mauve">Cargando categorías...</p>
      ) : filtradas.length === 0 ? (
        <EmptyState
          icono={<Tags className="h-8 w-8" />}
          titulo="Sin categorías para mostrar"
          descripcion="Ajusta el filtro de búsqueda o registra una nueva categoría."
          accion={<Button onClick={abrirCrear}>Registrar categoría</Button>}
        />
      ) : (
        <div className="overflow-x-auto rounded-xl border border-hairline bg-white shadow-xs">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-hairline bg-cotton text-xs font-medium text-mauve">
                <th className="px-4 py-3 font-semibold">Nombre</th>
                <th className="px-4 py-3 font-semibold">Descripción</th>
                <th className="px-4 py-3 font-semibold">Estado</th>
                <th className="px-4 py-3 text-right font-semibold">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-hairline">
              {filtradas.map((cat) => (
                <tr key={cat.idCategoria} className="transition-colors hover:bg-silk/30">
                  <td className="px-4 py-3 font-medium text-ink">{cat.nombre}</td>
                  <td className="px-4 py-3 text-mauve">{cat.descripcion || '—'}</td>
                  <td className="px-4 py-3">
                    <Badge variant={cat.activo ? 'success' : 'neutral'}>
                      {cat.activo ? 'Activa' : 'Inactiva'}
                    </Badge>
                  </td>
                  <td className="px-4 py-3 text-right">
                    <div className="inline-flex items-center gap-1">
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => abrirEditar(cat)}
                        aria-label={`Editar ${cat.nombre}`}
                      >
                        <Pencil className="h-3.5 w-3.5" />
                      </Button>
                      {cat.activo ? (
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => setPorEliminar(cat)}
                          aria-label={`Desactivar ${cat.nombre}`}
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

      <Dialog open={modalAbierto} onOpenChange={setModalAbierto}>
        <DialogContent
          title={editando ? 'Editar categoría' : 'Nueva categoría'}
          description={`Operación registrada por ${usuarioActivo.username}.`}
        >
          <form
            onSubmit={form.handleSubmit((values) => guardarMutation.mutate(values))}
            className="space-y-4"
            noValidate
          >
            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="cat-nombre">
                Nombre *
              </label>
              <Input
                id="cat-nombre"
                {...form.register('nombre')}
                placeholder="Ej. Pegamentos y Adhesivos"
              />
              {form.formState.errors.nombre ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.nombre.message}
                </p>
              ) : null}
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="cat-desc">
                Descripción
              </label>
              <Textarea
                id="cat-desc"
                {...form.register('descripcion')}
                placeholder="Detalle opcional de la línea cosmética"
              />
              {form.formState.errors.descripcion ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.descripcion.message}
                </p>
              ) : null}
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <Button variant="outline" onClick={() => setModalAbierto(false)}>
                Cancelar
              </Button>
              <Button type="submit" disabled={guardarMutation.isPending}>
                {guardarMutation.isPending ? 'Guardando...' : 'Guardar'}
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(porEliminar)}
        onOpenChange={(open) => !open && setPorEliminar(null)}
        titulo="Desactivar categoría"
        descripcion={`¿Deseas desactivar "${porEliminar?.nombre ?? ''}"? Sus productos históricos conservarán el registro.`}
        textoConfirmar="Desactivar"
        cargando={eliminarMutation.isPending}
        onConfirmar={() => porEliminar && eliminarMutation.mutate(porEliminar)}
      />
    </div>
  );
}
