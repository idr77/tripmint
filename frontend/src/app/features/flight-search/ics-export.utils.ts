export interface CalendarSegmentInput {
  readonly summary: string;
  readonly departureAt: string;
  readonly arrivalAt: string;
  readonly originLabel: string;
  readonly destinationLabel: string;
  readonly carrier: string;
  readonly serviceNumber: string;
  readonly bookingUrl?: string | null;
}

export interface CalendarStayInput {
  readonly propertyName: string;
  readonly neighborhood: string;
  readonly checkInDate: string;
  readonly checkOutDate: string;
  readonly bookingUrl?: string | null;
}

export interface BuildTripIcsParams {
  readonly tripId: string;
  readonly title: string;
  readonly segments: readonly CalendarSegmentInput[];
  readonly stay?: CalendarStayInput | null;
  readonly bookingUrl?: string | null;
  readonly now?: Date;
}

function pad2(n: number): string {
  return String(n).padStart(2, '0');
}

export function formatIcsUtcDateTime(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return '19700101T000000Z';
  }
  return (
    `${date.getUTCFullYear()}${pad2(date.getUTCMonth() + 1)}${pad2(date.getUTCDate())}` +
    `T${pad2(date.getUTCHours())}${pad2(date.getUTCMinutes())}${pad2(date.getUTCSeconds())}Z`
  );
}

export function formatIcsDate(isoDate: string): string {
  const clean = isoDate.slice(0, 10).replaceAll('-', '');
  return /^\d{8}$/.test(clean) ? clean : '19700101';
}

export function escapeIcsText(value: string): string {
  return value
    .replaceAll('\\', '\\\\')
    .replaceAll(';', '\\;')
    .replaceAll(',', '\\,')
    .replaceAll('\r\n', '\\n')
    .replaceAll('\n', '\\n')
    .replaceAll('\r', '\\n');
}

/**
 * Generates an RFC 5545 compliant .ics calendar payload with CRLF line endings
 * containing one VEVENT per transport segment plus an optional all-day stay VEVENT.
 */
export function buildTripIcs(params: BuildTripIcsParams): string {
  const dtStamp = formatIcsUtcDateTime((params.now ?? new Date()).toISOString());
  const safeTripId = params.tripId.replace(/[^a-zA-Z0-9_-]/g, '-');
  const lines: string[] = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//TripMint//Travel Itinerary//FR',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
    `X-WR-CALNAME:${escapeIcsText(params.title)}`,
  ];

  params.segments.forEach((seg, index) => {
    const descParts = [`${seg.carrier} ${seg.serviceNumber}`.trim()];
    const url = seg.bookingUrl ?? params.bookingUrl ?? null;
    if (url) {
      descParts.push(`Réservation: ${url}`);
    }
    lines.push(
      'BEGIN:VEVENT',
      `UID:${safeTripId}-seg-${index}@tripmint.local`,
      `DTSTAMP:${dtStamp}`,
      `DTSTART:${formatIcsUtcDateTime(seg.departureAt)}`,
      `DTEND:${formatIcsUtcDateTime(seg.arrivalAt)}`,
      `SUMMARY:${escapeIcsText(seg.summary)}`,
      `LOCATION:${escapeIcsText(`${seg.originLabel} -> ${seg.destinationLabel}`)}`,
      `DESCRIPTION:${escapeIcsText(descParts.join('\n'))}`,
      'END:VEVENT',
    );
  });

  if (params.stay) {
    const stay = params.stay;
    const descParts = [`Hébergement: ${stay.propertyName} (${stay.neighborhood})`];
    if (stay.bookingUrl) {
      descParts.push(`Réservation: ${stay.bookingUrl}`);
    }
    lines.push(
      'BEGIN:VEVENT',
      `UID:${safeTripId}-stay@tripmint.local`,
      `DTSTAMP:${dtStamp}`,
      `DTSTART;VALUE=DATE:${formatIcsDate(stay.checkInDate)}`,
      `DTEND;VALUE=DATE:${formatIcsDate(stay.checkOutDate)}`,
      `SUMMARY:${escapeIcsText(`Séjour — ${stay.propertyName}`)}`,
      `LOCATION:${escapeIcsText(stay.neighborhood)}`,
      `DESCRIPTION:${escapeIcsText(descParts.join('\n'))}`,
      'END:VEVENT',
    );
  }

  lines.push('END:VCALENDAR', '');
  return lines.join('\r\n');
}

export function downloadIcsFile(filename: string, content: string): void {
  if (typeof document === 'undefined' || typeof URL === 'undefined' || !URL.createObjectURL) {
    return;
  }
  const blob = new Blob([content], { type: 'text/calendar;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename.endsWith('.ics') ? filename : `${filename}.ics`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}
