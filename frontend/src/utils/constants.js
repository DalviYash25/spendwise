export const PAYMENT_METHODS = [
  { value: 'UPI', label: 'UPI' },
  { value: 'CASH', label: 'Cash' },
  { value: 'DEBIT_CARD', label: 'Debit Card' },
  { value: 'CREDIT_CARD', label: 'Credit Card' },
  { value: 'BANK_TRANSFER', label: 'Bank Transfer' },
  { value: 'OTHER', label: 'Other' },
];

export const PAYMENT_METHOD_LABELS = Object.fromEntries(
  PAYMENT_METHODS.map((pm) => [pm.value, pm.label])
);

export const CURRENCIES = [
  { value: 'INR', label: 'INR (₹) — Indian Rupee', symbol: '₹' },
  { value: 'USD', label: 'USD ($) — US Dollar', symbol: '$' },
  { value: 'EUR', label: 'EUR (€) — Euro', symbol: '€' },
  { value: 'GBP', label: 'GBP (£) — British Pound', symbol: '£' },
];

export const CURRENCY_SYMBOLS = Object.fromEntries(
  CURRENCIES.map((c) => [c.value, c.symbol])
);

export const THEME_OPTIONS = [
  { value: 'LIGHT', label: 'Light' },
  { value: 'DARK', label: 'Dark' },
  { value: 'SYSTEM', label: 'System' },
];

export const TRANSACTION_TYPES = [
  { value: 'EXPENSE', label: 'Expense' },
  { value: 'INCOME', label: 'Income' },
];

export const CATEGORY_ICONS = [
  'utensils',
  'shopping-cart',
  'home',
  'car',
  'zap',
  'heart-pulse',
  'shopping-bag',
  'film',
  'graduation-cap',
  'briefcase',
  'laptop',
  'trending-up',
  'plus-circle',
  'repeat',
  'coffee',
  'plane',
  'credit-card',
  'gift',
  'award',
  'shield',
  'book',
  'smartphone',
  'tag',
];

export const CATEGORY_COLORS = [
  '#059669',
  '#16A34A',
  '#0D9488',
  '#06B6D4',
  '#2563EB',
  '#3B82F6',
  '#6366F1',
  '#8B5CF6',
  '#EC4899',
  '#EF4444',
  '#F97316',
  '#EAB308',
  '#65A30D',
  '#64748B',
];

export const BUDGET_STATUS_META = {
  ON_TRACK: { label: 'On Track', variant: 'income' },
  WARNING: { label: 'Warning', variant: 'warning' },
  EXCEEDED: { label: 'Exceeded', variant: 'expense' },
};

export const SORT_OPTIONS = [
  { value: 'transactionDate,desc', label: 'Date (Newest first)' },
  { value: 'transactionDate,asc', label: 'Date (Oldest first)' },
  { value: 'amount,desc', label: 'Amount (Highest first)' },
  { value: 'amount,asc', label: 'Amount (Lowest first)' },
  { value: 'title,asc', label: 'Title (A–Z)' },
  { value: 'title,desc', label: 'Title (Z–A)' },
  { value: 'createdAt,desc', label: 'Recently added' },
];

export const PASSWORD_RULES = [
  { id: 'length', label: '8–72 characters (max 72 UTF-8 bytes)', test: (v) => v.length >= 8 && v.length <= 72 && new TextEncoder().encode(v).length <= 72 },
  { id: 'upper', label: 'At least one uppercase letter (A–Z)', test: (v) => /[A-Z]/.test(v) },
  { id: 'lower', label: 'At least one lowercase letter (a–z)', test: (v) => /[a-z]/.test(v) },
  { id: 'digit', label: 'At least one digit (0–9)', test: (v) => /[0-9]/.test(v) },
  { id: 'special', label: 'At least one special character (!@#$...)', test: (v) => /[^A-Za-z0-9\s]/.test(v) },
];
