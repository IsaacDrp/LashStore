const ZONA_HORARIA = 'America/Mexico_City';

const currencyFormatter = new Intl.NumberFormat('es-MX', {
  style: 'currency',
  currency: 'MXN',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const numberFormatter = new Intl.NumberFormat('es-MX');

const dateFormatter = new Intl.DateTimeFormat('es-MX', {
  timeZone: ZONA_HORARIA,
  day: '2-digit',
  month: 'short',
  year: 'numeric',
});

const dateTimeFormatter = new Intl.DateTimeFormat('es-MX', {
  timeZone: ZONA_HORARIA,
  day: '2-digit',
  month: 'short',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

export function formatearMoneda(valor: number | null | undefined): string {
  if (valor === null || valor === undefined || Number.isNaN(valor)) {
    return '$0.00';
  }
  return currencyFormatter.format(valor);
}

export function formatearNumero(valor: number | null | undefined): string {
  if (valor === null || valor === undefined || Number.isNaN(valor)) {
    return '0';
  }
  return numberFormatter.format(valor);
}

export function formatearPorcentaje(valor: number | null | undefined): string {
  if (valor === null || valor === undefined || Number.isNaN(valor)) {
    return '0%';
  }
  return `${Number(valor).toFixed(valor % 1 === 0 ? 0 : 2)}%`;
}

/**
 * Formatea una fecha ISO (`YYYY-MM-DD`) sin desfase de zona horaria.
 */
export function formatearFecha(isoDate: string | null | undefined): string {
  if (!isoDate) return '—';
  const soloFecha = /^(\d{4})-(\d{2})-(\d{2})$/.exec(isoDate.trim());
  if (soloFecha) {
    const [, y, m, d] = soloFecha;
    const date = new Date(Date.UTC(Number(y), Number(m) - 1, Number(d), 12, 0, 0));
    return dateFormatter.format(date);
  }
  const parsed = new Date(isoDate);
  if (Number.isNaN(parsed.getTime())) return isoDate;
  return dateFormatter.format(parsed);
}

/**
 * Formatea un LocalDateTime (`YYYY-MM-DDTHH:mm:ss`) en hora de Ciudad de México.
 */
export function formatearFechaHora(isoDateTime: string | null | undefined): string {
  if (!isoDateTime) return '—';
  const parsed = new Date(isoDateTime);
  if (Number.isNaN(parsed.getTime())) return isoDateTime;
  return dateTimeFormatter.format(parsed);
}

export function formatearBytes(bytes: number | null | undefined): string {
  if (!bytes || bytes <= 0) return '0 B';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}
