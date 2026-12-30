import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { TripBoard, TripBoardItem } from '../models/trip-board.model';
import { TripBoardService } from './trip-board.service';

const ITEM: TripBoardItem = {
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
};

const BOARD: TripBoard = {
  id: 1,
  title: 'Week-end à Lisbonne',
  shareToken: 'abc123token',
  createdAt: '2026-12-30T09:55:00Z',
  items: [ITEM],
};

describe('TripBoardService', () => {
  let service: TripBoardService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TripBoardService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('lists user boards', () => {
    let result: readonly TripBoard[] | undefined;
    service.listBoards().subscribe((boards) => (result = boards));

    const req = httpMock.expectOne('/api/v1/boards');
    expect(req.request.method).toBe('GET');
    req.flush([BOARD]);

    expect(result).toEqual([BOARD]);
  });

  it('creates a board', () => {
    let result: TripBoard | undefined;
    service.createBoard({ title: 'Week-end à Lisbonne' }).subscribe((board) => (result = board));

    const req = httpMock.expectOne('/api/v1/boards');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ title: 'Week-end à Lisbonne' });
    req.flush(BOARD);

    expect(result).toEqual(BOARD);
  });

  it('adds an item to a board', () => {
    const payload = {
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
    };
    let result: TripBoardItem | undefined;
    service.addItem(1, payload).subscribe((item) => (result = item));

    const req = httpMock.expectOne('/api/v1/boards/1/items');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(payload);
    req.flush(ITEM);

    expect(result).toEqual(ITEM);
  });

  it('removes an item from a board', () => {
    let completed = false;
    service.removeItem(1, 10).subscribe({ next: () => (completed = true) });

    const req = httpMock.expectOne('/api/v1/boards/1/items/10');
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });

    expect(completed).toBe(true);
  });

  it('deletes a board', () => {
    let completed = false;
    service.deleteBoard(1).subscribe({ next: () => (completed = true) });

    const req = httpMock.expectOne('/api/v1/boards/1');
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });

    expect(completed).toBe(true);
  });

  it('fetches a public board with an encoded share token', () => {
    let result: TripBoard | undefined;
    service.getPublicBoard('abc/123 token').subscribe((board) => (result = board));

    const req = httpMock.expectOne('/api/v1/boards/public/abc%2F123%20token');
    expect(req.request.method).toBe('GET');
    req.flush(BOARD);

    expect(result).toEqual(BOARD);
  });
});
