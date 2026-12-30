import { describe, expect, it, vi, beforeEach, afterEach } from 'vitest';
import { act, render, screen, waitFor, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { ThemeProvider } from '../context/ThemeContext';
import { ToastProvider } from '../context/ToastContext';
import { AuthProvider, useAuth } from '../context/AuthContext';
import { TransactionsPage } from '../pages/TransactionsPage';
import { ReportsPage } from '../pages/ReportsPage';
import { extractApiError } from '../utils/errorUtils';

vi.mock('../services/apiClient', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    patch: vi.fn(),
    delete: vi.fn(),
  },
  ensureCsrfToken: vi.fn().mockResolvedValue('mock-csrf'),
  setUnauthorizedHandler: vi.fn(),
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

vi.mock('../services/categoryService', () => ({
  listCategories: vi.fn(),
}));

vi.mock('../services/transactionService', () => ({
  listTransactions: vi.fn(),
  createTransaction: vi.fn(),
  updateTransaction: vi.fn(),
  deleteTransaction: vi.fn(),
}));

vi.mock('../services/reportService', async (importOriginal) => {
  const actual = await importOriginal();
  return {
    ...actual,
    getMonthlyReport: vi.fn(),
    getTransactionReportSummary: vi.fn(),
  };
});

import apiClient from '../services/apiClient';
import { getCurrentUser, logoutUser } from '../services/authService';
import { listCategories } from '../services/categoryService';
import { listTransactions } from '../services/transactionService';
import { exportTransactionsCsv, getMonthlyReport, getTransactionReportSummary } from '../services/reportService';

function AuthProbe() {
  const { user, isAuthenticated, logout } = useAuth();
  return (
    <div>
      <span data-testid="auth-state">{isAuthenticated ? user?.email : 'logged-out'}</span>
      <button type="button" onClick={logout}>
        Sign Out
      </button>
    </div>
  );
}

describe('Phase 8 integration hardening regressions', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.localStorage.clear();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('decodes JSON ApiError payloads wrapped in Blob responses during CSV export failure', async () => {
    const errorPayload = JSON.stringify({
      code: 'BUSINESS_RULE_VIOLATION',
      message: 'Export exceeds the maximum allowed limit of 10000 rows.',
      traceId: 'trace-csv-01',
    });
    const blobError = {
      response: {
        status: 400,
        data: new Blob([errorPayload], { type: 'application/json' }),
      },
    };
    apiClient.get.mockRejectedValueOnce(blobError);

    let caught;
    try {
      await exportTransactionsCsv({ startDate: '2026-01-01', endDate: '2026-12-31' });
    } catch (err) {
      caught = err;
    }

    expect(caught).toBeDefined();
    const parsed = extractApiError(caught);
    expect(parsed.code).toBe('BUSINESS_RULE_VIOLATION');
    expect(parsed.message).toMatch(/10000 rows/i);
    expect(parsed.traceId).toBe('trace-csv-01');
  });

  it('clears authenticated state across tabs via BroadcastChannel without storing auth tokens', async () => {
    const listeners = [];
    class FakeBroadcastChannel {
      constructor(name) {
        this.name = name;
        this.onmessage = null;
        listeners.push(this);
      }
      postMessage(msg) {
        listeners.forEach((l) => {
          if (l !== this && l.name === this.name && typeof l.onmessage === 'function') {
            l.onmessage({ data: msg });
          }
        });
      }
      close() {}
    }
    vi.stubGlobal('BroadcastChannel', FakeBroadcastChannel);

    getCurrentUser.mockResolvedValue({
      id: 7,
      fullName: 'Tab User',
      email: 'tab@spendwise.local',
      preferredCurrency: 'INR',
      themePreference: 'LIGHT',
      isDemo: false,
    });
    logoutUser.mockResolvedValue(undefined);

    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider>
            <AuthProbe />
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('auth-state')).toHaveTextContent('tab@spendwise.local');
    });

    // Simulate sibling tab broadcasting LOGOUT
    act(() => {
      const sibling = new FakeBroadcastChannel('spendwise-auth');
      sibling.postMessage({ type: 'LOGOUT' });
    });

    await waitFor(() => {
      expect(screen.getByTestId('auth-state')).toHaveTextContent('logged-out');
    });
    expect(window.localStorage.getItem('spendwise_theme')).toBe('LIGHT');
    expect(Object.keys(window.localStorage)).toEqual(['spendwise_theme']);
  });

  it('does not leave TransactionsPage stuck loading on invalid date range or rapid search revert', async () => {
    getCurrentUser.mockResolvedValue({
      id: 1,
      fullName: 'Filter User',
      email: 'filter@spendwise.local',
      preferredCurrency: 'INR',
      themePreference: 'LIGHT',
      isDemo: false,
    });
    listCategories.mockResolvedValue([]);
    listTransactions.mockResolvedValue({
      content: [
        {
          id: 50,
          categoryId: 1,
          categoryName: 'Food',
          categoryIcon: 'utensils',
          categoryColorHex: '#059669',
          type: 'EXPENSE',
          amount: '250.00',
          title: 'Lunch Box',
          description: '',
          transactionDate: '2026-06-10',
          paymentMethod: 'UPI',
          updatedAt: '2026-06-10T10:00:00Z',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });

    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider>
            <MemoryRouter>
              <TransactionsPage />
            </MemoryRouter>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>
    );

    await waitFor(() => {
      expect(screen.getAllByText('Lunch Box').length).toBeGreaterThan(0);
    });

    // Rapid type then revert within debounce window must NOT strand a loading skeleton
    const searchInput = screen.getByLabelText('Search');
    fireEvent.change(searchInput, { target: { value: 'abc' } });
    fireEvent.change(searchInput, { target: { value: '' } });
    expect(screen.getAllByText('Lunch Box').length).toBeGreaterThan(0);

    // Invalid date range must display error cleanly without infinite loading skeleton
    fireEvent.change(screen.getByLabelText('Start Date'), { target: { value: '2026-12-31' } });
    fireEvent.change(screen.getByLabelText('End Date'), { target: { value: '2026-01-01' } });
    expect(screen.getByRole('alert')).toHaveTextContent(/start date/i);
    expect(screen.queryByRole('status', { name: 'Loading content' })).not.toBeInTheDocument();
  });

  it('does not leave ReportsPage summary stuck loading on invalid date range', async () => {
    getCurrentUser.mockResolvedValue({
      id: 1,
      fullName: 'Report User',
      email: 'report@spendwise.local',
      preferredCurrency: 'INR',
      themePreference: 'LIGHT',
      isDemo: false,
    });
    listCategories.mockResolvedValue([]);
    getMonthlyReport.mockResolvedValue({
      summary: { income: '0.00', expense: '0.00', netSavings: '0.00', savingsRatePercent: null, transactionCount: 0, averageDailyExpense: '0.00' },
      expenseBreakdown: [],
      incomeBreakdown: [],
      paymentMethodBreakdown: [],
      budgetVariance: [],
    });
    getTransactionReportSummary.mockResolvedValue({
      recordCount: 0,
      totalIncome: '0.00',
      totalExpense: '0.00',
      netCashFlow: '0.00',
    });

    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider>
            <MemoryRouter>
              <ReportsPage />
            </MemoryRouter>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('Matching Records')).toBeInTheDocument();
    });

    fireEvent.change(screen.getByLabelText('Start Date'), { target: { value: '2026-10-10' } });
    fireEvent.change(screen.getByLabelText('End Date'), { target: { value: '2026-10-01' } });
    expect(screen.getByRole('alert')).toHaveTextContent(/start date/i);
    expect(screen.queryByRole('status', { name: 'Loading content' })).not.toBeInTheDocument();
  });
});
