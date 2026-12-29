import axios from 'axios';

const baseURL = import.meta.env.VITE_API_BASE_URL || '/api';
const CSRF_COOKIE_NAME = 'XSRF-TOKEN';
const CSRF_HEADER_NAME = 'X-XSRF-TOKEN';
const MUTATING_METHODS = new Set(['post', 'put', 'patch', 'delete']);

let unauthorizedHandler = null;
let csrfPromise = null;

/**
 * Reads a readable cookie value (used strictly for the non-HttpOnly XSRF-TOKEN cookie).
 * Session cookies remain HttpOnly and are never accessible from JavaScript.
 */
export function getCookieValue(name) {
  if (typeof document === 'undefined' || !document.cookie) {
    return null;
  }
  const prefix = `${name}=`;
  const parts = document.cookie.split(';');
  for (const part of parts) {
    const trimmed = part.trim();
    if (trimmed.startsWith(prefix)) {
      return decodeURIComponent(trimmed.slice(prefix.length));
    }
  }
  return null;
}

/**
 * Registers a callback invoked whenever a non-auth-bootstrap API call returns 401.
 */
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

/**
 * Shared Axios client for SpendWise.
 * Uses relative /api by default so Vite proxies requests same-origin in dev,
 * preserving HttpOnly session cookies and SPA CSRF protection without
 * storing any token or session identifier in localStorage/sessionStorage.
 */
const apiClient = axios.create({
  baseURL,
  timeout: 10000,
  withCredentials: true,
  headers: {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  },
});

export async function ensureCsrfToken(forceRefresh = false) {
  const existing = getCookieValue(CSRF_COOKIE_NAME);
  if (existing && !forceRefresh) {
    return existing;
  }
  if (!csrfPromise) {
    csrfPromise = apiClient
      .get('/v1/auth/csrf')
      .then((response) => {
        const cookieToken = getCookieValue(CSRF_COOKIE_NAME);
        return cookieToken || response.data?.csrfToken || null;
      })
      .finally(() => {
        csrfPromise = null;
      });
  }
  return csrfPromise;
}

apiClient.interceptors.request.use(async (config) => {
  const method = (config.method || 'get').toLowerCase();
  if (MUTATING_METHODS.has(method)) {
    let token = getCookieValue(CSRF_COOKIE_NAME);
    if (!token) {
      token = await ensureCsrfToken();
    }
    if (token) {
      config.headers = config.headers || {};
      config.headers[CSRF_HEADER_NAME] = token;
    }
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const requestUrl = error?.config?.url || '';
    const isAuthProbe =
      requestUrl.includes('/v1/auth/login') ||
      requestUrl.includes('/v1/auth/register') ||
      requestUrl.includes('/v1/auth/me') ||
      requestUrl.includes('/v1/auth/csrf');

    if (status === 401 && !isAuthProbe && typeof unauthorizedHandler === 'function') {
      unauthorizedHandler(error);
    }
    return Promise.reject(error);
  }
);

export async function fetchDevStatus(signal) {
  const response = await apiClient.get('/dev/status', { signal });
  return response.data;
}

export default apiClient;
