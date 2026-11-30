import * as React from 'react';

interface PageHeaderProps {
  eyebrow: string;
  titulo: string;
  descripcion?: string;
  acciones?: React.ReactNode;
}

export function PageHeader({ eyebrow, titulo, descripcion, acciones }: PageHeaderProps) {
  return (
    <div className="flex flex-col gap-3 border-b border-hairline pb-5 sm:flex-row sm:items-end sm:justify-between">
      <div>
        <p className="eyebrow">{eyebrow}</p>
        <h1 className="mt-1 font-editorial text-3xl font-semibold tracking-tight text-ink sm:text-4xl">
          {titulo}
        </h1>
        {descripcion ? (
          <p className="mt-1 max-w-2xl text-sm text-mauve">{descripcion}</p>
        ) : null}
      </div>
      {acciones ? <div className="flex flex-wrap items-center gap-2">{acciones}</div> : null}
    </div>
  );
}
