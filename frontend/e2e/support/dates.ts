/** Returns an ISO `YYYY-MM-DD` date relative to today (UTC), matching the Angular form defaults. */
export function isoDateInDays(daysFromToday: number): string {
  const date = new Date();
  date.setUTCDate(date.getUTCDate() + daysFromToday);
  return date.toISOString().slice(0, 10);
}
