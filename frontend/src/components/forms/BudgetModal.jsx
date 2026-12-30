import { useState } from 'react';
import { AlertCircle } from 'lucide-react';
import { Modal } from '../ui/Modal';
import { formatMonthYear, getMonthOptions, getYearOptions } from '../../utils/format';
import { validateBudgetForm } from '../../utils/validation';
import { extractApiError } from '../../utils/errorUtils';
import { createBudget, updateBudget } from '../../services/budgetService';

function BudgetFormBody({ initialValues, expenseCategories, year, month, onSuccess, onClose }) {
  const isEdit = Boolean(initialValues?.id);

  const [categoryId, setCategoryId] = useState(
    initialValues?.categoryId ? String(initialValues.categoryId) : ''
  );
  const [budgetYear, setBudgetYear] = useState(initialValues?.budgetYear || year);
  const [budgetMonth, setBudgetMonth] = useState(initialValues?.budgetMonth || month);
  const [amountLimit, setAmountLimit] = useState(
    initialValues?.amountLimit !== undefined && initialValues?.amountLimit !== null
      ? String(initialValues.amountLimit)
      : ''
  );
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const activeExpenseCategories = expenseCategories.filter((cat) => !cat.isArchived && cat.type === 'EXPENSE');

  const handleSubmit = async (event) => {
    event.preventDefault();
    setFormError('');

    const values = {
      categoryId: categoryId ? Number(categoryId) : null,
      budgetYear: Number(budgetYear),
      budgetMonth: Number(budgetMonth),
      amountLimit: amountLimit.trim(),
    };

    const errors = validateBudgetForm(values, isEdit);
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      const saved = isEdit
        ? await updateBudget(initialValues.id, { amountLimit: values.amountLimit })
        : await createBudget(values);
      onSuccess(saved, isEdit);
    } catch (err) {
      const parsed = extractApiError(err, 'Could not save budget.');
      if (Object.keys(parsed.fieldErrors).length > 0) {
        setFieldErrors(parsed.fieldErrors);
      }
      setFormError(parsed.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form className="form-stack" onSubmit={handleSubmit} noValidate>
      {formError && (
        <div className="form-alert form-alert--error" role="alert">
          <AlertCircle size={18} aria-hidden="true" style={{ flexShrink: 0, marginTop: 1 }} />
          <span>{formError}</span>
        </div>
      )}

      {isEdit ? (
        <div className="form-alert form-alert--info">
          <span>
            Editing budget limit for <strong>{initialValues.categoryName}</strong> (
            {formatMonthYear(initialValues.budgetYear, initialValues.budgetMonth)}).
          </span>
        </div>
      ) : (
        <>
          <div className="field">
            <label htmlFor="budget-category" className="field-label">
              Expense Category <span className="field-required">*</span>
            </label>
            <select
              id="budget-category"
              className={`field-control ${fieldErrors.categoryId ? 'field-control--error' : ''}`}
              value={categoryId}
              onChange={(e) => {
                setCategoryId(e.target.value);
                setFieldErrors((prev) => ({ ...prev, categoryId: undefined }));
              }}
              aria-invalid={Boolean(fieldErrors.categoryId)}
              aria-describedby={fieldErrors.categoryId ? 'budget-cat-err' : undefined}
            >
              <option value="">Select active expense category</option>
              {activeExpenseCategories.map((cat) => (
                <option key={cat.id} value={cat.id}>
                  {cat.name}
                </option>
              ))}
            </select>
            {fieldErrors.categoryId && (
              <span id="budget-cat-err" className="field-error" role="alert">
                {fieldErrors.categoryId}
              </span>
            )}
          </div>

          <div className="form-row-2">
            <div className="field">
              <label htmlFor="budget-month" className="field-label">
                Month <span className="field-required">*</span>
              </label>
              <select
                id="budget-month"
                className="field-control"
                value={budgetMonth}
                onChange={(e) => setBudgetMonth(Number(e.target.value))}
              >
                {getMonthOptions().map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="budget-year" className="field-label">
                Year <span className="field-required">*</span>
              </label>
              <select
                id="budget-year"
                className="field-control"
                value={budgetYear}
                onChange={(e) => setBudgetYear(Number(e.target.value))}
              >
                {getYearOptions().map((y) => (
                  <option key={y} value={y}>
                    {y}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </>
      )}

      <div className="field">
        <label htmlFor="budget-limit" className="field-label">
          Monthly Budget Limit <span className="field-required">*</span>
        </label>
        <input
          id="budget-limit"
          type="text"
          inputMode="decimal"
          className={`field-control tabular-nums ${fieldErrors.amountLimit ? 'field-control--error' : ''}`}
          value={amountLimit}
          onChange={(e) => {
            setAmountLimit(e.target.value);
            setFieldErrors((prev) => ({ ...prev, amountLimit: undefined }));
          }}
          placeholder="5000.00"
          autoComplete="off"
          aria-invalid={Boolean(fieldErrors.amountLimit)}
          aria-describedby={fieldErrors.amountLimit ? 'budget-limit-err' : 'budget-limit-hint'}
        />
        {fieldErrors.amountLimit ? (
          <span id="budget-limit-err" className="field-error" role="alert">
            {fieldErrors.amountLimit}
          </span>
        ) : (
          <span id="budget-limit-hint" className="field-hint">
            Must be a positive decimal string (e.g. 5000.00).
          </span>
        )}
      </div>

      <div className="modal-footer" style={{ padding: 'var(--space-4) 0 0', borderTop: '1px solid var(--border)' }}>
        <button type="button" className="btn btn-secondary" onClick={onClose} disabled={submitting}>
          Cancel
        </button>
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Saving...' : isEdit ? 'Update Limit' : 'Create Budget'}
        </button>
      </div>
    </form>
  );
}

export function BudgetModal({ open, onClose, initialValues, expenseCategories, year, month, onSuccess }) {
  const isEdit = Boolean(initialValues?.id);
  const key = isEdit ? `edit-${initialValues.id}` : `new-${year}-${month}`;

  return (
    <Modal open={open} onClose={onClose} title={isEdit ? 'Edit Monthly Budget' : 'Create Monthly Budget'} size="sm">
      {open && (
        <BudgetFormBody
          key={key}
          initialValues={initialValues}
          expenseCategories={expenseCategories}
          year={year}
          month={month}
          onSuccess={onSuccess}
          onClose={onClose}
        />
      )}
    </Modal>
  );
}

export default BudgetModal;
