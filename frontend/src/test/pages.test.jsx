import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { ThemeProvider } from '../context/ThemeContext';
import { ToastProvider } from '../context/ToastContext';
import { AuthProvider } from '../context/AuthContext';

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
vi.mock('../services/dashboardService', () => ({
  getDashboardSummary: vi.fn(),
}));
vi.mock('../services/analyticsService', () => ({
  getIncomeVsExpense: vi.fn(),
  getCategoryBreakdown: vi.fn(),
  getSpendingTrends: vi.fn(),
  getMonthlySummary: vi.fn(),
  comparePeriods: vi.fn(),
}));
vi.mock('../services/categoryService', () => ({
  listCategories: vi.fn(),
  createCategory: vi.fn(),
  updateCategory: vi.fn(),
  archiveCategory: vi.fn(),
  deleteCategory: vi.fn(),
}));
vi.mock('../services/transactionService', () => ({
  listTransactions: vi.fn(),
  createTransaction: vi.fn(),
  updateTransaction: vi.fn(),
  deleteTransaction: vi.fn(),
}));
vi.mock('../services/budgetService', () => ({
  listBudgets: vi.fn(),
  createBudget: vi.fn(),
  updateBudget: vi.fn(),
  deleteBudget: vi.fn(),
  copyBudgets: vi.fn(),
}));

import { getCurrentUser } from '../services/authService';
import { getDashboardSummary } from '../services/dashboardService';
import {
  getIncomeVsExpense,
  getCategoryBreakdown,
  getSpendingTrends,
  getMonthlySummary,
  comparePeriods,
} from '../services/analyticsService';
import { listCategories, archiveCategory } from '../services/categoryService';
import { listTransactions, createTransaction, updateTransaction, deleteTransaction } from '../services/transactionService';
import { listBudgets } from '../services/budgetService';

import { DashboardPage } from '../pages/DashboardPage';
import { TransactionsPage } from '../pages/TransactionsPage';
import { CategoriesPage } from '../pages/CategoriesPage';
import { BudgetsPage } from '../pages/BudgetsPage';
import { AnalyticsPage } from '../pages/AnalyticsPage';

function wrap(node) {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <AuthProvider>
          <MemoryRouter>{node}</MemoryRouter>
        </AuthProvider>
      </ToastProvider>
    </ThemeProvider>
  );
}

