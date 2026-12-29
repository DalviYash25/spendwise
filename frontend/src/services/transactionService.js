import apiClient, { ensureCsrfToken } from './apiClient';

/**
 * Transaction management API helpers backed by HttpOnly session cookies
 * and Spring Security SPA CSRF protection. Monetary amounts are sent and
 * received as exact two-decimal strings (e.g. "1250.50") per UDD-02.
 */
export async function listTransactions(filters = {}, signal) {
  const params = {};
  const allowedKeys = [
    'page',
    'size',
    'sort',
    'search',
    'type',
    'categoryId',
    'paymentMethod',
    'startDate',
    'endDate',
    'minAmount',
    'maxAmount',
  ];
  for (const key of allowedKeys) {
    const value = filters[key];
    if (value !== undefined && value !== null && value !== '') {
      params[key] = value;
    }
  }
  const response = await apiClient.get('/v1/transactions', { params, signal });
  return response.data;
}

export async function getTransaction(id, signal) {
  const response = await apiClient.get(`/v1/transactions/${id}`, { signal });
  return response.data;
}

export async function createTransaction({
  categoryId,
  type,
  amount,
  title,
  description,
  transactionDate,
  paymentMethod,
}) {
  await ensureCsrfToken();
  const response = await apiClient.post('/v1/transactions', {
    categoryId,
    type,
    amount,
    title,
    description: description || null,
    transactionDate,
    paymentMethod,
  });
  return response.data;
}

export async function updateTransaction(
  id,
  { categoryId, type, amount, title, description, transactionDate, paymentMethod }
) {
  await ensureCsrfToken();
  const response = await apiClient.put(`/v1/transactions/${id}`, {
    categoryId,
    type,
    amount,
    title,
    description: description || null,
    transactionDate,
    paymentMethod,
  });
  return response.data;
}

export async function deleteTransaction(id) {
  await ensureCsrfToken();
  await apiClient.delete(`/v1/transactions/${id}`);
}
