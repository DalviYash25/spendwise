import apiClient, { ensureCsrfToken } from './apiClient';

/**
 * Auth and profile API helpers backed by HttpOnly session cookies and
 * Spring Security SPA CSRF tokens. No tokens are stored in Web Storage.
 */
export async function fetchCsrfToken(forceRefresh = false) {
  return ensureCsrfToken(forceRefresh);
}

export async function registerUser({ fullName, email, password }) {
  await ensureCsrfToken();
  const response = await apiClient.post('/v1/auth/register', {
    fullName,
    email,
    password,
  });
  return response.data;
}

export async function loginUser({ email, password }) {
  await ensureCsrfToken();
  const response = await apiClient.post('/v1/auth/login', {
    email,
    password,
  });
  return response.data;
}

export async function logoutUser() {
  await ensureCsrfToken();
  await apiClient.post('/v1/auth/logout');
}

export async function getCurrentUser(signal) {
  const response = await apiClient.get('/v1/auth/me', { signal });
  return response.data;
}

export async function getProfile(signal) {
  const response = await apiClient.get('/v1/profile', { signal });
  return response.data;
}

export async function updateProfile({
  fullName,
  preferredCurrency,
  themePreference,
  budgetAlertThresholdPct,
}) {
  await ensureCsrfToken();
  const response = await apiClient.put('/v1/profile', {
    fullName,
    preferredCurrency,
    themePreference,
    budgetAlertThresholdPct,
  });
  return response.data;
}

export async function changePassword({ currentPassword, newPassword, confirmPassword }) {
  await ensureCsrfToken();
  await apiClient.put('/v1/profile/password', {
    currentPassword,
    newPassword,
    confirmPassword,
  });
}
