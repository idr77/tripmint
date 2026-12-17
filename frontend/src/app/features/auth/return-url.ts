const DEFAULT_RETURN_URL = '/';
const INTERNAL_ORIGIN = 'https://tripmint.internal';

/**
 * Normalizes a post-login/register return URL.
 * Only internal application paths (starting with a single "/") are accepted to prevent
 * open redirects ("//evil.example", "https://evil.example", ...). Falls back to "/".
 */
export function normalizeReturnUrl(raw: string | null | undefined): string {
  if (!raw) {
    return DEFAULT_RETURN_URL;
  }
  const trimmed = raw.trim();
  if (!trimmed.startsWith('/') || trimmed.startsWith('//')) {
    return DEFAULT_RETURN_URL;
  }
  try {
    const parsed = new URL(trimmed, INTERNAL_ORIGIN);
    if (parsed.origin !== INTERNAL_ORIGIN) {
      return DEFAULT_RETURN_URL;
    }
    return `${parsed.pathname}${parsed.search}${parsed.hash}`;
  } catch {
    return DEFAULT_RETURN_URL;
  }
}

/**
 * Builds the optional query params used to carry the current returnUrl between /login and
 * /register. Absent or unsafe values are omitted rather than forwarded.
 */
export function returnUrlQueryParams(raw: string | null | undefined): Record<string, string> {
  if (!raw) {
    return {};
  }
  const normalized = normalizeReturnUrl(raw);
  if (normalized === DEFAULT_RETURN_URL && raw.trim() !== DEFAULT_RETURN_URL) {
    return {};
  }
  return { returnUrl: normalized };
}
