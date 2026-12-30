import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { ThemeProvider, useTheme } from '../context/ThemeContext';
import { Modal } from '../components/ui/Modal';
import { LoadingSkeleton } from '../components/feedback/LoadingSkeleton';
import { ErrorState } from '../components/feedback/ErrorState';
import { EmptyState } from '../components/feedback/EmptyState';

function ThemeProbe() {
  const { preference, resolvedTheme, setThemePreference } = useTheme();
  return (
    <div>
      <span data-testid="pref">{preference}</span>
      <span data-testid="resolved">{resolvedTheme}</span>
      <button type="button" onClick={() => setThemePreference('DARK')}>
        Set Dark
      </button>
      <button type="button" onClick={() => setThemePreference('LIGHT')}>
        Set Light
      </button>
    </div>
  );
}

describe('Theme persistence', () => {
  beforeEach(() => {
    window.localStorage.clear();
    delete document.documentElement.dataset.theme;
  });

  it('persists selected theme mode in localStorage and updates document attribute', () => {
    render(
      <ThemeProvider>
        <ThemeProbe />
      </ThemeProvider>
    );

    expect(screen.getByTestId('pref')).toHaveTextContent('SYSTEM');
    fireEvent.click(screen.getByRole('button', { name: 'Set Dark' }));
    expect(screen.getByTestId('pref')).toHaveTextContent('DARK');
    expect(screen.getByTestId('resolved')).toHaveTextContent('dark');
    expect(document.documentElement.dataset.theme).toBe('dark');
    expect(window.localStorage.getItem('spendwise_theme')).toBe('DARK');

    fireEvent.click(screen.getByRole('button', { name: 'Set Light' }));
    expect(document.documentElement.dataset.theme).toBe('light');
  });
});

describe('Accessible modal interactions', () => {
  it('closes on Escape and restores focus to the trigger button', () => {
    const handleClose = vi.fn();
    const { rerender } = render(
      <>
        <button type="button">Open Modal</button>
        <Modal open={false} onClose={handleClose} title="Test Dialog">
          <button type="button">Inside Action</button>
        </Modal>
      </>
    );

    const trigger = screen.getByRole('button', { name: 'Open Modal' });
    trigger.focus();

    rerender(
      <>
        <button type="button">Open Modal</button>
        <Modal open onClose={handleClose} title="Test Dialog">
          <button type="button">Inside Action</button>
        </Modal>
      </>
    );

    expect(screen.getByRole('dialog', { name: 'Test Dialog' })).toBeInTheDocument();
    fireEvent.keyDown(document, { key: 'Escape' });
    expect(handleClose).toHaveBeenCalledTimes(1);

    rerender(
      <>
        <button type="button">Open Modal</button>
        <Modal open={false} onClose={handleClose} title="Test Dialog">
          <button type="button">Inside Action</button>
        </Modal>
      </>
    );
    expect(document.activeElement).toBe(trigger);
  });
});

describe('Loading, empty, and error states', () => {
  it('renders accessible skeleton, empty state, and retryable error state', () => {
    const retry = vi.fn();
    render(
      <>
        <LoadingSkeleton rows={2} />
        <EmptyState title="Nothing here" message="Add a record." />
        <ErrorState message="Request failed" onRetry={retry} />
      </>
    );

    expect(screen.getByRole('status', { name: 'Loading content' })).toBeInTheDocument();
    expect(screen.getByText('Nothing here')).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('Request failed');
    fireEvent.click(screen.getByRole('button', { name: /try again/i }));
    expect(retry).toHaveBeenCalledTimes(1);
  });
});
