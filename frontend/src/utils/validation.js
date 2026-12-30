const STRICT_DECIMAL_RE = /^(0|[1-9]\d{0,12})(\.\d{1,2})?$/;
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const ICON_RE = /^[a-z0-9-]+$/;
const HEX_COLOR_RE = /^#[0-9A-Fa-f]{6}$/;

export function isValidEmail(email) {
  if (!email) return false;
  const trimmed = email.trim();
  return trimmed.length <= 150 && EMAIL_RE.test(trimmed);
}

export function isStrongPassword(password) {
  if (!password || password.length < 8 || password.length > 72) return false;
  if (new TextEncoder().encode(password).length > 72) return false;
  return (
    /[A-Z]/.test(password) &&
    /[a-z]/.test(password) &&
    /[0-9]/.test(password) &&
    /[^A-Za-z0-9\s]/.test(password)
  );
}

export function validatePositiveAmountString(raw) {
  if (raw === null || raw === undefined || String(raw).trim() === '') {
    return 'Amount is required.';
  }
  const value = String(raw).trim();
  if (!STRICT_DECIMAL_RE.test(value)) {
    return 'Enter an unsigned amount with up to 13 integer digits and 2 decimal places (e.g. 1250.50).';
  }
  const [intPart, fracPart = ''] = value.split('.');
  if (/^0+$/.test(intPart) && /^0*$/.test(fracPart)) {
    return 'Amount must be at least 0.01.';
  }
  return null;
}

export function validateCategoryForm({ name, type, icon, colorHex }, isEdit = false) {
  const errors = {};
  const cleanName = (name || '').trim().replace(/\s+/g, ' ');
  if (cleanName.length < 2 || cleanName.length > 60) {
    errors.name = 'Category name must be between 2 and 60 characters.';
  }
  if (!isEdit && type !== 'INCOME' && type !== 'EXPENSE') {
    errors.type = 'Choose Income or Expense.';
  }
  const cleanIcon = (icon || '').trim().toLowerCase();
  if (!cleanIcon || cleanIcon.length > 40 || !ICON_RE.test(cleanIcon)) {
    errors.icon = 'Choose a valid category icon.';
  }
  const cleanColor = (colorHex || '').trim();
  if (!HEX_COLOR_RE.test(cleanColor)) {
    errors.colorHex = 'Color must be a valid hex code (#RRGGBB).';
  }
  return errors;
}

export function validateTransactionForm({
  categoryId,
  type,
  amount,
  title,
  description,
  transactionDate,
  paymentMethod,
}) {
  const errors = {};
  if (!categoryId) {
    errors.categoryId = 'Select a category.';
  }
  if (type !== 'INCOME' && type !== 'EXPENSE') {
    errors.type = 'Choose Income or Expense.';
  }
  const amountErr = validatePositiveAmountString(amount);
  if (amountErr) {
    errors.amount = amountErr;
  }
  const cleanTitle = (title || '').trim();
  if (cleanTitle.length < 1 || cleanTitle.length > 120) {
    errors.title = 'Title must be between 1 and 120 characters.';
  }
  if (description && description.length > 500) {
    errors.description = 'Description must not exceed 500 characters.';
  }
  if (!transactionDate || !/^\d{4}-\d{2}-\d{2}$/.test(transactionDate)) {
    errors.transactionDate = 'Select a valid date (YYYY-MM-DD).';
  } else if (transactionDate < '2000-01-01' || transactionDate > '2100-12-31') {
    errors.transactionDate = 'Date must be between 2000-01-01 and 2100-12-31.';
  }
  if (!paymentMethod) {
    errors.paymentMethod = 'Select a payment method.';
  }
  return errors;
}

export function validateBudgetForm({ categoryId, budgetYear, budgetMonth, amountLimit }, isEdit = false) {
  const errors = {};
  if (!isEdit) {
    if (!categoryId) errors.categoryId = 'Select an expense category.';
    const y = Number(budgetYear);
    if (!Number.isInteger(y) || y < 2000 || y > 2100) errors.budgetYear = 'Year must be between 2000 and 2100.';
    const m = Number(budgetMonth);
    if (!Number.isInteger(m) || m < 1 || m > 12) errors.budgetMonth = 'Month must be between 1 and 12.';
  }
  const amtErr = validatePositiveAmountString(amountLimit);
  if (amtErr) {
    errors.amountLimit = amtErr;
  }
  return errors;
}

export function validateRegisterForm({ fullName, email, password, confirmPassword }) {
  const errors = {};
  const cleanName = (fullName || '').trim();
  if (cleanName.length < 2 || cleanName.length > 100) {
    errors.fullName = 'Full name must be between 2 and 100 characters.';
  }
  if (!isValidEmail(email)) {
    errors.email = 'Enter a valid email address.';
  }
  if (!isStrongPassword(password)) {
    errors.password = 'Password does not meet all complexity requirements.';
  }
  if (confirmPassword !== password) {
    errors.confirmPassword = 'Passwords do not match.';
  }
  return errors;
}

export function validateDateRange(startDate, endDate) {
  if (startDate && endDate && startDate > endDate) {
    return 'Start date must be on or before end date.';
  }
  return null;
}
