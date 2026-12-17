import { normalizeReturnUrl, returnUrlQueryParams } from './return-url';

describe('return URL normalization', () => {
  it('keeps internal paths with query params and fragments', () => {
    expect(normalizeReturnUrl('/alerts')).toBe('/alerts');
    expect(normalizeReturnUrl('/?mode=fixed&origin=CDG&maxBudget=260')).toBe(
      '/?mode=fixed&origin=CDG&maxBudget=260',
    );
    expect(normalizeReturnUrl('/alerts?unreadOnly=true#top')).toBe(
      '/alerts?unreadOnly=true#top',
    );
  });

  it('falls back to / for missing, relative or external URLs', () => {
    expect(normalizeReturnUrl(null)).toBe('/');
    expect(normalizeReturnUrl(undefined)).toBe('/');
    expect(normalizeReturnUrl('')).toBe('/');
    expect(normalizeReturnUrl('   ')).toBe('/');
    expect(normalizeReturnUrl('alerts')).toBe('/');
    expect(normalizeReturnUrl('//evil.example/phish')).toBe('/');
    expect(normalizeReturnUrl('https://evil.example/phish')).toBe('/');
    expect(normalizeReturnUrl('http://localhost:4200/alerts')).toBe('/');
    expect(normalizeReturnUrl('/\\evil.example')).toBe('/');
    expect(normalizeReturnUrl('javascript:alert(1)')).toBe('/');
  });

  it('forwards only a valid current returnUrl to login/register links', () => {
    expect(returnUrlQueryParams(null)).toEqual({});
    expect(returnUrlQueryParams('')).toEqual({});
    expect(returnUrlQueryParams('https://evil.example')).toEqual({});
    expect(returnUrlQueryParams('//evil.example')).toEqual({});
    expect(returnUrlQueryParams('/alerts')).toEqual({ returnUrl: '/alerts' });
    expect(returnUrlQueryParams('/?mode=fixed&origin=CDG')).toEqual({
      returnUrl: '/?mode=fixed&origin=CDG',
    });
  });
});
