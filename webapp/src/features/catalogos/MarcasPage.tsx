import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Plus, Pencil, Trash2, Search, Sparkles, Phone, User } from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { ConfirmDialog } from '@/components/shared/ConfirmDialog';
import { EmptyState } from '@/components/shared/EmptyState';
import { PageHeader } from '@/components/shared/PageHeader';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Dialog, DialogContent } from '@/components/ui/Dialog';
import { Input } from '@/components/ui/Input';
import { Switch } from '@/components/ui/Switch';
import { useToast } from '@/components/ui/ToastProvider';
import { catalogosKeys, marcasApi } from '@/features/catalogos/api';
import { marcaFormSchema, type MarcaFormValues } from '@/features/catalogos/schemas';
import { esApiError, obtenerMensajeError } from '@/lib/api-client';
import type { MarcaResponseDto } from '@/types/catalogo';

export function MarcasPage() {
  const { usuarioActivo } = useActiveUser();
  const { notify } = useToast();
  const queryClient = useQueryClient();

  const [soloActivas, setSoloActivas] = React.useState(true);
  const [busqueda, setBusqueda] = React.useState('');
  const [modalAbierto, setModalAbierto] = React.useState(false);
  const [editando, setEditando] = React.useState<MarcaResponseDto | null>(null);
  const [porEliminar, setPorEliminar] = React.useState<MarcaResponseDto | null>(null);

  const query = useQuery({
    queryKey: catalogosKeys.marcas(soloActivas),
    queryFn: () => marcasApi.listar(soloActivas),
  });

  const form = useForm<MarcaFormValues>({
    resolver: zodResolver(marcaFormSchema),
    defaultValues: { nombre: '', contacto: '', telefono: '' },
  });

  const abrirCrear = () => {
    setEditando(null);
    form.reset({ nombre: '', contacto: '', telefono: '' });
    setModalAbierto(true);
  };

  const abrirEditar = (marca: MarcaResponseDto) => {
    setEditando(marca);
    form.reset({
      nombre: marca.nombre,
      contacto: marca.contacto ?? '',
      telefono: marca.telefono ?? '',
    });
    setModalAbierto(true);
  };

  const guardarMutation = useMutation({
    mutationFn: (values: MarcaFormValues) => {
      const payload = {
        nombre: values.nombre.trim(),
        contacto: values.contacto?.trim() || null,
        telefono: values.telefono?.trim() || null,
        idUsuario: usuarioActivo.idUsuario,
      };
      return editando
        ? marcasApi.actualizar(editando.idMarca, payload)
        : marcasApi.crear(payload);
    },
    onSuccess: (guardada) => {
      void queryClient.invalidateQueries({ queryKey: ['marcas'] });
      setModalAbierto(false);
      notify({
        tone: 'success',
        titulo: editando ? 'Marca actualizada' : 'Marca creada',
        descripcion: guardada.nombre,
      });
    },
    onError: (err) => {
      if (esApiError(err)) {
        for (const [campo, mensaje] of Object.entries(err.erroresCampo)) {
          if (campo === 'nombre' || campo === 'contacto' || campo === 'telefono') {
            form.setError(campo, { message: mensaje });
          }
        }
      }
      notify({
        tone: 'error',
        titulo: 'No se pudo guardar la marca',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const eliminarMutation = useMutation({
    mutationFn: (marca: MarcaResponseDto) =>
      marcasApi.eliminar(marca.idMarca, usuarioActivo.idUsuario),
    onSuccess: (_, marca) => {
      void queryClient.invalidateQueries({ queryKey: ['marcas'] });
      setPorEliminar(null);
      notify({
        tone: 'info',
        titulo: 'Marca desactivada',
        descripcion: `${marca.nombre} fue dada de baja conservando su historial.`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo desactivar la marca',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const filtradas = React.useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return (query.data ?? []).filter(
      (m) =>
        !q ||
        m.nombre.toLowerCase().includes(q) ||
        (m.contacto ?? '').toLowerCase().includes(q) ||
        (m.telefono ?? '').toLowerCase().includes(q),
    );
  }, [query.data, busqueda]);

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Catálogo de Fabricantes"
        titulo="Marcas y Proveedores"
        descripcion="Registro de marcas profesionales con contacto directo del proveedor para resurtido."
        acciones={
          <Button onClick={abrirCrear}>
            <Plus className="h-4 w-4" /> Nueva marca
          </Button>
        }
      />

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="relative w-full max-w-sm">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-mauve" />
          <Input
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            placeholder="Buscar marca, contacto o teléfono..."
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
        <p className="py-10 text-sm text-mauve">Cargando marcas...</p>
      ) : filtradas.length === 0 ? (
        <EmptyState
          icono={<Sparkles className="h-8 w-8" />}
          titulo="Sin marcas para mostrar"
          descripcion="Registra tus marcas y datos de contacto directo del proveedor."
          accion={<Button onClick={abrirCrear}>Registrar marca</Button>}
        />
      ) : (
        <div className="overflow-x-auto rounded-xl border border-hairline bg-white shadow-xs">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-hairline bg-cotton text-xs font-medium text-mauve">
                <th className="px-4 py-3 font-semibold">Marca</th>
                <th className="px-4 py-3 font-semibold">Contacto</th>
                <th className="px-4 py-3 font-semibold">Teléfono</th>
                <th className="px-4 py-3 font-semibold">Estado</th>
                <th className="px-4 py-3 text-right font-semibold">Acciones</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-hairline">
              {filtradas.map((marca) => (
                <tr key={marca.idMarca} className="transition-colors hover:bg-silk/30">
                  <td className="px-4 py-3 font-medium text-ink">{marca.nombre}</td>
                  <td className="px-4 py-3 text-mauve">
                    {marca.contacto ? (
                      <span className="inline-flex items-center gap-1.5">
                        <User className="h-3.5 w-3.5" /> {marca.contacto}
                      </span>
                    ) : (
                      '—'
                    )}
                  </td>
                  <td className="px-4 py-3 text-mauve tabular-nums">
                    {marca.telefono ? (
                      <span className="inline-flex items-center gap-1.5">
                        <Phone className="h-3.5 w-3.5" /> {marca.telefono}
                      </span>
                    ) : (
                      '—'
                    )}
                  </td>
                  <td className="px-4 py-3">
                    <Badge variant={marca.activo ? 'success' : 'neutral'}>
                      {marca.activo ? 'Activa' : 'Inactiva'}
                    </Badge>
                  </td>
                  <td className="px-4 py-3 text-right">
                    <div className="inline-flex items-center gap-1">
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => abrirEditar(marca)}
                        aria-label={`Editar ${marca.nombre}`}
                      >
                        <Pencil className="h-3.5 w-3.5" />
                      </Button>
                      {marca.activo ? (
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => setPorEliminar(marca)}
                          aria-label={`Desactivar ${marca.nombre}`}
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
          title={editando ? 'Editar marca' : 'Nueva marca'}
          description={`Operación registrada por ${usuarioActivo.username}.`}
        >
          <form
            onSubmit={form.handleSubmit((values) => guardarMutation.mutate(values))}
            className="space-y-4"
            noValidate
          >
            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="marca-nombre">
                Nombre de la marca *
              </label>
              <Input
                id="marca-nombre"
                {...form.register('nombre')}
                placeholder="Ej. Lash Master Pro"
              />
              {form.formState.errors.nombre ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.nombre.message}
                </p>
              ) : null}
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="marca-contacto">
                Contacto del proveedor
              </label>
              <Input
                id="marca-contacto"
                {...form.register('contacto')}
                placeholder="Ej. Lic. Brenda Flores"
              />
              {form.formState.errors.contacto ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.contacto.message}
                </p>
              ) : null}
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="marca-telefono">
                Teléfono
              </label>
              <Input
                id="marca-telefono"
                {...form.register('telefono')}
                placeholder="Ej. 555-000-1111"
              />
              {form.formState.errors.telefono ? (
                <p className="mt-1 text-xs text-semaforo-retiro">
                  {form.formState.errors.telefono.message}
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
        titulo="Desactivar marca"
        descripcion={`¿Deseas desactivar "${porEliminar?.nombre ?? ''}"? Sus productos históricos conservarán el registro.`}
        textoConfirmar="Desactivar"
        cargando={eliminarMutation.isPending}
        onConfirmar={() => porEliminar && eliminarMutation.mutate(porEliminar)}
      />
    </div>
  );
}
