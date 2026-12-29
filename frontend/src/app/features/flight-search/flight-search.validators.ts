import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { extractPlaceCode } from './flight-format.utils';

const IATA_PATTERN = /^[A-Za-z]{3}$/;

export function iataCodeValidator(): ValidatorFn {
  return (control: AbstractControl<string | null>): ValidationErrors | null => {
    const raw = control.value?.trim() ?? '';
    if (!raw) {
      return null;
    }
    return IATA_PATTERN.test(extractPlaceCode(raw)) ? null : { iataCode: true };
  };
}

export function nonBlankValidator(): ValidatorFn {
  return (control: AbstractControl<string | null>): ValidationErrors | null => {
    const value = control.value;
    if (value === null || value === undefined) {
      return null;
    }
    return value.trim().length > 0 ? null : { blank: true };
  };
}

export function flightSearchCrossFieldValidator(todayIsoProvider: () => string = todayUtcIso): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const origin = extractPlaceCode(group.get('origin')?.value as string | null);
    const destination = extractPlaceCode(group.get('destination')?.value as string | null);
    const departureDate = (group.get('departureDate')?.value as string | null)?.trim() ?? '';
    const returnDate = (group.get('returnDate')?.value as string | null)?.trim() ?? '';

    const errors: ValidationErrors = {};

    if (origin.length === 3 && destination.length === 3 && origin === destination) {
      errors['sameAirport'] = true;
    }

    if (departureDate && departureDate < todayIsoProvider()) {
      errors['departureInPast'] = true;
    }

    if (departureDate && returnDate && returnDate < departureDate) {
      errors['returnBeforeDeparture'] = true;
    }

    return Object.keys(errors).length > 0 ? errors : null;
  };
}

export const MAX_FLEXIBLE_SLOTS = 7;

export interface FlexibleSlotPreview {
  readonly count: number;
  readonly firstDeparture: string;
  readonly firstReturn: string | null;
  readonly lastDeparture: string;
  readonly lastReturn: string | null;
}

export function computeFlexibleSlotPreview(
  windowStartDate: string | null | undefined,
  windowEndDate: string | null | undefined,
  stayDurationDays: number | null | undefined,
): FlexibleSlotPreview | null {
  const start = windowStartDate?.trim() ?? '';
  const end = windowEndDate?.trim() ?? '';
  if (!start || !end) {
    return null;
  }

  const spanDays = diffIsoDays(start, end);
  if (spanDays === null || spanDays < 0) {
    return null;
  }

  const stay =
    stayDurationDays === null || stayDurationDays === undefined || `${stayDurationDays}` === ''
      ? null
      : Number(stayDurationDays);
  if (stay !== null && (!Number.isInteger(stay) || stay < 1)) {
    return null;
  }

  const count = spanDays - (stay ?? 0) + 1;
  if (count < 1) {
    return {
      count: 0,
      firstDeparture: start,
      firstReturn: stay !== null ? addDaysToIso(start, stay) : null,
      lastDeparture: start,
      lastReturn: stay !== null ? addDaysToIso(start, stay) : null,
    };
  }

  const lastDeparture = addDaysToIso(start, count - 1);
  return {
    count,
    firstDeparture: start,
    firstReturn: stay !== null ? addDaysToIso(start, stay) : null,
    lastDeparture,
    lastReturn: stay !== null ? addDaysToIso(lastDeparture, stay) : null,
  };
}

export function flexibleSearchCrossFieldValidator(
  todayIsoProvider: () => string = todayUtcIso,
  maxSlots: number = MAX_FLEXIBLE_SLOTS,
): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const origin = extractPlaceCode(group.get('origin')?.value as string | null);
    const destination = extractPlaceCode(group.get('destination')?.value as string | null);
    const windowStartDate = (group.get('windowStartDate')?.value as string | null)?.trim() ?? '';
    const windowEndDate = (group.get('windowEndDate')?.value as string | null)?.trim() ?? '';
    const rawStay = group.get('stayDurationDays')?.value as number | string | null | undefined;
    const stayDurationDays =
      rawStay === null || rawStay === undefined || rawStay === '' ? null : Number(rawStay);

    const errors: ValidationErrors = {};

    if (origin.length === 3 && destination.length === 3 && origin === destination) {
      errors['sameAirport'] = true;
    }

    if (windowStartDate && windowStartDate < todayIsoProvider()) {
      errors['windowStartInPast'] = true;
    }

    if (windowStartDate && windowEndDate) {
      if (windowEndDate < windowStartDate) {
        errors['windowEndBeforeStart'] = true;
      } else if (stayDurationDays === null || (Number.isInteger(stayDurationDays) && stayDurationDays >= 1)) {
        const preview = computeFlexibleSlotPreview(windowStartDate, windowEndDate, stayDurationDays);
        if (preview) {
          if (preview.count < 1) {
            errors['stayExceedsWindow'] = true;
          } else if (preview.count > maxSlots) {
            errors['tooManySlots'] = { actual: preview.count, max: maxSlots };
          }
        }
      }
    }

    return Object.keys(errors).length > 0 ? errors : null;
  };
}

export function todayUtcIso(): string {
  return new Date().toISOString().slice(0, 10);
}

export function addDaysIso(daysFromToday: number): string {
  const date = new Date();
  date.setUTCDate(date.getUTCDate() + daysFromToday);
  return date.toISOString().slice(0, 10);
}

export function addDaysToIso(isoDate: string, daysToAdd: number): string {
  const parts = isoDate.split('-').map(Number);
  if (parts.length !== 3 || parts.some(Number.isNaN)) {
    return isoDate;
  }
  const date = new Date(Date.UTC(parts[0], parts[1] - 1, parts[2] + daysToAdd));
  return date.toISOString().slice(0, 10);
}

function diffIsoDays(startIso: string, endIso: string): number | null {
  const startParts = startIso.split('-').map(Number);
  const endParts = endIso.split('-').map(Number);
  if (
    startParts.length !== 3 ||
    endParts.length !== 3 ||
    startParts.some(Number.isNaN) ||
    endParts.some(Number.isNaN)
  ) {
    return null;
  }
  const startUtc = Date.UTC(startParts[0], startParts[1] - 1, startParts[2]);
  const endUtc = Date.UTC(endParts[0], endParts[1] - 1, endParts[2]);
  return Math.round((endUtc - startUtc) / 86_400_000);
}
