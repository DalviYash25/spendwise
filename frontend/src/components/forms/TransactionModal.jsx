import { useMemo, useState } from 'react';
import { AlertCircle } from 'lucide-react';
import { Modal } from '../ui/Modal';
import { PAYMENT_METHODS, TRANSACTION_TYPES } from '../../utils/constants';
import { getTodayIsoDate } from '../../utils/format';
import { validateTransactionForm } from '../../utils/validation';
import { extractApiError } from '../../utils/errorUtils';
import { createTransaction, updateTransaction } from '../../services/transactionService';

function TransactionFormBody({ initialValues, categories, onSuccess, onClose }) {
  const isEdit = Boolean(initialValues?.id);

  const [type, setType] = useState(initialValues?.type || 'EXPENSE');
  const [categoryId, setCategoryId] = useState(
    initialValues?.categoryId ? String(initialValues.categoryId) : ''
  );
  const [amount, setAmount] = useState(
    initialValues?.amount !== undefined && initialValues?.amount !== null
      ? String(initialValues.amount)
      : ''
  );
  const [title, setTitle] = useState(initialValues?.title || '');
  const [description, setDescription] = useState(initialValues?.description || '');
  const [transactionDate, setTransactionDate] = useState(
    initialValues?.transactionDate || getTodayIsoDate()
  );
  const [paymentMethod, setPaymentMethod] = useState(initialValues?.paymentMethod || 'UPI');
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const availableCategories = useMemo(() => {
    const existingCatId = initialValues?.categoryId ? String(initialValues.categoryId) : null;
    return categories.filter((cat) => {
      if (cat.type !== type) return false;
      if (!cat.isArchived) return true;
      return isEdit && String(cat.id) === existingCatId;
    });
  }, [categories, type, isEdit, initialValues?.categoryId]);

  const handleTypeChange = (nextType) => {
    setType(nextType);
    const matching = categories.find((c) => c.type === nextType && String(c.id) === categoryId && (!c.isArchived || (isEdit && String(c.id) === String(initialValues?.categoryId))));
    if (!matching) {
      setCategoryId('');
    }
    setFieldErrors((prev) => ({ ...prev, type: undefined, categoryId: undefined }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setFormError('');

    const payload = {
      categoryId: categoryId ? Number(categoryId) : null,
      type,
      amount: amount.trim(),
      title: title.trim(),
      description: description.trim(),
      transactionDate,
      paymentMethod,
    };

    const errors = validateTransactionForm(payload);
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      const saved = isEdit
        ? await updateTransaction(initialValues.id, payload)
        : await createTransaction(payload);
      onSuccess(saved, isEdit);
    } catch (err) {
      const parsed = extractApiError(err, 'Could not save transaction. Please review the form.');
      if (Object.keys(parsed.fieldErrors).length > 0) {
        setFieldErrors(parsed.fieldErrors);
      }
      setFormError(parsed.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form id="transaction-form" className="form-stack" onSubmit={handleSubmit} noValidate>
      {formError && (
        <div className="form-alert form-alert--error" role="alert">
          <AlertCircle size={18} aria-hidden="true" style={{ flexShrink: 0, marginTop: 1 }} />
          <span>{formError}</span>
        </div>
      )}

      <div className="form-row-2">
        <div className="field">
          <label htmlFor="txn-type" className="field-label">
            Type <span className="field-required">*</span>
          </label>
          <select
            id="txn-type"
            className={`field-control ${fieldErrors.type ? 'field-control--error' : ''}`}
            value={type}
            onChange={(e) => handleTypeChange(e.target.value)}
            aria-invalid={Boolean(fieldErrors.type)}
            aria-describedby={fieldErrors.type ? 'txn-type-err' : undefined}
          >
            {TRANSACTION_TYPES.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
          {fieldErrors.type && (
            <span id="txn-type-err" className="field-error" role="alert">
              {fieldErrors.type}
            </span>
          )}
        </div>

        <div className="field">
          <label htmlFor="txn-amount" className="field-label">
            Amount <span className="field-required">*</span>
          </label>
          <input
            id="txn-amount"
            type="text"
            inputMode="decimal"
            className={`field-control tabular-nums ${fieldErrors.amount ? 'field-control--error' : ''}`}
            value={amount}
            onChange={(e) => {
              setAmount(e.target.value);
              setFieldErrors((prev) => ({ ...prev, amount: undefined }));
            }}
            placeholder="0.00"
            autoComplete="off"
            aria-invalid={Boolean(fieldErrors.amount)}
            aria-describedby={fieldErrors.amount ? 'txn-amount-err' : 'txn-amount-hint'}
          />
          {fieldErrors.amount ? (
            <span id="txn-amount-err" className="field-error" role="alert">
              {fieldErrors.amount}
            </span>
          ) : (
            <span id="txn-amount-hint" className="field-hint">
              Exact decimal string (up to 2 decimal places).
            </span>
          )}
        </div>
      </div>

      <div className="field">
        <label htmlFor="txn-title" className="field-label">
          Title <span className="field-required">*</span>
        </label>
        <input
          id="txn-title"
          type="text"
          className={`field-control ${fieldErrors.title ? 'field-control--error' : ''}`}
          value={title}
          onChange={(e) => {
            setTitle(e.target.value);
            setFieldErrors((prev) => ({ ...prev, title: undefined }));
          }}
          maxLength={120}
          placeholder="e.g., Monthly groceries"
          aria-invalid={Boolean(fieldErrors.title)}
          aria-describedby={fieldErrors.title ? 'txn-title-err' : undefined}
        />
        {fieldErrors.title && (
          <span id="txn-title-err" className="field-error" role="alert">
            {fieldErrors.title}
          </span>
        )}
      </div>

      <div className="form-row-2">
        <div className="field">
          <label htmlFor="txn-category" className="field-label">
            Category <span className="field-required">*</span>
          </label>
          <select
            id="txn-category"
            className={`field-control ${fieldErrors.categoryId ? 'field-control--error' : ''}`}
            value={categoryId}
            onChange={(e) => {
              setCategoryId(e.target.value);
              setFieldErrors((prev) => ({ ...prev, categoryId: undefined }));
            }}
            aria-invalid={Boolean(fieldErrors.categoryId)}
            aria-describedby={fieldErrors.categoryId ? 'txn-cat-err' : undefined}
          >
            <option value="">Select category</option>
            {availableCategories.map((cat) => (
              <option key={cat.id} value={cat.id}>
                {cat.name}
                {cat.isArchived ? ' (Archived)' : ''}
              </option>
            ))}
          </select>
          {fieldErrors.categoryId && (
            <span id="txn-cat-err" className="field-error" role="alert">
              {fieldErrors.categoryId}
            </span>
          )}
        </div>

        <div className="field">
          <label htmlFor="txn-method" className="field-label">
            Payment Method <span className="field-required">*</span>
          </label>
          <select
            id="txn-method"
            className={`field-control ${fieldErrors.paymentMethod ? 'field-control--error' : ''}`}
            value={paymentMethod}
            onChange={(e) => {
              setPaymentMethod(e.target.value);
              setFieldErrors((prev) => ({ ...prev, paymentMethod: undefined }));
            }}
            aria-invalid={Boolean(fieldErrors.paymentMethod)}
            aria-describedby={fieldErrors.paymentMethod ? 'txn-method-err' : undefined}
          >
            {PAYMENT_METHODS.map((pm) => (
              <option key={pm.value} value={pm.value}>
                {pm.label}
              </option>
            ))}
          </select>
          {fieldErrors.paymentMethod && (
            <span id="txn-method-err" className="field-error" role="alert">
              {fieldErrors.paymentMethod}
            </span>
          )}
        </div>
      </div>

      <div className="field">
        <label htmlFor="txn-date" className="field-label">
          Transaction Date <span className="field-required">*</span>
        </label>
        <input
          id="txn-date"
          type="date"
          className={`field-control ${fieldErrors.transactionDate ? 'field-control--error' : ''}`}
          value={transactionDate}
          min="2000-01-01"
          max="2100-12-31"
          onChange={(e) => {
            setTransactionDate(e.target.value);
            setFieldErrors((prev) => ({ ...prev, transactionDate: undefined }));
          }}
          aria-invalid={Boolean(fieldErrors.transactionDate)}
          aria-describedby={fieldErrors.transactionDate ? 'txn-date-err' : undefined}
        />
        {fieldErrors.transactionDate && (
          <span id="txn-date-err" className="field-error" role="alert">
            {fieldErrors.transactionDate}
          </span>
        )}
      </div>

      <div className="field">
        <label htmlFor="txn-desc" className="field-label">
          Description <span className="text-muted">(optional)</span>
        </label>
        <textarea
          id="txn-desc"
          className={`field-control field-textarea ${fieldErrors.description ? 'field-control--error' : ''}`}
          value={description}
          onChange={(e) => {
            setDescription(e.target.value);
            setFieldErrors((prev) => ({ ...prev, description: undefined }));
          }}
          maxLength={500}
          placeholder="Notes about this transaction..."
          aria-invalid={Boolean(fieldErrors.description)}
          aria-describedby={fieldErrors.description ? 'txn-desc-err' : undefined}
        />
        {fieldErrors.description && (
          <span id="txn-desc-err" className="field-error" role="alert">
            {fieldErrors.description}
          </span>
        )}
      </div>

      <div className="modal-footer" style={{ padding: 'var(--space-4) 0 0', borderTop: '1px solid var(--border)' }}>
        <button type="button" className="btn btn-secondary" onClick={onClose} disabled={submitting}>
          Cancel
        </button>
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Saving...' : isEdit ? 'Save Changes' : 'Add Transaction'}
        </button>
      </div>
    </form>
  );
}

export function TransactionModal({ open, onClose, initialValues, categories, onSuccess }) {
  const isEdit = Boolean(initialValues?.id);
  const formKey = isEdit ? `edit-${initialValues.id}` : `new-${initialValues?.type || 'EXPENSE'}`;

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={isEdit ? 'Edit Transaction' : 'Add Transaction'}
    >
      {open && (
        <TransactionFormBody
          key={formKey}
          initialValues={initialValues}
          categories={categories}
          onSuccess={onSuccess}
          onClose={onClose}
        />
      )}
    </Modal>
  );
}

export default TransactionModal;
