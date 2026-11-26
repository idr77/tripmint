import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

const IATA_PATTERN = /^[A-Za-z]{3}$/;

export function iataCodeValidator(): ValidatorFn {
  return (control: AbstractControl<string | null>): ValidationErrors | null => {
    const raw = control.value?.trim() ?? '';
    if (!raw) {
      return null;
    }
    return IATA_PATTERN.test(raw) ? null : { iataCode: true };
  };
}

export function flightSearchCrossFieldValidator(todayIsoProvider: () => string = todayUtcIso): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const origin = (group.get('origin')?.value as string | null)?.trim().toUpperCase() ?? '';
    const destination = (group.get('destination')?.value as string | null)?.trim().toUpperCase() ?? '';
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

export function todayUtcIso(): string {
  return new Date().toISOString().slice(0, 10);
}

export function addDaysIso(daysFromToday: number): string {
  const date = new Date();
  date.setUTCDate(date.getUTCDate() + daysFromToday);
  return date.toISOString().slice(0, 10);
}
