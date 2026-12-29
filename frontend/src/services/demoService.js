import apiClient, { ensureCsrfToken } from './apiClient';

/**
 * Isolated per-visitor demo session helpers (UDD-04).
 */
export async function startDemoSession() {
  await ensureCsrfToken();
  const response = await apiClient.post('/v1/auth/demo');
  return response.data;
}

export async function resetDemoData() {
  await ensureCsrfToken();
  const response = await apiClient.post('/v1/demo/reset');
  return response.data;
}
