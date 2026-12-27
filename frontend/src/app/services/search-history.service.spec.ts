import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { SearchHistoryResponse } from '../models/search-history.model';
import { SearchHistoryService } from './search-history.service';

describe('SearchHistoryService', () => {
  let service: SearchHistoryService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(SearchHistoryService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('fetches personal search history entries', () => {
    const mockResponse: SearchHistoryResponse = { entries: [] };
    let actual: SearchHistoryResponse | undefined;

    service.list().subscribe((res) => (actual = res));

    const req = httpMock.expectOne('/api/v1/search-history');
    expect(req.request.method).toBe('GET');
    req.flush(mockResponse);
    expect(actual).toEqual(mockResponse);
  });

  it('deletes a single history entry', () => {
    let completed = false;
    service.delete(12).subscribe(() => (completed = true));

    const req = httpMock.expectOne('/api/v1/search-history/12');
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
    expect(completed).toBe(true);
  });

  it('clears all history entries', () => {
    let completed = false;
    service.clearAll().subscribe(() => (completed = true));

    const req = httpMock.expectOne('/api/v1/search-history');
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
    expect(completed).toBe(true);
  });
});
