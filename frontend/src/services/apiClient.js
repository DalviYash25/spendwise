import axios from 'axios';

const baseURL = import.meta.env.VITE_API_BASE_URL || '/api';

/**
 * Shared Axios client for SpendWise.
 * Uses relative /api by default so Vite proxies requests same-origin in dev,
 * supporting cookie-based sessions and CSRF tokens in Phase 4+.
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

export async function fetchDevStatus(signal) {
  const response = await apiClient.get('/dev/status', { signal });
  return response.data;
}

export default apiClient;
