import { Injectable, computed, effect, signal } from '@angular/core';
import { setActiveFormatLocale } from '../features/flight-search/flight-format.utils';
import { FR_TRANSLATIONS, Locale, TranslationDictionary, TranslationKey } from './translations';

const STORAGE_KEY = 'tripmint.locale';

@Injectable({ providedIn: 'root' })
export class I18nService {
  readonly locale = signal<Locale>(readStoredLocale());
  readonly isEnglish = computed(() => this.locale() === 'en-GB');
  readonly shortLang = computed(() => (this.locale() === 'en-GB' ? 'EN' : 'FR'));

  private readonly englishDictionary = signal<TranslationDictionary | null>(null);
  private loadPromise: Promise<void> | null = null;

  constructor() {
    effect(() => {
      const current = this.locale();
      setActiveFormatLocale(current);
      if (typeof document !== 'undefined') {
        document.documentElement.lang = current === 'en-GB' ? 'en' : 'fr';
      }
      persistLocale(current);
      if (current === 'en-GB') {
        void this.ensureEnglishLoaded();
      }
    });
  }

  setLocale(next: Locale): void {
    this.locale.set(next);
  }

  toggleLocale(): void {
    this.locale.update((current) => (current === 'fr-FR' ? 'en-GB' : 'fr-FR'));
  }

  async ensureEnglishLoaded(): Promise<void> {
    if (this.englishDictionary()) {
      return;
    }
    if (!this.loadPromise) {
      this.loadPromise = import('./translations.en').then((mod) => {
        this.englishDictionary.set(mod.EN_TRANSLATIONS);
      });
    }
    await this.loadPromise;
  }

  t(key: TranslationKey, params?: Readonly<Record<string, string | number>>): string {
    const dictionary =
      this.locale() === 'en-GB' ? (this.englishDictionary() ?? FR_TRANSLATIONS) : FR_TRANSLATIONS;
    let text = dictionary[key] ?? FR_TRANSLATIONS[key] ?? key;
    if (!params) {
      return text;
    }
    for (const [paramKey, value] of Object.entries(params)) {
      text = text.replaceAll(`{${paramKey}}`, String(value));
    }
    return text;
  }
}

function readStoredLocale(): Locale {
  if (typeof localStorage === 'undefined') {
    return 'fr-FR';
  }
  try {
    const stored = localStorage.getItem(STORAGE_KEY);
    return stored === 'en-GB' ? 'en-GB' : 'fr-FR';
  } catch {
    return 'fr-FR';
  }
}

function persistLocale(locale: Locale): void {
  if (typeof localStorage === 'undefined') {
    return;
  }
  try {
    localStorage.setItem(STORAGE_KEY, locale);
  } catch {
    // Ignore storage errors (private mode / quota).
  }
}
