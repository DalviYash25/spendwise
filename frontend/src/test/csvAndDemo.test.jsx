import { describe, expect, it, vi, beforeEach } from 'vitest';
import { act, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { triggerCsvDownload } from '../services/reportService';
import { ThemeProvider } from '../context/ThemeContext';
import { ToastProvider } from '../context/ToastContext';
import { AuthProvider, useAuth } from '../context/AuthContext';
import { LoginPage } from '../pages/LoginPage';

function AuthStateProbe() {
  const { user } = useAuth();
  return <span data-testid="auth-user">{user?.fullName || 'anon'}</span>;
}

let capturedUnauthorizedHandler = null;

vi.mock('../services/apiClient', () => ({
  default: { get: vi.fn(), post: vi.fn(), put: vi.fn(), patch: vi.fn(), delete: vi.fn() },
  ensureCsrfToken: vi.fn().mockResolvedValue('mock-csrf'),
  setUnauthorizedHandler: vi.fn((handler) => {
    capturedUnauthorizedHandler = handler;
  }),
}));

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

describe('CSV download handling', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('creates an object URL, triggers download, and revokes the temporary URL', () => {
    const createObjectURL = vi.fn(() => 'blob:mock-csv');
    const revokeObjectURL = vi.fn();
    window.URL.createObjectURL = createObjectURL;
    window.URL.revokeObjectURL = revokeObjectURL;

    const clickSpy = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    const blob = new Blob(['Date,Title,Amount\n2026-04-01,Test,10.00'], { type: 'text/csv' });

    triggerCsvDownload(blob, 'spendwise-export.csv');

    expect(createObjectURL).toHaveBeenCalledWith(blob);
    expect(clickSpy).toHaveBeenCalledTimes(1);
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:mock-csv');
  });
});

describe('Demo expiration handling', () => {
  beforeEach(() => {
    capturedUnauthorizedHandler = null;
    vi.clearAllMocks();
  });

  it('shows demo-expired notice on LoginPage when a demo session receives 401', async () => {
    getCurrentUser.mockResolvedValue({
      id: 99,
      fullName: 'Demo Visitor',
      email: 'demo@spendwise.local',
      preferredCurrency: 'INR',
      themePreference: 'LIGHT',
      isDemo: true,
    });

    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider>
            <AuthStateProbe />
            <MemoryRouter initialEntries={['/login']}>
              <Routes>
                <Route path="/login" element={<LoginPage />} />
              </Routes>
            </MemoryRouter>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('auth-user')).toHaveTextContent('Demo Visitor');
      expect(typeof capturedUnauthorizedHandler).toBe('function');
    });

    act(() => {
      capturedUnauthorizedHandler({
        response: { status: 401, data: { message: 'Demo session has expired.' } },
      });
    });

    await waitFor(() => {
      expect(screen.getByText(/temporary demo session has expired/i)).toBeInTheDocument();
    });
  });
});
