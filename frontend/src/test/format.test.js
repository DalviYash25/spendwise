import { describe, expect, it } from 'vitest';
import {
  formatMoney,
  formatPercent,
  formatDate,
  compareDecimalStrings,
} from '../utils/format';
import {
  isValidEmail,
  isStrongPassword,
  validatePositiveAmountString,
  validateRegisterForm,
  validateTransactionForm,
  validateCategoryForm,
  validateBudgetForm,
  validateDateRange,
} from '../utils/validation';

describe('INR and decimal formatting', () => {
  it('formats INR with Indian digit grouping without losing precision', () => {
    expect(formatMoney('1250.50', 'INR')).toBe('₹1,250.50');
    expect(formatMoney('25000.00', 'INR')).toBe('₹25,000.00');
    expect(formatMoney('125000.00', 'INR')).toBe('₹1,25,000.00');
    expect(formatMoney('19999999999999.98', 'INR')).toBe('₹1,99,99,99,99,99,999.98');
  });

  it('handles negative values, zeros, and undefined values safely', () => {
    expect(formatMoney('-450.25', 'INR')).toBe('-₹450.25');
    expect(formatMoney('-0.00', 'INR')).toBe('₹0.00');
    expect(formatMoney('100', 'INR', { showPlus: true })).toBe('+₹100.00');
    expect(formatMoney(null, 'INR')).toBe('—');
  });

  it('formats USD/EUR/GBP with standard 3-digit grouping', () => {
    expect(formatMoney('125000.50', 'USD')).toBe('$125,000.50');
    expect(formatMoney('1000.00', 'EUR')).toBe('€1,000.00');
    expect(formatMoney('999.90', 'GBP')).toBe('£999.90');
  });

  it('formats percentages safely and avoids NaN or Infinity', () => {
    expect(formatPercent('40.50')).toBe('40.50%');
    expect(formatPercent(null)).toBe('Not available');
    expect(formatPercent(undefined)).toBe('Not available');
    expect(formatPercent('NaN')).toBe('Not available');
    expect(formatPercent('Infinity')).toBe('Not available');
    expect(formatPercent('12.30', { showPlus: true })).toBe('+12.30%');
  });

  it('formats dates and compares decimal strings accurately', () => {
    expect(formatDate('2026-04-15')).toBe('15 Apr 2026');
    expect(compareDecimalStrings('100.00', '99.99')).toBe(1);
    expect(compareDecimalStrings('10.5', '10.50')).toBe(0);
    expect(compareDecimalStrings('-5.00', '5.00')).toBe(-1);
  });
});

describe('Client-side form validation', () => {
  it('validates strict decimal monetary strings', () => {
    expect(validatePositiveAmountString('0.01')).toBeNull();
    expect(validatePositiveAmountString('1250.50')).toBeNull();
    expect(validatePositiveAmountString('0')).toMatch(/at least 0\.01/i);
    expect(validatePositiveAmountString('0.00')).toMatch(/at least 0\.01/i);
    expect(validatePositiveAmountString('-10.00')).toMatch(/unsigned amount/i);
    expect(validatePositiveAmountString('12.345')).toMatch(/2 decimal places/i);
    expect(validatePositiveAmountString('')).toMatch(/required/i);
  });

  it('validates email, password strength, and registration form', () => {
    expect(isValidEmail('user@example.com')).toBe(true);
    expect(isValidEmail('bad-email')).toBe(false);
    expect(isStrongPassword('Weak123')).toBe(false);
    expect(isStrongPassword('Strong@123')).toBe(true);

    const errors = validateRegisterForm({
      fullName: 'A',
      email: 'not-an-email',
      password: 'weak',
      confirmPassword: 'different',
    });
    expect(errors.fullName).toBeDefined();
    expect(errors.email).toBeDefined();
    expect(errors.password).toBeDefined();
    expect(errors.confirmPassword).toBeDefined();
  });

  it('validates transaction, category, budget, and date range inputs', () => {
    expect(
      Object.keys(
        validateTransactionForm({
          categoryId: 1,
          type: 'EXPENSE',
          amount: '250.00',
          title: 'Lunch',
          description: '',
          transactionDate: '2026-04-10',
          paymentMethod: 'UPI',
        })
      )
    ).toHaveLength(0);

    expect(
      validateCategoryForm({ name: 'X', type: 'INVALID', icon: 'tag', colorHex: '#059669' })
    ).toHaveProperty('name');

    expect(
      validateBudgetForm({ categoryId: null, budgetYear: 2026, budgetMonth: 4, amountLimit: '0' })
    ).toHaveProperty('amountLimit');

    expect(validateDateRange('2026-05-01', '2026-04-01')).toMatch(/on or before/i);
    expect(validateDateRange('2026-04-01', '2026-04-30')).toBeNull();
  });
});
