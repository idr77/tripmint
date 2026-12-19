import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LandingPageComponent } from './landing-page.component';

describe('LandingPageComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LandingPageComponent],
      providers: [provideRouter([])],
    }).compileComponents();
  });

  function render(): HTMLElement {
    const fixture = TestBed.createComponent(LandingPageComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('should create the landing page', () => {
    const fixture = TestBed.createComponent(LandingPageComponent);
    fixture.detectChanges();
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('renders the hero pitch and register call to action', () => {
    const host = render();
    expect(host.querySelector('#lp-hero-title')?.textContent).toContain('sous votre budget');
    expect(host.querySelectorAll('a[href="/register"]').length).toBeGreaterThanOrEqual(2);
    expect(host.querySelector('a[href="/search"]')?.textContent).toContain('Rechercher un vol');
  });

  it('links to the existing authentication routes', () => {
    const host = render();
    expect(host.querySelector('a[href="/login"]')?.textContent).toContain('Se connecter');
    expect(host.querySelectorAll('a[href="/register"]').length).toBeGreaterThan(0);
  });

  it('lists the six documented product features', () => {
    const host = render();
    const features = host.querySelectorAll('.lp-feature');
    expect(features.length).toBe(6);
    const text = host.querySelector('#fonctionnalites')?.textContent ?? '';
    expect(text).toContain('Dates flexibles');
    expect(text).toContain('Tendance tarifaire sur 30 jours');
    expect(text).toContain('Alertes de baisse de prix');
  });

  it('presents three pricing plans with a free V2 disclaimer', () => {
    const host = render();
    expect(host.querySelectorAll('.lp-plan').length).toBe(3);
    const pricing = host.querySelector('#tarifs')?.textContent ?? '';
    expect(pricing).toContain('Découverte');
    expect(pricing).toContain('Voyageur');
    expect(pricing).toContain('Plus');
    expect(pricing).toContain('0 €');
    expect(pricing).toContain('4,99 €');
    expect(pricing).toContain('aucun paiement');
  });

  it('exposes an accessible FAQ and in-page navigation', () => {
    const host = render();
    expect(host.querySelectorAll('.lp-faq-item').length).toBeGreaterThanOrEqual(3);
    const footerNav = host.querySelector('footer nav');
    expect(footerNav?.getAttribute('aria-label')).toBeTruthy();
    expect(host.querySelectorAll('section[aria-labelledby]').length).toBeGreaterThanOrEqual(5);
  });
});
