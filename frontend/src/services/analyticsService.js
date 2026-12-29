import apiClient from './apiClient';

/**
 * Analytics API helpers backed by database-side BigDecimal aggregations.
 */
export async function getIncomeVsExpense({ months, startDate, endDate } = {}, signal) {
  const params = {};
  if (months !== undefined && months !== null) params.months = months;
  if (startDate) params.startDate = startDate;
  if (endDate) params.endDate = endDate;
  const response = await apiClient.get('/v1/analytics/income-vs-expense', { params, signal });
  return response.data;
}

export async function getCategoryBreakdown({ type = 'EXPENSE', startDate, endDate } = {}, signal) {
  const params = { type };
  if (startDate) params.startDate = startDate;
  if (endDate) params.endDate = endDate;
  const response = await apiClient.get('/v1/analytics/category-breakdown', { params, signal });
  return response.data;
}

export async function getSpendingTrends(
  { granularity = 'DAILY', type = 'EXPENSE', startDate, endDate } = {},
  signal
) {
  const params = { granularity, type };
  if (startDate) params.startDate = startDate;
  if (endDate) params.endDate = endDate;
  const response = await apiClient.get('/v1/analytics/spending-trends', { params, signal });
  return response.data;
}

export async function getMonthlySummary({ year, month } = {}, signal) {
  const params = {};
  if (year !== undefined && year !== null) params.year = year;
  if (month !== undefined && month !== null) params.month = month;
  const response = await apiClient.get('/v1/analytics/monthly-summary', { params, signal });
  return response.data;
}

export async function comparePeriods(
  { currentStart, currentEnd, previousStart, previousEnd },
  signal
) {
  const response = await apiClient.get('/v1/analytics/compare', {
    params: { currentStart, currentEnd, previousStart, previousEnd },
    signal,
  });
  return response.data;
}
