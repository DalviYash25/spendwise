import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { ThemeProvider } from '../context/ThemeContext';
import { ToastProvider } from '../context/ToastContext';
import { AuthProvider, useAuth } from '../context/AuthContext';
import { ProtectedRoute } from '../components/routing/ProtectedRoute';

function CurrencyProbe() {
  const { currency, preferredCurrency } = useAuth();
  return (
    <div>
      <span data-testid="ledger-currency">{currency}</span>
      <span data-testid="pref-currency">{preferredCurrency}</span>
    </div>
  );
}

vi.mock('../services/authService', () => ({
  getCurrentUser: vi.fn(),
  loginUser: vi.fn(),
  logoutUser: vi.fn(),
  registerUser: vi.fn(),
}));

vi.mock('../services/demoService', () => ({
  startDemoSession: vi.fn(),
  resetDemoData: vi.fn(),
}));

import { getCurrentUser } from '../services/authService';

function renderWithAuth(initialPath = '/dashboard') {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={[initialPath]}>
            <Routes>
              <Route path="/login" element={<div>Login Screen</div>} />
              <Route
                path="/dashboard"
                element={
                  <ProtectedRoute>
                    <div>Protected Dashboard</div>
                  </ProtectedRoute>
                }
              />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ToastProvider>
    </ThemeProvider>
  );
}

describe('Authentication restoration and protected routes', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.localStorage.clear();
  });

  it('restores authenticated user from /auth/me without storing auth tokens in localStorage', async () => {
    getCurrentUser.mockResolvedValue({
      id: 1,
      fullName: 'Asha Patel',
      email: 'asha@example.com',
      preferredCurrency: 'INR',
      themePreference: 'DARK',
      isDemo: false,
    });

    renderWithAuth('/dashboard');

    await waitFor(() => {
      expect(screen.getByText('Protected Dashboard')).toBeInTheDocument();
      expect(document.documentElement.dataset.theme).toBe('dark');
    });
    // Only UI theme preference may exist in localStorage; zero auth/session tokens.
    expect(window.localStorage.getItem('spendwise_theme')).toBe('DARK');
    expect(Object.keys(window.localStorage)).toEqual(['spendwise_theme']);
  });

  it('redirects unauthenticated visitors from protected routes to /login', async () => {
    getCurrentUser.mockRejectedValue({ response: { status: 401 } });

    renderWithAuth('/dashboard');

    await waitFor(() => {
      expect(screen.getByText('Login Screen')).toBeInTheDocument();
    });
    expect(screen.queryByText('Protected Dashboard')).not.toBeInTheDocument();
  });

  it('keeps ledger currency pinned to INR even if stored preferredCurrency is USD', async () => {
    getCurrentUser.mockResolvedValue({
      id: 2,
      fullName: 'Ravi Kumar',
      email: 'ravi@example.com',
      preferredCurrency: 'USD',
      themePreference: 'LIGHT',
      isDemo: false,
    });

    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider>
            <CurrencyProbe />
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('ledger-currency')).toHaveTextContent('INR');
      expect(screen.getByTestId('pref-currency')).toHaveTextContent('USD');
    });
  });
});
