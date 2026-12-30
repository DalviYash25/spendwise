import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { ThemeProvider } from '../context/ThemeContext';
import { ToastProvider } from '../context/ToastContext';
import { AuthProvider } from '../context/AuthContext';
import { PublicLayout } from '../layouts/PublicLayout';
import { LandingPage } from '../pages/LandingPage';

vi.mock('../services/authService', () => ({
  getCurrentUser: vi.fn().mockRejectedValue({ response: { status: 401 } }),
  loginUser: vi.fn(),
  logoutUser: vi.fn(),
  registerUser: vi.fn(),
}));

vi.mock('../services/demoService', () => ({
  startDemoSession: vi.fn(),
  resetDemoData: vi.fn(),
}));

function renderLanding() {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/']}>
            <Routes>
              <Route element={<PublicLayout />}>
                <Route path="/" element={<LandingPage />} />
              </Route>
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ToastProvider>
    </ThemeProvider>
  );
}

describe('Landing page redesign & interactive controls', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.localStorage.clear();
  });

  it('renders headline, sample-data disclosure, navigation links, and verified footer credits', () => {
    renderLanding();

    expect(screen.getByRole('heading', { name: /Understand your money/i })).toBeInTheDocument();
    expect(screen.getAllByText(/Sample Data/i).length).toBeGreaterThanOrEqual(3);
    const nav = screen.getByRole('navigation', { name: 'Landing sections' });
    expect(within(nav).getByRole('link', { name: 'Features' })).toHaveAttribute('href', '#features');
    expect(within(nav).getByRole('link', { name: 'How It Works' })).toHaveAttribute('href', '#how-it-works');
    expect(within(nav).getByRole('link', { name: 'Analytics' })).toHaveAttribute('href', '#analytics');
    expect(within(nav).getByRole('link', { name: 'FAQ' })).toHaveAttribute('href', '#faq');
    expect(screen.getByRole('link', { name: /GitHub Repository/i })).toHaveAttribute(
      'href',
      'https://github.com/DalviYash25/spendwise'
    );
    expect(screen.getAllByText(/Yash Ravindra Dalvi/i).length).toBeGreaterThan(0);
  }, 15000);

  it('switches interactive product showcase tabs cleanly', () => {
    renderLanding();

    const budgetsTab = screen.getByRole('tab', { name: 'Budgets' });
    fireEvent.click(budgetsTab);
    expect(budgetsTab).toHaveAttribute('aria-selected', 'true');
    expect(screen.getByText(/Monthly category limits with clear alert thresholds/i)).toBeInTheDocument();
  });

  it('toggles FAQ accordion items with accessible aria-expanded attributes', () => {
    renderLanding();

    const bankBtn = screen.getByRole('button', { name: /Does SpendWise connect to my bank\?/i });
    expect(bankBtn).toHaveAttribute('aria-expanded', 'false');

    fireEvent.click(bankBtn);
    expect(bankBtn).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByText(/strictly a manual, privacy-first expense tracker/i)).toBeInTheDocument();

    fireEvent.click(bankBtn);
    expect(bankBtn).toHaveAttribute('aria-expanded', 'false');
  });

  it('switches analytics sample showcase views without NaN or Infinity', () => {
    renderLanding();

    const budgetsViewTab = screen.getByRole('tab', { name: 'Budget Utilization' });
    fireEvent.click(budgetsViewTab);
    expect(budgetsViewTab).toHaveAttribute('aria-selected', 'true');
    expect(screen.getByText(/125\.0%/i)).toBeInTheDocument();
    expect(document.body.textContent).not.toMatch(/NaN|Infinity/);
  });

  it('opens and closes mobile navigation drawer cleanly with Escape', () => {
    renderLanding();

    const toggle = screen.getByRole('button', { name: 'Open navigation menu' });
    fireEvent.click(toggle);
    expect(screen.getByRole('navigation', { name: 'Mobile navigation' })).toBeInTheDocument();

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(screen.queryByRole('navigation', { name: 'Mobile navigation' })).not.toBeInTheDocument();
  });

  it('immediately reveals [data-reveal] sections when prefers-reduced-motion is enabled', () => {
    const origMatchMedia = window.matchMedia;
    window.matchMedia = vi.fn().mockImplementation((query) => ({
      matches: query.includes('prefers-reduced-motion'),
      media: query,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    }));

    try {
      const { container } = renderLanding();
      const revealNodes = container.querySelectorAll('[data-reveal]');
      expect(revealNodes.length).toBeGreaterThan(0);
      revealNodes.forEach((node) => {
        expect(node.classList.contains('is-revealed')).toBe(true);
      });
    } finally {
      window.matchMedia = origMatchMedia;
    }
  });
});
