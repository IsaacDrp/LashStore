import { CheckCircle2, Clock, Flame, Ban } from 'lucide-react';
import { Badge } from '@/components/ui/Badge';
import type { CodigoEstadoAlerta } from '@/types/inventario';

const CONFIG_SEMAFORO: Record<
  CodigoEstadoAlerta,
  {
    etiqueta: string;
    etiquetaCorta: string;
    variant: 'success' | 'warning' | 'urgency' | 'danger';
    Icon: typeof CheckCircle2;
  }
> = {
  NORMAL: {
    etiqueta: 'Óptima (NORMAL)',
    etiquetaCorta: 'Óptima',
    variant: 'success',
    Icon: CheckCircle2,
  },
  PREVENTIVA: {
    etiqueta: 'Preventiva',
    etiquetaCorta: 'Preventiva',
    variant: 'warning',
    Icon: Clock,
  },
  URGENCIA: {
    etiqueta: 'Urgencia',
    etiquetaCorta: 'Urgencia',
    variant: 'urgency',
    Icon: Flame,
  },
  RETIRO: {
    etiqueta: 'Retiro / Caducado',
    etiquetaCorta: 'Retiro',
    variant: 'danger',
    Icon: Ban,
  },
};

export function SemaforoBadge({
  estado,
  compacto = false,
}: {
  estado: CodigoEstadoAlerta;
  compacto?: boolean;
}) {
  const config = CONFIG_SEMAFORO[estado] ?? CONFIG_SEMAFORO.NORMAL;
  const { Icon } = config;
  return (
    <Badge variant={config.variant}>
      <Icon className="h-3.5 w-3.5" aria-hidden="true" />
      <span>{compacto ? config.etiquetaCorta : config.etiqueta}</span>
    </Badge>
  );
}
