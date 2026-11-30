import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { SemaforoBadge } from './SemaforoBadge';

describe('SemaforoBadge', () => {
  it('muestra las etiquetas descriptivas de los 4 estados del semáforo', () => {
    render(
      <div>
        <SemaforoBadge estado="NORMAL" />
        <SemaforoBadge estado="PREVENTIVA" />
        <SemaforoBadge estado="URGENCIA" />
        <SemaforoBadge estado="RETIRO" />
      </div>,
    );

    expect(screen.getByText('Óptima (NORMAL)')).toBeInTheDocument();
    expect(screen.getByText('Preventiva')).toBeInTheDocument();
    expect(screen.getByText('Urgencia')).toBeInTheDocument();
    expect(screen.getByText('Retiro / Caducado')).toBeInTheDocument();
  });
});
