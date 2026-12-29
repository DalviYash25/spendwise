import apiClient, { ensureCsrfToken } from './apiClient';

/**
 * Budget API helpers. Monetary fields remain two-decimal strings (UDD-02)
 * — no authoritative financial calculations are performed in JavaScript floats.
 */
export async function listBudgets({ year, month } = {}, signal) {
  const params = {};
  if (year !== undefined && year !== null) params.year = year;
  if (month !== undefined && month !== null) params.month = month;
  const response = await apiClient.get('/v1/budgets', { params, signal });
  return response.data;
}

export async function getBudget(id, signal) {
  const response = await apiClient.get(`/v1/budgets/${id}`, { signal });
  return response.data;
}

export async function createBudget({ categoryId, budgetYear, budgetMonth, amountLimit }) {
  await ensureCsrfToken();
  const response = await apiClient.post('/v1/budgets', {
    categoryId,
    budgetYear,
    budgetMonth,
    amountLimit,
  });
  return response.data;
}

export async function updateBudget(id, { amountLimit }) {
  await ensureCsrfToken();
  const response = await apiClient.put(`/v1/budgets/${id}`, { amountLimit });
  return response.data;
}

export async function deleteBudget(id) {
  await ensureCsrfToken();
  await apiClient.delete(`/v1/budgets/${id}`);
}

export async function copyBudgets({
  sourceYear,
  sourceMonth,
  targetYear,
  targetMonth,
  overwriteExisting = false,
}) {
  await ensureCsrfToken();
  const response = await apiClient.post('/v1/budgets/copy', {
    sourceYear,
    sourceMonth,
    targetYear,
    targetMonth,
    overwriteExisting,
  });
  return response.data;
}
