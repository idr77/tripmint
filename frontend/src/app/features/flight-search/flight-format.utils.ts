export function formatDuration(minutes: number): string {
  if (!Number.isFinite(minutes) || minutes <= 0) {
    return '0 min';
  }
  const hours = Math.floor(minutes / 60);
  const mins = minutes % 60;
  if (hours === 0) {
    return `${mins} min`;
  }
  if (mins === 0) {
    return `${hours}h`;
  }
  return `${hours}h ${mins.toString().padStart(2, '0')}`;
}

export function formatTime(isoDateTime: string | null | undefined): string {
  if (!isoDateTime) {
    return '--:--';
  }
  const match = /T(\d{2}:\d{2})/.exec(isoDateTime);
  return match ? match[1] : isoDateTime;
}

export function formatShortDate(isoDateOrDateTime: string | null | undefined): string {
  if (!isoDateOrDateTime) {
    return '';
  }
  const datePart = isoDateOrDateTime.slice(0, 10);
  const parts = datePart.split('-').map(Number);
  if (parts.length !== 3 || parts.some(Number.isNaN)) {
    return datePart;
  }
  const date = new Date(Date.UTC(parts[0], parts[1] - 1, parts[2]));
  return new Intl.DateTimeFormat('fr-FR', {
    day: 'numeric',
    month: 'short',
    timeZone: 'UTC',
  }).format(date);
}

export function formatDateTime(isoInstant: string | null | undefined): string {
  if (!isoInstant) {
    return '';
  }
  const parsed = new Date(isoInstant);
  if (Number.isNaN(parsed.getTime())) {
    return isoInstant;
  }
  return new Intl.DateTimeFormat('fr-FR', {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  }).format(parsed);
}

export function formatPrice(amount: number, currency: string): string {
  try {
    return new Intl.NumberFormat('fr-FR', {
      style: 'currency',
      currency: currency || 'EUR',
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(amount);
  } catch {
    return `${amount.toFixed(2)} ${currency || 'EUR'}`;
  }
}

export function stopsLabel(stops: number): string {
  if (stops <= 0) {
    return 'Direct';
  }
  return stops === 1 ? '1 escale' : `${stops} escales`;
}
