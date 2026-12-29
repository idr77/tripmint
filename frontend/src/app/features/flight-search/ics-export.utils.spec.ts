import { describe, expect, it } from 'vitest';
import { buildTripIcs, escapeIcsText, formatIcsDate, formatIcsUtcDateTime } from './ics-export.utils';

describe('ics-export utils', () => {
  it('formats UTC timestamps, all-day dates, and escapes RFC 5545 special chars', () => {
    expect(formatIcsUtcDateTime('2027-05-10T08:15:00Z')).toBe('20270510T081500Z');
    expect(formatIcsDate('2027-05-10')).toBe('20270510');
    expect(escapeIcsText('Paris, Lyon; Nice\nTest\\End')).toBe(
      'Paris\\, Lyon\\; Nice\\nTest\\\\End',
    );
  });

  it('builds a valid CRLF-separated VCALENDAR with transport and stay VEVENTs', () => {
    const ics = buildTripIcs({
      tripId: 'trip-par-lon-1',
      title: 'Paris -> Londres',
      now: new Date('2026-12-29T10:00:00Z'),
      segments: [
        {
          summary: 'Eurostar ES9009 — Paris → Londres',
          departureAt: '2027-05-10T08:15:00Z',
          arrivalAt: '2027-05-10T10:35:00Z',
          originLabel: 'Paris (PAR)',
          destinationLabel: 'Londres (LON)',
          carrier: 'Eurostar',
          serviceNumber: 'ES9009',
          bookingUrl: 'https://www.thetrainline.com/book',
        },
      ],
      stay: {
        propertyName: 'Mint Bloomsbury',
        neighborhood: 'Bloomsbury, London',
        checkInDate: '2027-05-10',
        checkOutDate: '2027-05-14',
        bookingUrl: 'https://www.booking.com/hotel',
      },
    });

    expect(ics).toContain('BEGIN:VCALENDAR\r\nVERSION:2.0\r\n');
    expect(ics).toContain('PRODID:-//TripMint//Travel Itinerary//FR\r\n');
    expect(ics).toContain('DTSTART:20270510T081500Z\r\n');
    expect(ics).toContain('DTEND:20270510T103500Z\r\n');
    expect(ics).toContain('https://www.thetrainline.com/book');
    expect(ics).toContain('DTSTART;VALUE=DATE:20270510\r\n');
    expect(ics).toContain('DTEND;VALUE=DATE:20270514\r\n');
    expect(ics).toContain('Bloomsbury\\, London');
    expect(ics).toContain('END:VCALENDAR\r\n');
  });
});
