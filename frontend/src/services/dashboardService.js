import apiClient from './apiClient';

/**
 * Dashboard summary API helper. Returns server-computed exact BigDecimal
 * totals as two-decimal JSON strings.
 */
export async function getDashboardSummary({ year, month, recentLimit = 5 } = {}, signal) {
  const params = { recentLimit };
  if (year !== undefined && year !== null) params.year = year;
  if (month !== undefined && month !== null) params.month = month;
  const response = await apiClient.get('/v1/dashboard/summary', { params, signal });
  return response.data;
}
