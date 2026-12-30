import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TripBoard } from '../../models/trip-board.model';
import { TripBoardPageComponent } from './trip-board-page.component';

const STORED_USER = {
  id: 1,
  email: 'alice@tripmint.dev',
  displayName: 'Alice',
  role: 'USER',
  createdAt: '2026-12-30T10:00:00Z',
};

const SAMPLE_BOARD: TripBoard = {
  id: 1,
  title: 'Week-end à Lisbonne',
  shareToken: 'sharetoken123',
  createdAt: '2026-12-30T09:50:00Z',
  items: [
    {
      id: 10,
      label: 'Vol direct TAP',
      mode: 'FLIGHT',
      origin: 'PAR',
      destination: 'LIS',
      departureDate: '2027-05-12',
      returnDate: '2027-05-16',
      carrierName: 'TAP Air Portugal',
      totalPrice: 189.5,
      currency: 'EUR',
      durationMinutes: 155,
      stops: 0,
      co2Kg: 112.4,
      bookingUrl: 'https://example.com/book',
      createdAt: '2026-12-30T10:00:00Z',
    },
  ],
};

describe('TripBoardPageComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    localStorage.setItem('tripmint.accessToken', 'header.payload.signature');
    localStorage.setItem('tripmint.currentUser', JSON.stringify(STORED_USER));
    await TestBed.configureTestingModule({
      imports: [TripBoardPageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  function createLoaded(boards: readonly TripBoard[]): ComponentFixture<TripBoardPageComponent> {
    const fixture = TestBed.createComponent(TripBoardPageComponent);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/boards').flush(boards);
    fixture.detectChanges();
    return fixture;
  }

  it('loads and renders boards with side-by-side comparison table', () => {
    const fixture = createLoaded([SAMPLE_BOARD]);
    const host = fixture.nativeElement as HTMLElement;
    const text = host.textContent ?? '';

    expect(host.querySelectorAll('.board-card').length).toBe(1);
    expect(text).toContain('Week-end à Lisbonne');
    expect(text).toContain('Vol direct TAP');
    expect(text).toContain('TAP Air Portugal');
    expect(text).toContain('Paris (PAR) → Lisbonne (LIS)');
    expect(text).toContain('189,50');
    expect(text).toContain('2h 35');
    expect(text).toContain('112.4 kg');
  });

  it('creates a new board via the form and prepends it', () => {
    const fixture = createLoaded([]);
    const host = fixture.nativeElement as HTMLElement;
    const input = host.querySelector('.title-input') as HTMLInputElement;
    input.value = 'Rome en octobre';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    (host.querySelector('.create-form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/v1/boards');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ title: 'Rome en octobre' });
    req.flush({ ...SAMPLE_BOARD, id: 2, title: 'Rome en octobre', items: [] });
    fixture.detectChanges();

    expect(host.querySelectorAll('.board-card').length).toBe(1);
    expect(host.textContent).toContain('Rome en octobre');
  });

  it('removes an item from a board', () => {
    const fixture = createLoaded([SAMPLE_BOARD]);
    const host = fixture.nativeElement as HTMLElement;

    (host.querySelector('.remove-item-btn') as HTMLButtonElement).click();
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/v1/boards/1/items/10');
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(host.querySelectorAll('tbody tr').length).toBe(0);
    expect(host.textContent).toContain('Ce tableau est vide.');
  });

  it('shows an error state when loading boards fails and retries', () => {
    const fixture = TestBed.createComponent(TripBoardPageComponent);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/boards').flush(
      {
        timestamp: '2026-12-30T10:00:00Z',
        status: 500,
        error: 'Internal Server Error',
        message: 'Service temporarily unavailable',
        path: '/api/v1/boards',
        fieldErrors: {},
      },
      { status: 500, statusText: 'Server Error' },
    );
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.querySelector('.state-error')).not.toBeNull();
    expect(host.textContent).toContain('Service temporarily unavailable');

    (host.querySelector('.state-error button') as HTMLButtonElement).click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/boards').flush([SAMPLE_BOARD]);
    fixture.detectChanges();

    expect(host.querySelectorAll('.board-card').length).toBe(1);
  });
});
