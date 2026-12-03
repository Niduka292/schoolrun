import type { ApiErrorResponse, AuthResponse } from '../types/api';

const BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');

const ACCESS_TOKEN_KEY = 'schoolrun_access_token';
const REFRESH_TOKEN_KEY = 'schoolrun_refresh_token';

export class ApiError extends Error {
  status: number;
  fieldErrors?: Record<string, string> | null;
  path?: string;

  constructor(
    message: string,
    status: number,
    fieldErrors?: Record<string, string> | null,
    path?: string
  ) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
    this.path = path;
  }
}

export function getAccessToken(): string | null {
  return localStorage.getItem(ACCESS_TOKEN_KEY);
}

export function getRefreshToken(): string | null {
  return localStorage.getItem(REFRESH_TOKEN_KEY);
}

export function setTokens(accessToken: string, refreshToken: string): void {
  localStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
  localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
}

export function clearTokens(): void {
  localStorage.removeItem(ACCESS_TOKEN_KEY);
  localStorage.removeItem(REFRESH_TOKEN_KEY);
}

let refreshPromise: Promise<string | null> | null = null;
let onAuthExpiredCallback: (() => void) | null = null;

export function setOnAuthExpired(cb: () => void) {
  onAuthExpiredCallback = cb;
}

async function refreshAccessToken(): Promise<string | null> {
  if (refreshPromise) return refreshPromise;

  const refreshToken = getRefreshToken();
  if (!refreshToken) return null;

  refreshPromise = (async () => {
    try {
      const res = await fetch(`${BASE_URL}/api/v1/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ refreshToken }),
      });

      if (!res.ok) {
        clearTokens();
        onAuthExpiredCallback?.();
        return null;
      }

      const data: AuthResponse = await res.json();
      setTokens(data.accessToken, data.refreshToken);
      return data.accessToken;
    } catch {
      return null;
    } finally {
      refreshPromise = null;
    }
  })();

  return refreshPromise;
}

interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown;
  skipAuth?: boolean;
  _retried?: boolean;
}

export async function apiRequest<T>(
  path: string,
  options: RequestOptions = {}
): Promise<T> {
  const { body, skipAuth = false, _retried = false, headers: customHeaders, ...rest } = options;

  const headers: Record<string, string> = {
    Accept: 'application/json',
    ...(customHeaders as Record<string, string> | undefined),
  };

  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  if (!skipAuth) {
    const token = getAccessToken();
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
  }

  let res: Response;
  try {
    res = await fetch(`${BASE_URL}${path}`, {
      ...rest,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(
      'Unable to reach the SchoolRun server. Make sure the Spring Boot backend is running on port 8080.',
      0
    );
  }

  // Attempt transparent token refresh on 401
  if (res.status === 401 && !skipAuth && !_retried && getRefreshToken()) {
    const newToken = await refreshAccessToken();
    if (newToken) {
      return apiRequest<T>(path, { ...options, _retried: true });
    }
  }

  if (res.status === 204) {
    return undefined as T;
  }

  const contentType = res.headers.get('content-type') || '';
  const isJson = contentType.includes('application/json');

  if (!res.ok) {
    if (isJson) {
      const err: ApiErrorResponse = await res.json().catch(() => ({
        timestamp: new Date().toISOString(),
        status: res.status,
        error: res.statusText,
        message: `Request failed with status ${res.status}`,
        path,
      }));
      throw new ApiError(
        err.message || `Request failed with status ${res.status}`,
        err.status || res.status,
        err.fieldErrors,
        err.path
      );
    }
    throw new ApiError(`Request failed with status ${res.status}`, res.status);
  }

  if (isJson) {
    return (await res.json()) as T;
  }
  return undefined as T;
}
