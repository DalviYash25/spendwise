import { useState } from 'react';
import { AlertCircle } from 'lucide-react';
import { Modal } from '../ui/Modal';
import { getMonthOptions, getYearOptions, shiftYearMonth } from '../../utils/format';
import { extractApiError } from '../../utils/errorUtils';
import { copyBudgets } from '../../services/budgetService';

function CopyBudgetsBody({ targetYear, targetMonth, onSuccess, onClose }) {
  const prev = shiftYearMonth(targetYear, targetMonth, -1);
  const [sourceYear, setSourceYear] = useState(prev.year);
  const [sourceMonth, setSourceMonth] = useState(prev.month);
  const [destYear, setDestYear] = useState(targetYear);
  const [destMonth, setDestMonth] = useState(targetMonth);
  const [overwriteExisting, setOverwriteExisting] = useState(false);
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (event) => {
    event.preventDefault();
    setFormError('');
    if (Number(sourceYear) === Number(destYear) && Number(sourceMonth) === Number(destMonth)) {
      setFormError('Source and target months must be different.');
      return;
    }

    setSubmitting(true);
    try {
      const result = await copyBudgets({
        sourceYear: Number(sourceYear),
        sourceMonth: Number(sourceMonth),
        targetYear: Number(destYear),
        targetMonth: Number(destMonth),
        overwriteExisting,
      });
      onSuccess(result, { targetYear: Number(destYear), targetMonth: Number(destMonth) });
    } catch (err) {
      setFormError(extractApiError(err, 'Could not copy budgets.').message);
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

      <fieldset style={{ border: 'none', padding: 0, margin: 0 }} className="form-stack">
        <legend className="field-label" style={{ marginBottom: 'var(--space-2)' }}>
          Copy from (Source Month)
        </legend>
        <div className="form-row-2">
          <div className="field">
            <label htmlFor="copy-src-month" className="field-hint">Month</label>
            <select
              id="copy-src-month"
              className="field-control"
              value={sourceMonth}
              onChange={(e) => setSourceMonth(Number(e.target.value))}
            >
              {getMonthOptions().map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="copy-src-year" className="field-hint">Year</label>
            <select
              id="copy-src-year"
              className="field-control"
              value={sourceYear}
              onChange={(e) => setSourceYear(Number(e.target.value))}
            >
              {getYearOptions().map((y) => (
                <option key={y} value={y}>
                  {y}
                </option>
              ))}
            </select>
          </div>
        </div>
      </fieldset>

      <fieldset style={{ border: 'none', padding: 0, margin: 0 }} className="form-stack">
        <legend className="field-label" style={{ marginBottom: 'var(--space-2)' }}>
          Copy to (Target Month)
        </legend>
        <div className="form-row-2">
          <div className="field">
            <label htmlFor="copy-dst-month" className="field-hint">Month</label>
            <select
              id="copy-dst-month"
              className="field-control"
              value={destMonth}
              onChange={(e) => setDestMonth(Number(e.target.value))}
            >
              {getMonthOptions().map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="copy-dst-year" className="field-hint">Year</label>
            <select
              id="copy-dst-year"
              className="field-control"
              value={destYear}
              onChange={(e) => setDestYear(Number(e.target.value))}
            >
              {getYearOptions().map((y) => (
                <option key={y} value={y}>
                  {y}
                </option>
              ))}
            </select>
          </div>
        </div>
      </fieldset>

      <label style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', fontSize: 'var(--text-sm)', cursor: 'pointer' }}>
        <input
          type="checkbox"
          checked={overwriteExisting}
          onChange={(e) => setOverwriteExisting(e.target.checked)}
        />
        <span>Overwrite existing budgets in the target month</span>
      </label>

      <div className="modal-footer" style={{ padding: 'var(--space-4) 0 0', borderTop: '1px solid var(--border)' }}>
        <button type="button" className="btn btn-secondary" onClick={onClose} disabled={submitting}>
          Cancel
        </button>
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Copying...' : 'Copy Budgets'}
        </button>
      </div>
    </form>
  );
}

export function CopyBudgetsModal({ open, onClose, targetYear, targetMonth, onSuccess }) {
  return (
    <Modal open={open} onClose={onClose} title="Copy Budgets from Another Month" size="sm">
      {open && (
        <CopyBudgetsBody
          key={`${targetYear}-${targetMonth}`}
          targetYear={targetYear}
          targetMonth={targetMonth}
          onSuccess={onSuccess}
          onClose={onClose}
        />
      )}
    </Modal>
  );
}

export default CopyBudgetsModal;
