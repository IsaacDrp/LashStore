import { AlertTriangle } from 'lucide-react';
import { esApiError, obtenerMensajeError } from '@/lib/api-client';
import { cn } from '@/lib/cn';

interface ApiErrorAlertProps {
  error: unknown;
  className?: string;
}

export function ApiErrorAlert({ error, className }: ApiErrorAlertProps) {
  if (!error) return null;

  const mensaje = obtenerMensajeError(error);
  const erroresCampo = esApiError(error) ? Object.entries(error.erroresCampo) : [];

  return (
    <div
      role="alert"
      className={cn(
        'flex items-start gap-3 rounded-xl border border-semaforo-retiro/35 bg-semaforo-retiro-bg/70 px-4 py-3 text-sm text-ink',
        className,
      )}
    >
      <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-semaforo-retiro" />
      <div className="min-w-0 flex-1">
        <p className="font-medium text-semaforo-retiro">{mensaje}</p>
        {erroresCampo.length > 0 ? (
          <ul className="mt-1.5 list-disc space-y-0.5 pl-4 text-xs text-ink/90">
            {erroresCampo.map(([campo, detalle]) => (
              <li key={campo}>
                <span className="font-semibold">{campo}:</span> {detalle}
              </li>
            ))}
          </ul>
        ) : null}
      </div>
    </div>
  );
}
