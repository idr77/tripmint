import { TestBed } from '@angular/core/testing';
import {
  formatPlaceLabel,
  formatPrice,
  formatShortDate,
  setActiveFormatLocale,
  stopsLabel,
} from '../features/flight-search/flight-format.utils';
import { I18nService } from './i18n.service';

describe('I18nService & locale formatting', () => {
  beforeEach(() => {
    localStorage.clear();
    setActiveFormatLocale('fr-FR');
    TestBed.configureTestingModule({});
  });

  afterEach(() => {
    localStorage.clear();
    setActiveFormatLocale('fr-FR');
  });

  it('defaults to fr-FR and translates with interpolation', () => {
    const service = TestBed.inject(I18nService);
    expect(service.locale()).toBe('fr-FR');
    expect(service.isEnglish()).toBe(false);
    expect(service.t('nav.search')).toBe('Rechercher');
    expect(service.t('nav.unreadAria', { count: 3 })).toBe('3 alertes non lues');
  });

  it('switches to en-GB, lazy-loads dictionary, persists in localStorage, and updates document lang', async () => {
    const service = TestBed.inject(I18nService);
    service.toggleLocale();
    TestBed.flushEffects();
    await service.ensureEnglishLoaded();

    expect(service.locale()).toBe('en-GB');
    expect(service.isEnglish()).toBe(true);
    expect(service.t('nav.search')).toBe('Search');
    expect(service.t('nav.unreadAria', { count: 2 })).toBe('2 unread alerts');
    expect(localStorage.getItem('tripmint.locale')).toBe('en-GB');
    expect(document.documentElement.lang).toBe('en');
  });

  it('formats dates, prices, stops, and place labels according to active locale', () => {
    expect(formatShortDate('2026-01-11', 'fr-FR')).toContain('janv');
    expect(formatShortDate('2026-01-11', 'en-GB')).toContain('Jan');

    expect(formatPrice(148.5, 'EUR', 'fr-FR')).toContain('148,50');
    expect(formatPrice(148.5, 'EUR', 'en-GB')).toContain('148.50');

    expect(stopsLabel(0, 'fr-FR')).toBe('Direct');
    expect(stopsLabel(1, 'fr-FR')).toBe('1 escale');
    expect(stopsLabel(2, 'fr-FR')).toBe('2 escales');
    expect(stopsLabel(1, 'en-GB')).toBe('1 stop');
    expect(stopsLabel(2, 'en-GB')).toBe('2 stops');

    expect(formatPlaceLabel('LON', 'fr-FR')).toBe('Londres (LON)');
    expect(formatPlaceLabel('LON', 'en-GB')).toBe('London (LON)');
    expect(formatPlaceLabel('LIS', 'en-GB')).toBe('Lisbon (LIS)');
  });
});
