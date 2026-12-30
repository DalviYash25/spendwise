import apiClient from './apiClient';

const FILTER_KEYS = [
  'search',
  'type',
  'categoryId',
  'paymentMethod',
  'startDate',
  'endDate',
  'minAmount',
  'maxAmount',
];

function cleanFilters(filters = {}) {
  const params = {};
  for (const key of FILTER_KEYS) {
    const value = filters[key];
    if (value !== undefined && value !== null && value !== '') {
      params[key] = value;
    }
  }
  return params;
}

function extractFilename(contentDisposition, fallback) {
  if (!contentDisposition) {
    return fallback;
  }
  const match = /filename="?([^";]+)"?/i.exec(contentDisposition);
  return match?.[1] || fallback;
}

/**
 * Report and formula-injection-safe CSV download API helpers.
 */
export async function getTransactionReportSummary(filters = {}, signal) {
  const response = await apiClient.get('/v1/reports/transactions/summary', {
    params: cleanFilters(filters),
    signal,
  });
  return response.data;
}

export async function getMonthlyReport({ year, month } = {}, signal) {
  const params = {};
  if (year !== undefined && year !== null) params.year = year;
  if (month !== undefined && month !== null) params.month = month;
  const response = await apiClient.get('/v1/reports/monthly', { params, signal });
  return response.data;
}

export async function exportTransactionsCsv(filters = {}, signal) {
  try {
    const response = await apiClient.get('/v1/reports/transactions/export', {
      params: cleanFilters(filters),
      responseType: 'blob',
      headers: { Accept: 'text/csv' },
      signal,
    });
    const fallback = `spendwise-transactions-${new Date().toISOString().slice(0, 10)}.csv`;
    const filename = extractFilename(response.headers?.['content-disposition'], fallback);
    return { blob: response.data, filename };
  } catch (error) {
    // Axios wraps JSON error bodies as Blobs when responseType is 'blob';
    // parse them so extractApiError displays the real backend ApiError message/code.
    const data = error?.response?.data;
    if (typeof Blob !== 'undefined' && data instanceof Blob) {
      try {
        const text = await data.text();
        error.response.data = JSON.parse(text);
      } catch {
        // Leave original error intact if the body is not valid JSON.
      }
    }
    throw error;
  }
}

export function triggerCsvDownload(blob, filename) {
  const url = window.URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.setAttribute('download', filename);
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(url);
}
