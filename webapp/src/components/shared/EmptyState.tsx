import * as React from 'react';
import { cn } from '@/lib/cn';

export function EmptyState({
  icono,
  titulo,
  descripcion,
  accion,
  className,
}: {
  icono?: React.ReactNode;
  titulo: string;
  descripcion?: string;
  accion?: React.ReactNode;
  className?: string;
}) {
  return (
    <div
      className={cn(
        'flex flex-col items-center justify-center rounded-2xl border border-dashed border-hairline bg-white/45 px-6 py-12 text-center',
        className,
      )}
    >
      {icono ? <div className="mb-3 text-mauve">{icono}</div> : null}
      <h3 className="font-editorial text-2xl font-medium text-ink">{titulo}</h3>
      {descripcion ? (
        <p className="mt-1 max-w-md text-sm text-mauve">{descripcion}</p>
      ) : null}
      {accion ? <div className="mt-4">{accion}</div> : null}
    </div>
  );
}
