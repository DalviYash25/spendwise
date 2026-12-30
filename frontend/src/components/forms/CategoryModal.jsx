import { useState } from 'react';
import { AlertCircle } from 'lucide-react';
import { Modal } from '../ui/Modal';
import { CategoryIcon } from '../ui/CategoryIcon';
import { CATEGORY_COLORS, CATEGORY_ICONS, TRANSACTION_TYPES } from '../../utils/constants';
import { validateCategoryForm } from '../../utils/validation';
import { extractApiError } from '../../utils/errorUtils';
import { createCategory, updateCategory } from '../../services/categoryService';

function CategoryFormBody({ initialValues, defaultType = 'EXPENSE', onSuccess, onClose }) {
  const isEdit = Boolean(initialValues?.id);

  const [name, setName] = useState(initialValues?.name || '');
  const [type, setType] = useState(initialValues?.type || defaultType);
  const [icon, setIcon] = useState(initialValues?.icon || 'tag');
  const [colorHex, setColorHex] = useState(initialValues?.colorHex || '#059669');
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (event) => {
    event.preventDefault();
    setFormError('');

    const values = {
      name: name.trim().replace(/\s+/g, ' '),
      type,
      icon,
      colorHex,
    };

    const errors = validateCategoryForm(values, isEdit);
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      const saved = isEdit
        ? await updateCategory(initialValues.id, {
            name: values.name,
            icon: values.icon,
            colorHex: values.colorHex,
          })
        : await createCategory(values);
      onSuccess(saved, isEdit);
    } catch (err) {
      const parsed = extractApiError(err, 'Could not save category. Please review your input.');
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

      <div className="field">
        <label htmlFor="cat-name" className="field-label">
          Category Name <span className="field-required">*</span>
        </label>
        <input
          id="cat-name"
          type="text"
          className={`field-control ${fieldErrors.name ? 'field-control--error' : ''}`}
          value={name}
          onChange={(e) => {
            setName(e.target.value);
            setFieldErrors((prev) => ({ ...prev, name: undefined }));
          }}
          maxLength={60}
          placeholder="e.g., Subscriptions"
          aria-invalid={Boolean(fieldErrors.name)}
          aria-describedby={fieldErrors.name ? 'cat-name-err' : undefined}
        />
        {fieldErrors.name && (
          <span id="cat-name-err" className="field-error" role="alert">
            {fieldErrors.name}
          </span>
        )}
      </div>

      <div className="field">
        <label htmlFor="cat-type" className="field-label">
          Type {!isEdit && <span className="field-required">*</span>}
        </label>
        <select
          id="cat-type"
          className="field-control"
          value={type}
          onChange={(e) => setType(e.target.value)}
          disabled={isEdit}
          aria-describedby={isEdit ? 'cat-type-hint' : undefined}
        >
          {TRANSACTION_TYPES.map((opt) => (
            <option key={opt.value} value={opt.value}>
              {opt.label}
            </option>
          ))}
        </select>
        {isEdit && (
          <span id="cat-type-hint" className="field-hint">
            Category type cannot be changed after creation to preserve historical records.
          </span>
        )}
      </div>

      <div className="field">
        <span className="field-label">Icon</span>
        <div className="picker-grid" role="group" aria-label="Select category icon">
          {CATEGORY_ICONS.map((iconName) => (
            <button
              key={iconName}
              type="button"
              className="icon-choice"
              aria-pressed={icon === iconName}
              aria-label={`Icon ${iconName}`}
              onClick={() => {
                setIcon(iconName);
                setFieldErrors((prev) => ({ ...prev, icon: undefined }));
              }}
            >
              <CategoryIcon name={iconName} size={17} />
            </button>
          ))}
        </div>
        {fieldErrors.icon && (
          <span className="field-error" role="alert">
            {fieldErrors.icon}
          </span>
        )}
      </div>

      <div className="field">
        <span className="field-label">Color</span>
        <div className="picker-grid" role="group" aria-label="Select category color">
          {CATEGORY_COLORS.map((hex) => (
            <button
              key={hex}
              type="button"
              className="swatch-btn"
              style={{ backgroundColor: hex }}
              aria-pressed={colorHex.toUpperCase() === hex.toUpperCase()}
              aria-label={`Color ${hex}`}
              onClick={() => {
                setColorHex(hex);
                setFieldErrors((prev) => ({ ...prev, colorHex: undefined }));
              }}
            />
          ))}
        </div>
        {fieldErrors.colorHex && (
          <span className="field-error" role="alert">
            {fieldErrors.colorHex}
          </span>
        )}
      </div>

      <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-3)', paddingTop: 'var(--space-2)' }}>
        <span className="cat-dot" style={{ backgroundColor: colorHex }}>
          <CategoryIcon name={icon} size={16} />
        </span>
        <div>
          <div style={{ fontWeight: 600, fontSize: 'var(--text-sm)' }}>
            {name.trim() || 'Category preview'}
          </div>
          <div className="field-hint">{type === 'INCOME' ? 'Income category' : 'Expense category'}</div>
        </div>
      </div>

      <div className="modal-footer" style={{ padding: 'var(--space-4) 0 0', borderTop: '1px solid var(--border)' }}>
        <button type="button" className="btn btn-secondary" onClick={onClose} disabled={submitting}>
          Cancel
        </button>
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Saving...' : isEdit ? 'Save Changes' : 'Create Category'}
        </button>
      </div>
    </form>
  );
}

export function CategoryModal({ open, onClose, initialValues, defaultType, onSuccess }) {
  const isEdit = Boolean(initialValues?.id);
  const key = isEdit ? `edit-${initialValues.id}` : `new-${defaultType || 'EXPENSE'}`;

  return (
    <Modal open={open} onClose={onClose} title={isEdit ? 'Edit Category' : 'Create Category'}>
      {open && (
        <CategoryFormBody
          key={key}
          initialValues={initialValues}
          defaultType={defaultType}
          onSuccess={onSuccess}
          onClose={onClose}
        />
      )}
    </Modal>
  );
}

export default CategoryModal;
