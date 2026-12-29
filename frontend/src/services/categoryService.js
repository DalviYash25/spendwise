import apiClient, { ensureCsrfToken } from './apiClient';

/**
 * Category management API helpers backed by HttpOnly session cookies
 * and Spring Security SPA CSRF protection.
 */
export async function listCategories({ type, includeArchived = false } = {}, signal) {
  const params = { includeArchived };
  if (type) {
    params.type = type;
  }
  const response = await apiClient.get('/v1/categories', { params, signal });
  return response.data;
}

export async function getCategory(id, signal) {
  const response = await apiClient.get(`/v1/categories/${id}`, { signal });
  return response.data;
}

export async function createCategory({ name, type, icon, colorHex }) {
  await ensureCsrfToken();
  const response = await apiClient.post('/v1/categories', {
    name,
    type,
    icon,
    colorHex,
  });
  return response.data;
}

export async function updateCategory(id, { name, icon, colorHex }) {
  await ensureCsrfToken();
  const response = await apiClient.put(`/v1/categories/${id}`, {
    name,
    icon,
    colorHex,
  });
  return response.data;
}

export async function archiveCategory(id, archived) {
  await ensureCsrfToken();
  const response = await apiClient.patch(`/v1/categories/${id}/archive`, {
    archived,
  });
  return response.data;
}

export async function deleteCategory(id) {
  await ensureCsrfToken();
  await apiClient.delete(`/v1/categories/${id}`);
}
