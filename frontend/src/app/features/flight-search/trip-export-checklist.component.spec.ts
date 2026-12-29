import { ComponentFixture, TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { TripExportChecklistComponent } from './trip-export-checklist.component';

describe('TripExportChecklistComponent', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('persists checked items in localStorage and triggers .ics download', async () => {
    const clickSpy = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
    const originalCreateObjectURL = URL.createObjectURL;
    const originalRevokeObjectURL = URL.revokeObjectURL;
    const createUrlMock = vi.fn(() => 'blob:tripmint-test');
    const revokeUrlMock = vi.fn();
    URL.createObjectURL = createUrlMock;
    URL.revokeObjectURL = revokeUrlMock;

    try {
      await TestBed.configureTestingModule({
        imports: [TripExportChecklistComponent],
      }).compileComponents();

      const fixture: ComponentFixture<TripExportChecklistComponent> = TestBed.createComponent(
        TripExportChecklistComponent,
      );
      fixture.componentRef.setInput('tripId', 'flight-cdg-lis');
      fixture.componentRef.setInput('title', 'Air France CDG-LIS');
      fixture.componentRef.setInput('mode', 'FLIGHT');
      fixture.componentRef.setInput('segments', [
        {
          summary: 'AF1234',
          departureAt: '2027-06-01T10:00:00Z',
          arrivalAt: '2027-06-01T12:30:00Z',
          originLabel: 'Paris (CDG)',
          destinationLabel: 'Lisbonne (LIS)',
          carrier: 'Air France',
          serviceNumber: 'AF1234',
        },
      ]);
      fixture.componentRef.setInput('hasAirportTransfer', true);
      fixture.detectChanges();

      const el = fixture.nativeElement as HTMLElement;
      const checkboxes = el.querySelectorAll<HTMLInputElement>('input[type="checkbox"]');
      expect(checkboxes.length).toBe(5);
      expect(el.textContent).toContain('0 / 5 prêts');

      checkboxes[0].click();
      fixture.detectChanges();
      expect(el.textContent).toContain('1 / 5 prêts');
      expect(JSON.parse(localStorage.getItem('tripmint.checklist.flight-cdg-lis') ?? '[]')).toEqual([
        'id',
      ]);

      el.querySelector<HTMLButtonElement>('.export-btn')?.click();
      fixture.detectChanges();
      expect(createUrlMock).toHaveBeenCalledTimes(1);
      expect(clickSpy).toHaveBeenCalledTimes(1);
      expect(revokeUrlMock).toHaveBeenCalledWith('blob:tripmint-test');
      expect(el.textContent).toContain('Fichier calendrier .ics téléchargé.');
    } finally {
      clickSpy.mockRestore();
      URL.createObjectURL = originalCreateObjectURL;
      URL.revokeObjectURL = originalRevokeObjectURL;
    }
  });
});
