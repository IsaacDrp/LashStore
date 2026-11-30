import * as React from 'react';

interface PageHeaderProps {
  eyebrow: string;
  titulo: string;
  descripcion?: string;
  acciones?: React.ReactNode;
}

export function PageHeader({ eyebrow, titulo, descripcion, acciones }: PageHeaderProps) {
  return (
    <div className="flex flex-col gap-4 pb-2 sm:flex-row sm:items-end sm:justify-between">
      <div>
        <p className="eyebrow">{eyebrow}</p>
        <h1 className="mt-1.5 font-editorial text-3xl font-semibold tracking-tight text-ink sm:text-4xl">
          {titulo}
        </h1>
        {descripcion ? (
          <p className="mt-2 max-w-2xl text-sm leading-relaxed text-mauve">{descripcion}</p>
        ) : null}
      </div>
      {acciones ? <div className="flex shrink-0 flex-wrap items-center gap-2">{acciones}</div> : null}
    </div>
  );
}