describe('Core authenticated pages', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    getCurrentUser.mockResolvedValue({
      id: 1,
      fullName: 'Test User',
      email: 'test@example.com',
      preferredCurrency: 'INR',
      themePreference: 'LIGHT',
      isDemo: false,
    });
  });

  it('renders Dashboard KPIs and shows "Not available" for null savings rate', async () => {
    getDashboardSummary.mockResolvedValue({
      selectedPeriod: { year: 2026, month: 4 },
      allTime: {
        totalIncome: '50000.00',
        totalExpense: '12500.50',
        availableBalance: '37499.50',
        transactionCount: 4,
      },
      monthlySummary: {
        income: '0.00',
        expense: '1250.50',
        netSavings: '-1250.50',
        savingsRatePercent: null,
        transactionCount: 1,
      },
      categoryBreakdown: [],
      budgetSummary: { budgetCount: 0, overallUtilizationPercent: '0.00' },
      budgetAlerts: [],
      recentTransactions: [],
    });
    getIncomeVsExpense.mockResolvedValue({ series: [] });
    listCategories.mockResolvedValue([{ id: 1, name: 'Food', type: 'EXPENSE', icon: 'utensils', colorHex: '#059669', isArchived: false }]);

    wrap(<DashboardPage />);

    await waitFor(() => {
      expect(screen.getByText('₹37,499.50')).toBeInTheDocument();
    });
    expect(screen.getByText('Not available')).toBeInTheDocument();
    expect(screen.getByText('₹50,000.00')).toBeInTheDocument();
    expect(screen.getByText('₹12,500.50')).toBeInTheDocument();
  });

  it('supports transaction listing, pagination, create, edit, and delete', async () => {
    listCategories.mockResolvedValue([
      { id: 10, name: 'Groceries', type: 'EXPENSE', icon: 'shopping-cart', colorHex: '#059669', isArchived: false },
    ]);
    listTransactions.mockResolvedValue({
      content: [
        {
          id: 101,
          categoryId: 10,
          categoryName: 'Groceries',
          categoryIcon: 'shopping-cart',
          categoryColorHex: '#059669',
          type: 'EXPENSE',
          amount: '1250.50',
          title: 'Weekly Market',
          description: 'Fruits and veggies',
          transactionDate: '2026-04-10',
          paymentMethod: 'UPI',
          updatedAt: '2026-04-10T10:00:00Z',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    createTransaction.mockResolvedValue({ id: 102 });
    updateTransaction.mockResolvedValue({ id: 101 });
    deleteTransaction.mockResolvedValue(undefined);

    wrap(<TransactionsPage />);

    await waitFor(() => {
      expect(screen.getAllByText('Weekly Market').length).toBeGreaterThan(0);
    });
    expect(screen.getByText(/Page 1 of 1/i)).toBeInTheDocument();

    // Create flow
    fireEvent.click(screen.getByRole('button', { name: 'Add Transaction' }));
    const dialog = screen.getByRole('dialog', { name: 'Add Transaction' });
    fireEvent.change(dialog.querySelector('#txn-amount'), { target: { value: '500.25' } });
    fireEvent.change(dialog.querySelector('#txn-title'), { target: { value: 'Coffee Beans' } });
    fireEvent.change(dialog.querySelector('#txn-category'), { target: { value: '10' } });
    fireEvent.click(dialog.querySelector('button[type="submit"]'));

    await waitFor(() => {
      expect(createTransaction).toHaveBeenCalledWith(
        expect.objectContaining({ amount: '500.25', title: 'Coffee Beans', categoryId: 10 })
      );
    });

    // Edit flow
    const editBtn = await screen.findByRole('button', { name: 'Edit Weekly Market' });
    fireEvent.click(editBtn);
    const editDialog = screen.getByRole('dialog', { name: 'Edit Transaction' });
    fireEvent.change(editDialog.querySelector('#txn-title'), { target: { value: 'Weekly Market Updated' } });
    fireEvent.click(editDialog.querySelector('button[type="submit"]'));
    await waitFor(() => {
      expect(updateTransaction).toHaveBeenCalledWith(
        101,
        expect.objectContaining({ title: 'Weekly Market Updated' })
      );
    });

    // Delete flow
    const delBtn = await screen.findByRole('button', { name: 'Delete Weekly Market' });
    fireEvent.click(delBtn);
    const confirmDialog = screen.getByRole('dialog', { name: 'Delete Transaction?' });
    fireEvent.click(confirmDialog.querySelector('button.btn-danger'));
    await waitFor(() => {
      expect(deleteTransaction).toHaveBeenCalledWith(101);
    });
  }, 15000);

  it('manages categories with default protection and archive actions', async () => {
    listCategories.mockResolvedValue([
      { id: 1, name: 'Food', type: 'EXPENSE', icon: 'utensils', colorHex: '#059669', isDefault: true, isArchived: false },
      { id: 2, name: 'Pets', type: 'EXPENSE', icon: 'tag', colorHex: '#2563EB', isDefault: false, isArchived: false },
    ]);
    archiveCategory.mockResolvedValue({});

    wrap(<CategoriesPage />);

    await waitFor(() => {
      expect(screen.getByText('Food')).toBeInTheDocument();
    });
    expect(screen.getByText('Default')).toBeInTheDocument();
    // Default category should not expose Delete button
    const deleteButtons = screen.getAllByRole('button', { name: /Delete/i });
    expect(deleteButtons).toHaveLength(1);

    fireEvent.click(screen.getAllByRole('button', { name: /Archive/i })[0]);
    await waitFor(() => {
      expect(archiveCategory).toHaveBeenCalledWith(1, true);
    });
  });

  it('renders budget progress capped visually at 100% while displaying exact utilization', async () => {
    listCategories.mockResolvedValue([]);
    listBudgets.mockResolvedValue({
      year: 2026,
      month: 4,
      alertThresholdPct: 80,
      totalBudgetLimit: '1000.00',
      totalSpent: '1250.00',
      totalRemaining: '-250.00',
      totalOverspent: '250.00',
      items: [
        {
          id: 5,
          categoryId: 10,
          categoryName: 'Dining',
          categoryIcon: 'utensils',
          categoryColorHex: '#EF4444',
          categoryArchived: false,
          budgetYear: 2026,
          budgetMonth: 4,
          amountLimit: '1000.00',
          spentAmount: '1250.00',
          remainingAmount: '-250.00',
          overspentAmount: '250.00',
          utilizationPercent: '125.00',
          status: 'EXCEEDED',
        },
      ],
    });

    wrap(<BudgetsPage />);

    await waitFor(() => {
      expect(screen.getByText('Dining')).toBeInTheDocument();
    });
    expect(screen.getByText('Exceeded')).toBeInTheDocument();
    expect(screen.getByText('125.00%')).toBeInTheDocument();
    const bar = screen.getByRole('progressbar', { name: 'Dining budget utilization' });
    expect(bar).toHaveAttribute('aria-valuenow', '100');

    // Selecting the same month/year must not strand the page in a loading skeleton
    fireEvent.change(screen.getByLabelText('Budget month'), {
      target: { value: String(new Date().getMonth() + 1) },
    });
    expect(screen.getByText('Dining')).toBeInTheDocument();
  });

  it('handles empty analytics datasets gracefully without NaN or Infinity', async () => {
    getIncomeVsExpense.mockResolvedValue({ series: [] });
    getCategoryBreakdown.mockResolvedValue({ totalAmount: '0.00', categories: [] });
    getSpendingTrends.mockResolvedValue({ points: [] });
    getMonthlySummary.mockResolvedValue({
      income: '0.00',
      expense: '0.00',
      netSavings: '0.00',
      savingsRatePercent: null,
      averageDailyExpense: '0.00',
      transactionCount: 0,
      topExpenseCategory: null,
    });
    comparePeriods.mockResolvedValue({
      previousPeriod: { income: '0.00', expense: '0.00', net: '0.00' },
      currentPeriod: { income: '0.00', expense: '0.00', net: '0.00' },
      delta: {
        incomeAmount: '0.00',
        incomePercent: null,
        expenseAmount: '0.00',
        expensePercent: null,
        netAmount: '0.00',
        netPercent: null,
      },
    });

    wrap(<AnalyticsPage />);

    await waitFor(() => {
      expect(screen.getByText('No cash-flow data')).toBeInTheDocument();
    });
    expect(document.body.textContent).not.toMatch(/NaN|Infinity/);
    expect(screen.getAllByText('Not available').length).toBeGreaterThan(0);
  });
});
