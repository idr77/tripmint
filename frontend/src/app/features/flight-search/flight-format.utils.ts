let activeFormatLocale: 'fr-FR' | 'en-GB' = 'fr-FR';

export function setActiveFormatLocale(locale: 'fr-FR' | 'en-GB'): void {
  activeFormatLocale = locale;
}

export function getActiveFormatLocale(): 'fr-FR' | 'en-GB' {
  return activeFormatLocale;
}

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

export function formatShortDate(
  isoDateOrDateTime: string | null | undefined,
  locale: 'fr-FR' | 'en-GB' = activeFormatLocale,
): string {
  if (!isoDateOrDateTime) {
    return '';
  }
  const datePart = isoDateOrDateTime.slice(0, 10);
  const parts = datePart.split('-').map(Number);
  if (parts.length !== 3 || parts.some(Number.isNaN)) {
    return datePart;
  }
  const date = new Date(Date.UTC(parts[0], parts[1] - 1, parts[2]));
  return new Intl.DateTimeFormat(locale, {
    day: 'numeric',
    month: 'short',
    timeZone: 'UTC',
  }).format(date);
}

export function formatDateTime(
  isoInstant: string | null | undefined,
  locale: 'fr-FR' | 'en-GB' = activeFormatLocale,
): string {
  if (!isoInstant) {
    return '';
  }
  const parsed = new Date(isoInstant);
  if (Number.isNaN(parsed.getTime())) {
    return isoInstant;
  }
  return new Intl.DateTimeFormat(locale, {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  }).format(parsed);
}

export function formatPrice(
  amount: number,
  currency: string,
  locale: 'fr-FR' | 'en-GB' = activeFormatLocale,
): string {
  try {
    return new Intl.NumberFormat(locale, {
      style: 'currency',
      currency: currency || 'EUR',
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(amount);
  } catch {
    return `${amount.toFixed(2)} ${currency || 'EUR'}`;
  }
}

const PLACE_NAMES: Readonly<Record<string, string>> = {
  PAR: 'Paris',
  CDG: 'Paris-CDG',
  ORY: 'Paris-Orly',
  BVA: 'Beauvais',
  LON: 'Londres',
  LHR: 'Londres-Heathrow',
  LGW: 'Londres-Gatwick',
  STN: 'Londres-Stansted',
  LTN: 'Londres-Luton',
  LIS: 'Lisbonne',
  OPO: 'Porto',
  BRU: 'Bruxelles',
  AMS: 'Amsterdam',
  MAD: 'Madrid',
  BCN: 'Barcelone',
  ROM: 'Rome',
  FCO: 'Rome-Fiumicino',
  MIL: 'Milan',
  MXP: 'Milan-Malpensa',
  LIN: 'Milan-Linate',
  FRA: 'Francfort',
  MUC: 'Munich',
  BER: 'Berlin',
  GVA: 'Genève',
  ZRH: 'Zurich',
  VIE: 'Vienne',
  DUB: 'Dublin',
  PRG: 'Prague',
  CPH: 'Copenhague',
  LYS: 'Lyon',
  MRS: 'Marseille',
  NCE: 'Nice',
  TLS: 'Toulouse',
  BOD: 'Bordeaux',
  NTE: 'Nantes',
  LIL: 'Lille',
  SXB: 'Strasbourg',
  LDE: 'Tarbes / Lourdes',
  BIQ: 'Biarritz',
  MPL: 'Montpellier',
  RNS: 'Rennes',
  CIA: 'Rome-Ciampino',
  NYC: 'New York',
  JFK: 'New York-JFK',
  EWR: 'New York-Newark',
  DXB: 'Dubaï',
  IST: 'Istanbul',
  ATH: 'Athènes',
  RAK: 'Marrakech',
  PVD: 'Providence',
  RAI: 'Praia',
};

const PLACE_NAMES_EN: Readonly<Record<string, string>> = {
  LON: 'London',
  LHR: 'London Heathrow',
  LGW: 'London Gatwick',
  STN: 'London Stansted',
  LTN: 'London Luton',
  LIS: 'Lisbon',
  BRU: 'Brussels',
  BCN: 'Barcelona',
  FRA: 'Frankfurt',
  GVA: 'Geneva',
  VIE: 'Vienna',
  CPH: 'Copenhagen',
  DXB: 'Dubai',
  ATH: 'Athens',
  RAK: 'Marrakech',
};

const dynamicPlaceNames = new Map<string, string>();

export function registerPlaceName(code: string | null | undefined, name: string | null | undefined): void {
  if (!code || !name) {
    return;
  }
  const normalized = code.trim().toUpperCase();
  if (/^[A-Z]{3}$/.test(normalized) && !PLACE_NAMES[normalized]) {
    dynamicPlaceNames.set(normalized, name.trim());
  }
}

export function formatPlaceLabel(
  code: string | null | undefined,
  locale: 'fr-FR' | 'en-GB' = activeFormatLocale,
): string {
  if (!code) {
    return '';
  }
  const normalized = code.trim().toUpperCase();
  const localized = locale === 'en-GB' ? PLACE_NAMES_EN[normalized] : undefined;
  const name = localized ?? PLACE_NAMES[normalized] ?? dynamicPlaceNames.get(normalized);
  return name ? `${name} (${normalized})` : normalized;
}

export function extractPlaceCode(value: string | null | undefined): string {
  if (!value) {
    return '';
  }
  const trimmed = value.trim();
  const parenMatch = /\(([A-Za-z]{3})\)\s*$/.exec(trimmed);
  if (parenMatch) {
    return parenMatch[1].toUpperCase();
  }
  if (/^[A-Za-z]{3}$/.test(trimmed)) {
    return trimmed.toUpperCase();
  }
  const lower = trimmed.toLowerCase();
  const entry = Object.entries(PLACE_NAMES).find(([, name]) => name.toLowerCase() === lower);
  if (entry) {
    return entry[0];
  }
  for (const [code, name] of dynamicPlaceNames.entries()) {
    if (name.toLowerCase() === lower) {
      return code;
    }
  }
  return trimmed.toUpperCase();
}

export function formatSegmentSchedule(
  departureAt: string | null | undefined,
  arrivalAt: string | null | undefined,
): string {
  if (!departureAt) {
    return '';
  }
  const depDate = formatShortDate(departureAt);
  const depTime = formatTime(departureAt);
  if (!arrivalAt) {
    return `${depDate} · ${depTime}`;
  }
  const arrDate = formatShortDate(arrivalAt);
  const arrTime = formatTime(arrivalAt);
  if (departureAt.slice(0, 10) === arrivalAt.slice(0, 10)) {
    return `${depDate} · ${depTime} → ${arrTime}`;
  }
  return `${depDate} ${depTime} → ${arrDate} ${arrTime}`;
}

export function stopsLabel(stops: number, locale: 'fr-FR' | 'en-GB' = activeFormatLocale): string {
  if (stops <= 0) {
    return 'Direct';
  }
  if (locale === 'en-GB') {
    return stops === 1 ? '1 stop' : `${stops} stops`;
  }
  return stops === 1 ? '1 escale' : `${stops} escales`;
}
