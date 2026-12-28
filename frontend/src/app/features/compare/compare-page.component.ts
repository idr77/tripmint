import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, HostListener, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { ApiError } from '../../models/flight-search.model';
import {
  StayTier,
  StayType,
  TransportMode,
  TripCompareOption,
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
export class ComparePageComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly tripCompareService = inject(TripCompareService);
  private readonly route = inject(ActivatedRoute);

  protected readonly status = signal<CompareStatus>('idle');
  protected readonly response = signal<TripCompareResponse | null>(null);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly selectedOptionId = signal<string | null>(null);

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
    includeBus: this.fb.nonNullable.control(true),
    includeStay: this.fb.nonNullable.control(true),
    stayType: this.fb.nonNullable.control<StayType>('HOTEL'),
    stayTier: this.fb.nonNullable.control<StayTier>('STANDARD'),
    maxBudget: this.fb.control<number | null>(null, [Validators.min(0.01)]),
    sortBy: this.fb.nonNullable.control<TripSortMode>('BALANCED'),
  });

  protected readonly isEmpty = computed(
    () => this.status() === 'success' && (this.response()?.options.length ?? 0) === 0,
  );
  protected readonly selectedOption = computed<TripCompareOption | null>(() => {
    const id = this.selectedOptionId();
    if (!id) {
      return null;
    }
    return this.response()?.options.find((opt) => opt.id === id) ?? null;
  });
  protected readonly dataSourceLabel = computed(() => {
    switch (this.response()?.meta.dataSource) {
      case 'DUFFEL_SANDBOX':
        return 'Duffel Sandbox (vols réels test)';
      case 'HYBRID_DEMO':
        return 'Hybride : Duffel Sandbox + stubs train/séjour';
      default:
        return 'Mode démo simulé (données indicatives)';
    }
  });
  protected readonly formatPrice = formatPrice;
  protected readonly formatDuration = formatDuration;

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    const origin = params.get('origin');
    const destination = params.get('destination');
    const departureDate = params.get('departureDate');
    const returnDate = params.get('returnDate');
    const passengers = params.get('passengers');
    const maxBudget = params.get('maxBudget');

    if (origin) {
      this.form.controls.origin.setValue(origin.toUpperCase());
    }
    if (destination) {
      this.form.controls.destination.setValue(destination.toUpperCase());
    }
    if (departureDate) {
      this.form.controls.departureDate.setValue(departureDate);
    }
    if (returnDate !== null) {
      this.form.controls.returnDate.setValue(returnDate || null);
    }
    if (passengers && Number.isFinite(Number(passengers))) {
      this.form.controls.passengers.setValue(Number(passengers));
    }
    if (maxBudget && Number.isFinite(Number(maxBudget))) {
      this.form.controls.maxBudget.setValue(Number(maxBudget));
    }
  }

  @HostListener('document:keydown.escape')
  protected closeDetail(): void {
    this.selectedOptionId.set(null);
  }

  protected openDetail(option: TripCompareOption): void {
    this.selectedOptionId.set(option.id);
  }

  protected submit(): void {
    const raw = this.form.getRawValue();
    const includeModes: TransportMode[] = [];
    if (raw.includeFlight) {
      includeModes.push('FLIGHT');
    }
    if (raw.includeTrain) {
      includeModes.push('TRAIN');
    }
    if (raw.includeBus) {
      includeModes.push('BUS');
    }
    if (this.form.invalid || includeModes.length === 0) {
      this.form.markAllAsTouched();
      this.errorMessage.set('Sélectionnez au moins un mode de transport et vérifiez les champs.');
      this.status.set('error');
      return;
    }

    this.selectedOptionId.set(null);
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
        stayType: raw.stayType,
        stayTier: raw.stayTier,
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
