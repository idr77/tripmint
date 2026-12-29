import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiError } from '../../models/flight-search.model';
import {
  TransportMode,
  TripCompareResponse,
  TripSortMode,
} from '../../models/trip-compare.model';
import { TripCompareService } from '../../services/trip-compare.service';
import { formatDuration, formatPrice } from '../flight-search/flight-format.utils';

type CompareStatus = 'idle' | 'loading' | 'success' | 'error';

function futureIsoDate(daysFromToday: number): string {
  const d = new Date();
  d.setUTCDate(d.getUTCDate() + daysFromToday);
  return d.toISOString().slice(0, 10);
}

@Component({
  selector: 'app-compare-page',
  imports: [ReactiveFormsModule],
  templateUrl: './compare-page.component.html',
  styleUrl: './compare-page.component.scss',
})
export class ComparePageComponent {
  private readonly fb = inject(FormBuilder);
  private readonly tripCompareService = inject(TripCompareService);

  protected readonly status = signal<CompareStatus>('idle');
  protected readonly response = signal<TripCompareResponse | null>(null);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly form = this.fb.group({
    origin: this.fb.nonNullable.control('PAR', [
      Validators.required,
      Validators.pattern(/^[A-Za-z]{3}$/),
    ]),
    destination: this.fb.nonNullable.control('LON', [
      Validators.required,
      Validators.pattern(/^[A-Za-z]{3}$/),
    ]),
    departureDate: this.fb.nonNullable.control(futureIsoDate(21), [Validators.required]),
    returnDate: this.fb.control<string | null>(futureIsoDate(25)),
    passengers: this.fb.nonNullable.control(1, [Validators.required, Validators.min(1), Validators.max(9)]),
    includeFlight: this.fb.nonNullable.control(true),
    includeTrain: this.fb.nonNullable.control(true),
    includeStay: this.fb.nonNullable.control(true),
    maxBudget: this.fb.control<number | null>(null, [Validators.min(0.01)]),
    sortBy: this.fb.nonNullable.control<TripSortMode>('BALANCED'),
  });

  protected readonly isEmpty = computed(
    () => this.status() === 'success' && (this.response()?.options.length ?? 0) === 0,
  );
  protected readonly formatPrice = formatPrice;
  protected readonly formatDuration = formatDuration;

  protected submit(): void {
    const raw = this.form.getRawValue();
    const includeModes: TransportMode[] = [];
    if (raw.includeFlight) {
      includeModes.push('FLIGHT');
    }
    if (raw.includeTrain) {
      includeModes.push('TRAIN');
    }
    if (this.form.invalid || includeModes.length === 0) {
      this.form.markAllAsTouched();
      this.errorMessage.set('Sélectionnez au moins un mode de transport et vérifiez les champs.');
      this.status.set('error');
      return;
    }

    this.status.set('loading');
    this.errorMessage.set(null);
    this.tripCompareService
      .compare({
        origin: raw.origin.trim().toUpperCase(),
        destination: raw.destination.trim().toUpperCase(),
        departureDate: raw.departureDate,
        returnDate: raw.returnDate || null,
        passengers: raw.passengers,
        includeModes,
        includeStay: raw.includeStay,
        maxBudget: raw.maxBudget,
        sortBy: raw.sortBy,
      })
      .subscribe({
        next: (response) => {
          this.response.set(response);
          this.status.set('success');
        },
        error: (err: unknown) => {
          this.errorMessage.set(
            this.toErrorMessage(err, 'Impossible de comparer les options de voyage.'),
          );
          this.status.set('error');
        },
      });
  }

  private toErrorMessage(err: unknown, fallback: string): string {
    if (err instanceof HttpErrorResponse) {
      const body = err.error as Partial<ApiError> | null;
      if (body?.message) {
        return body.message;
      }
    }
    return fallback;
  }
}
