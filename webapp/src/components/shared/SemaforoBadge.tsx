import { CheckCircle2, Clock, Flame, Ban } from 'lucide-react';
import { Badge } from '@/components/ui/Badge';
import type { CodigoEstadoAlerta } from '@/types/inventario';

const CONFIG_SEMAFORO: Record<
  CodigoEstadoAlerta,
  {
    etiqueta: string;
    variant: 'success' | 'warning' | 'urgency' | 'danger';
    Icon: typeof CheckCircle2;
  }
> = {
  NORMAL: {
    etiqueta: 'Óptima (NORMAL)',
    variant: 'success',
    Icon: CheckCircle2,
  },
  PREVENTIVA: {
    etiqueta: 'Preventiva',
    variant: 'warning',
    Icon: Clock,
  },
  URGENCIA: {
    etiqueta: 'Urgencia',
    variant: 'urgency',
    Icon: Flame,
  },
  RETIRO: {
    etiqueta: 'Retiro / Caducado',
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
      <span>{compacto ? estado : config.etiqueta}</span>
    </Badge>
  );
}
