import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { RotateCcw, Save, SlidersHorizontal, Lock } from 'lucide-react';
import { useActiveUser } from '@/app/ActiveUserContext';
import { ApiErrorAlert } from '@/components/shared/ApiErrorAlert';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Dialog, DialogContent, DialogTrigger } from '@/components/ui/Dialog';
import { Input } from '@/components/ui/Input';
import { Switch } from '@/components/ui/Switch';
import { useToast } from '@/components/ui/ToastProvider';
import { configuracionApi, configuracionKeys } from '@/features/configuracion/api';
import { obtenerMensajeError } from '@/lib/api-client';
import type { ConfiguracionParametroDto } from '@/types/soporte';

interface ParametroRowEditorProps {
  parametro: ConfiguracionParametroDto;
  onGuardar: (clave: string, valor: string) => void;
  onRestaurar: (clave: string) => void;
  guardando: boolean;
}

export function ParametroRowEditor({
  parametro,
  onGuardar,
  onRestaurar,
  guardando,
}: ParametroRowEditorProps) {
  const [valorLocal, setValorLocal] = React.useState(parametro.valor);

  React.useEffect(() => {
    setValorLocal(parametro.valor);
  }, [parametro.valor]);

  const cambio = valorLocal !== parametro.valor;
  const esBooleano = parametro.tipoDato === 'BOOLEAN';
  const deshabilitado = !parametro.editableEnVista || guardando;

  return (
    <div className="border-b border-hairline/80 py-4 last:border-b-0">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <code className="text-xs font-semibold text-ink">{parametro.clave}</code>
            <Badge variant="mauve">{parametro.tipoDato}</Badge>
            {!parametro.editableEnVista ? (
              <Badge variant="neutral">
                <Lock className="h-3 w-3" /> Solo lectura
              </Badge>
            ) : null}
          </div>
          {parametro.descripcion ? (
            <p className="mt-1 text-xs text-mauve">{parametro.descripcion}</p>
          ) : null}
          <p className="mt-1 text-[11px] text-mauve/80">
            Defecto: <span className="font-medium text-ink">{parametro.valorDefecto}</span>
            {parametro.rangoValido ? ` · Rango: ${parametro.rangoValido}` : ''}
          </p>
        </div>
      </div>

      <div className="mt-3 flex flex-wrap items-center gap-2">
        {esBooleano ? (
          <div className="flex items-center gap-2.5">
            <Switch
              checked={valorLocal.toUpperCase() === 'TRUE'}
              disabled={deshabilitado}
              onCheckedChange={(checked) => setValorLocal(checked ? 'TRUE' : 'FALSE')}
              aria-label={parametro.clave}
            />
            <span className="text-xs font-medium text-ink">
              {valorLocal.toUpperCase() === 'TRUE' ? 'Activo (TRUE)' : 'Inactivo (FALSE)'}
            </span>
          </div>
        ) : (
          <Input
            type={
              parametro.tipoDato === 'TIME'
                ? 'time'
                : parametro.tipoDato === 'INT' || parametro.tipoDato === 'DECIMAL'
                  ? 'number'
                  : 'text'
            }
            step={parametro.tipoDato === 'DECIMAL' ? '0.01' : parametro.tipoDato === 'INT' ? '1' : undefined}
            value={valorLocal}
            onChange={(e) => setValorLocal(e.target.value)}
            disabled={deshabilitado}
            className="max-w-xs"
            aria-label={parametro.clave}
          />
        )}

        {parametro.editableEnVista ? (
          <div className="flex items-center gap-1.5">
            <Button
              size="sm"
              disabled={!cambio || guardando}
              onClick={() => onGuardar(parametro.clave, valorLocal)}
            >
              <Save className="h-3.5 w-3.5" /> Guardar
            </Button>
            <Button
              size="sm"
              variant="outline"
              disabled={guardando || parametro.valor === parametro.valorDefecto}
              onClick={() => onRestaurar(parametro.clave)}
              title="Restaurar a valor por defecto"
            >
              <RotateCcw className="h-3.5 w-3.5" /> Restaurar
            </Button>
          </div>
        ) : null}
      </div>
    </div>
  );
}

interface ConfiguracionContextualDrawerProps {
  codigoModulo: string;
  etiquetaModulo: string;
  triggerLabel?: string;
}

export function ConfiguracionContextualDrawer({
  codigoModulo,
  etiquetaModulo,
  triggerLabel = 'Parámetros del módulo',
}: ConfiguracionContextualDrawerProps) {
  const [open, setOpen] = React.useState(false);
  const { usuarioActivo } = useActiveUser();
  const { notify } = useToast();
  const queryClient = useQueryClient();

  const parametrosQuery = useQuery({
    queryKey: configuracionKeys.parametros(codigoModulo),
    queryFn: () => configuracionApi.listarParametros(codigoModulo),
    enabled: open,
  });

  const invalidar = () => {
    void queryClient.invalidateQueries({ queryKey: configuracionKeys.all });
  };

  const actualizarMutation = useMutation({
    mutationFn: ({ clave, valor }: { clave: string; valor: string }) =>
      configuracionApi.actualizarParametro(clave, {
        valor,
        idUsuario: usuarioActivo.idUsuario,
      }),
    onSuccess: (actualizado) => {
      invalidar();
      notify({
        tone: 'success',
        titulo: `Parámetro ${actualizado.clave} actualizado`,
        descripcion: `Nuevo valor: ${actualizado.valor}`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo actualizar el parámetro',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  const restaurarMutation = useMutation({
    mutationFn: (clave: string) =>
      configuracionApi.restaurarParametro(clave, {
        idUsuario: usuarioActivo.idUsuario,
      }),
    onSuccess: (restaurado) => {
      invalidar();
      notify({
        tone: 'info',
        titulo: `Parámetro ${restaurado.clave} restaurado`,
        descripcion: `Valor por defecto: ${restaurado.valor}`,
      });
    },
    onError: (err) => {
      notify({
        tone: 'error',
        titulo: 'No se pudo restaurar el parámetro',
        descripcion: obtenerMensajeError(err),
      });
    },
  });

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="outline" size="sm">
          <SlidersHorizontal className="h-3.5 w-3.5 text-mauve" />
          <span>{triggerLabel}</span>
        </Button>
      </DialogTrigger>
      <DialogContent
        side="right"
        title={`Gobierno · ${etiquetaModulo}`}
        description={`Módulo ${codigoModulo}. Los cambios quedan registrados en la bitácora a nombre de ${usuarioActivo.username}.`}
      >
        {parametrosQuery.isLoading ? (
          <p className="py-6 text-sm text-mauve">Cargando parámetros...</p>
        ) : parametrosQuery.isError ? (
          <ApiErrorAlert error={parametrosQuery.error} />
        ) : (
          <div>
            {(parametrosQuery.data ?? []).map((param) => (
              <ParametroRowEditor
                key={param.clave}
                parametro={param}
                guardando={actualizarMutation.isPending || restaurarMutation.isPending}
                onGuardar={(clave, valor) => actualizarMutation.mutate({ clave, valor })}
                onRestaurar={(clave) => restaurarMutation.mutate(clave)}
              />
            ))}
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
