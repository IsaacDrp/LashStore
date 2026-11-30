import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Clock, RotateCcw, Save } from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { ParametroRowEditor } from '@/components/shared/ConfiguracionContextualDrawer';
import { PageHeader } from '@/components/shared/PageHeader';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { useToast } from '@/components/ui/ToastProvider';
import { configuracionApi, configuracionKeys } from '@/features/configuracion/api';
import { obtenerMensajeError } from '@/lib/api-client';
import { cn } from '@/lib/cn';
import { formatearFechaHora } from '@/lib/formatters';

export function ConfiguracionPage() {
  const { usuarioActivo } = useActiveUser();
  const { notify } = useToast();
  const queryClient = useQueryClient();

  const [moduloActivo, setModuloActivo] = React.useState<string>('');
  const [cronInput, setCronInput] = React.useState('');

  const modulosQuery = useQuery({
    queryKey: configuracionKeys.modulos(),
    queryFn: () => configuracionApi.listarModulos(),
  });

  React.useEffect(() => {
    if (!moduloActivo && modulosQuery.data && modulosQuery.data.length > 0) {
      setModuloActivo(modulosQuery.data[0].codigo);
    }
  }, [modulosQuery.data, moduloActivo]);

  const parametrosQuery = useQuery({
    queryKey: configuracionKeys.parametros(moduloActivo || undefined),
    queryFn: () => configuracionApi.listarParametros(moduloActivo || undefined),
    enabled: Boolean(moduloActivo),
  });

  const schedulerQuery = useQuery({
    queryKey: configuracionKeys.scheduler(),
    queryFn: () => configuracionApi.obtenerScheduler(),
  });

  React.useEffect(() => {
    if (schedulerQuery.data) {
      setCronInput(schedulerQuery.data.expresionCron);
    }
  }, [schedulerQuery.data]);

  const invalidar = () => {
    void queryClient.invalidateQueries({ queryKey: configuracionKeys.all });
  };

  const actualizarParamMutation = useMutation({
    mutationFn: ({ clave, valor }: { clave: string; valor: string }) =>
      configuracionApi.actualizarParametro(clave, {
        valor,
        idUsuario: usuarioActivo.idUsuario,
      }),
    onSuccess: (param) => {
      invalidar();
      notify({
        tone: 'success',
        titulo: `${param.clave} actualizado`,
        descripcion: `Valor vigente: ${param.valor}`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'Error al actualizar parámetro',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const restaurarParamMutation = useMutation({
    mutationFn: (clave: string) =>
      configuracionApi.restaurarParametro(clave, {
        idUsuario: usuarioActivo.idUsuario,
      }),
    onSuccess: (param) => {
      invalidar();
      notify({
        tone: 'info',
        titulo: `${param.clave} restaurado`,
        descripcion: `Valor por defecto: ${param.valor}`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'Error al restaurar parámetro',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const actualizarSchedulerMutation = useMutation({
    mutationFn: (expresionCron: string) =>
      configuracionApi.actualizarScheduler({
        expresionCron: expresionCron.trim(),
        idUsuario: usuarioActivo.idUsuario,
      }),
    onSuccess: (sched) => {
      invalidar();
      notify({
        tone: 'success',
        titulo: 'Scheduler reprogramado en caliente',
        descripcion: `Nueva expresión cron: ${sched.expresionCron}`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'Expresión cron inválida',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const restaurarSchedulerMutation = useMutation({
    mutationFn: () =>
      configuracionApi.restaurarScheduler({
        idUsuario: usuarioActivo.idUsuario,
      }),
    onSuccess: (sched) => {
      invalidar();
      notify({
        tone: 'info',
        titulo: 'Scheduler restaurado a valor por defecto',
        descripcion: `Expresión cron: ${sched.expresionCron}`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo restaurar el scheduler',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const moduloActual = (modulosQuery.data ?? []).find((m) => m.codigo === moduloActivo);

  return (
    <div className="space-y-8">
      <PageHeader
        eyebrow="Gobierno Contextual · BR-01"
        titulo="Configuración del Sistema"
        descripcion="Parámetros operativos segmentados por módulo y programación en caliente del motor de semáforo de frescura."
      />

      {modulosQuery.isError ? <ApiErrorAlert error={modulosQuery.error} /> : null}

      {/* Pestañas por módulo */}
      <div className="flex flex-wrap gap-1.5 border-b border-hairline pb-3">
        {(modulosQuery.data ?? []).map((mod) => (
          <button
            key={mod.codigo}
            type="button"
            onClick={() => setModuloActivo(mod.codigo)}
            className={cn(
              'rounded-xl border px-3.5 py-2 text-xs font-semibold transition-colors cursor-pointer',
              moduloActivo === mod.codigo
                ? 'border-ruby/30 bg-ruby/10 text-ruby-dark'
                : 'border-hairline bg-white/55 text-mauve hover:bg-silk/60 hover:text-ink',
            )}
          >
            {mod.nombre}
          </button>
        ))}
      </div>

      {/* Parámetros del módulo seleccionado */}
      <section className="rounded-2xl border border-hairline bg-white/55 p-6">
        {moduloActual ? (
          <div className="border-b border-hairline pb-4">
            <div className="flex flex-wrap items-center gap-2">
              <p className="eyebrow">Módulo {moduloActual.codigo}</p>
              <Badge variant="mauve">{moduloActual.rutaVista}</Badge>
            </div>
            <h2 className="mt-1 font-editorial text-2xl font-semibold text-ink">
              {moduloActual.nombre}
            </h2>
            {moduloActual.descripcion ? (
              <p className="mt-0.5 text-xs text-mauve">{moduloActual.descripcion}</p>
            ) : null}
          </div>
        ) : null}

        {parametrosQuery.isLoading ? (
          <p className="py-6 text-sm text-mauve">Cargando parámetros...</p>
        ) : parametrosQuery.isError ? (
          <ApiErrorAlert error={parametrosQuery.error} className="mt-4" />
        ) : (
          <div className="mt-2">
            {(parametrosQuery.data ?? []).map((param) => (
              <ParametroRowEditor
                key={param.clave}
                parametro={param}
                guardando={
                  actualizarParamMutation.isPending || restaurarParamMutation.isPending
                }
                onGuardar={(clave, valor) => actualizarParamMutation.mutate({ clave, valor })}
                onRestaurar={(clave) => restaurarParamMutation.mutate(clave)}
              />
            ))}
          </div>
        )}
      </section>

      {/* Sección Scheduler del Semáforo */}
      <section className="rounded-2xl border border-hairline bg-white/55 p-6">
        <div className="flex flex-wrap items-start justify-between gap-3 border-b border-hairline pb-4">
          <div>
            <p className="eyebrow">Motor Híbrido Temporal · RNF-02 / RNF-06</p>
            <h2 className="mt-1 font-editorial text-2xl font-semibold text-ink">
              Scheduler del Semáforo de Caducidad
            </h2>
            <p className="mt-0.5 text-xs text-mauve">
              Evalúa periódicamente los lotes perecederos en segundo plano bajo zona horaria oficial.
            </p>
          </div>
          {schedulerQuery.data ? (
            <Badge variant={schedulerQuery.data.schedulerHabilitado ? 'success' : 'neutral'}>
              <Clock className="h-3.5 w-3.5" />
              {schedulerQuery.data.schedulerHabilitado ? 'Habilitado' : 'Deshabilitado'}
            </Badge>
          ) : null}
        </div>

        {schedulerQuery.isError ? (
          <ApiErrorAlert error={schedulerQuery.error} className="mt-4" />
        ) : schedulerQuery.data ? (
          <div className="mt-4 space-y-4">
            <div className="grid gap-4 text-xs sm:grid-cols-3">
              <div>
                <p className="text-mauve">Zona horaria</p>
                <p className="mt-0.5 font-semibold text-ink">{schedulerQuery.data.zonaHoraria}</p>
              </div>
              <div>
                <p className="text-mauve">Última ejecución</p>
                <p className="mt-0.5 font-semibold text-ink">
                  {formatearFechaHora(schedulerQuery.data.ultimaEjecucion)}
                </p>
              </div>
              <div>
                <p className="text-mauve">Próxima ejecución</p>
                <p className="mt-0.5 font-semibold text-ink">
                  {formatearFechaHora(schedulerQuery.data.proximaEjecucion)}
                </p>
              </div>
            </div>

            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (cronInput.trim()) {
                  actualizarSchedulerMutation.mutate(cronInput);
                }
              }}
              className="flex flex-wrap items-end gap-2 pt-2"
            >
              <div className="w-full max-w-sm">
                <label className="mb-1 block text-xs font-semibold text-ink" htmlFor="sched-cron">
                  Expresión Cron (Spring 6 campos)
                </label>
                <Input
                  id="sched-cron"
                  value={cronInput}
                  onChange={(e) => setCronInput(e.target.value)}
                  placeholder="0 0/15 * * * *"
                />
                <p className="mt-1 text-[11px] text-mauve">
                  Defecto: <code>{schedulerQuery.data.expresionDefecto}</code>
                </p>
              </div>
              <Button
                type="submit"
                disabled={
                  actualizarSchedulerMutation.isPending ||
                  cronInput.trim() === schedulerQuery.data.expresionCron
                }
              >
                <Save className="h-3.5 w-3.5" /> Aplicar cron
              </Button>
              <Button
                type="button"
                variant="outline"
                disabled={
                  restaurarSchedulerMutation.isPending ||
                  schedulerQuery.data.expresionCron === schedulerQuery.data.expresionDefecto
                }
                onClick={() => restaurarSchedulerMutation.mutate()}
              >
                <RotateCcw className="h-3.5 w-3.5" /> Restaurar defecto
              </Button>
            </form>
          </div>
        ) : (
          <p className="py-4 text-sm text-mauve">Cargando configuración del scheduler...</p>
        )}
      </section>
    </div>
  );
}
