import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, CheckCircle2, Circle, Eye, EyeOff, Loader2 } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { usePageTitle } from '../hooks/usePageTitle';
import { PASSWORD_RULES } from '../utils/constants';
import { validateRegisterForm } from '../utils/validation';
import { extractApiError } from '../utils/errorUtils';

export function RegisterPage() {
  usePageTitle('Create Account');
  const { register } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (event) => {
    event.preventDefault();
    setFormError('');

    const errors = validateRegisterForm({ fullName, email, password, confirmPassword });
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      // Backend strict deserialization rejects unknown properties like confirmPassword.
      await register({
        fullName: fullName.trim(),
        email: email.trim(),
        password,
      });
      toast.success('Account created! 13 default categories have been initialized.');
      navigate('/dashboard', { replace: true });
    } catch (err) {
      const parsed = extractApiError(err, 'Could not create your account. Please review the form.');
      if (Object.keys(parsed.fieldErrors).length > 0) {
        setFieldErrors(parsed.fieldErrors);
      }
      if (parsed.status === 409) {
        setFieldErrors((prev) => ({
          ...prev,
          email: parsed.message || 'An account with this email already exists.',
        }));
      }
      setFormError(parsed.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-card">
      <h1 className="auth-title">Create your account</h1>
      <p className="auth-subtitle">Start tracking expenses with 13 ready-to-use default categories.</p>

      {formError && (
        <div className="form-alert form-alert--error" role="alert" style={{ marginBottom: 'var(--space-4)' }}>
          <AlertCircle size={18} aria-hidden="true" style={{ flexShrink: 0, marginTop: 1 }} />
          <span>{formError}</span>
        </div>
      )}

      <form className="form-stack" onSubmit={handleSubmit} noValidate>
        <div className="field">
          <label htmlFor="reg-name" className="field-label">
            Full Name <span className="field-required">*</span>
          </label>
          <input
            id="reg-name"
            type="text"
            autoComplete="name"
            className={`field-control ${fieldErrors.fullName ? 'field-control--error' : ''}`}
            value={fullName}
            onChange={(e) => {
              setFullName(e.target.value);
              setFieldErrors((prev) => ({ ...prev, fullName: undefined }));
            }}
            maxLength={100}
            placeholder="Alex Sharma"
            aria-invalid={Boolean(fieldErrors.fullName)}
            aria-describedby={fieldErrors.fullName ? 'reg-name-err' : undefined}
          />
          {fieldErrors.fullName && (
            <span id="reg-name-err" className="field-error" role="alert">
              {fieldErrors.fullName}
            </span>
          )}
        </div>

        <div className="field">
          <label htmlFor="reg-email" className="field-label">
            Email Address <span className="field-required">*</span>
          </label>
          <input
            id="reg-email"
            type="email"
            autoComplete="email"
            className={`field-control ${fieldErrors.email ? 'field-control--error' : ''}`}
            value={email}
            onChange={(e) => {
              setEmail(e.target.value);
              setFieldErrors((prev) => ({ ...prev, email: undefined }));
            }}
            maxLength={150}
            placeholder="you@example.com"
            aria-invalid={Boolean(fieldErrors.email)}
            aria-describedby={fieldErrors.email ? 'reg-email-err' : undefined}
          />
          {fieldErrors.email && (
            <span id="reg-email-err" className="field-error" role="alert">
              {fieldErrors.email}
            </span>
          )}
        </div>

        <div className="field">
          <label htmlFor="reg-password" className="field-label">
            Password <span className="field-required">*</span>
          </label>
          <div className="input-group">
            <input
              id="reg-password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="new-password"
              className={`field-control ${fieldErrors.password ? 'field-control--error' : ''}`}
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                setFieldErrors((prev) => ({ ...prev, password: undefined }));
              }}
              maxLength={72}
              placeholder="Create a strong password"
              aria-invalid={Boolean(fieldErrors.password)}
              aria-describedby="reg-password-rules"
            />
            <button
              type="button"
              className="input-group-btn"
              onClick={() => setShowPassword((prev) => !prev)}
              aria-label={showPassword ? 'Hide password' : 'Show password'}
            >
              {showPassword ? <EyeOff size={18} aria-hidden="true" /> : <Eye size={18} aria-hidden="true" />}
            </button>
          </div>
          {fieldErrors.password && (
            <span className="field-error" role="alert">
              {fieldErrors.password}
            </span>
          )}
          <ul id="reg-password-rules" className="password-rules" aria-label="Password requirements">
            {PASSWORD_RULES.map((rule) => {
              const met = rule.test(password);
              return (
                <li
                  key={rule.id}
                  className={`password-rule ${met ? 'password-rule--met' : ''}`}
                >
                  {met ? (
                    <CheckCircle2 size={13} aria-hidden="true" />
                  ) : (
                    <Circle size={13} aria-hidden="true" />
                  )}
                  <span>{rule.label}</span>
                </li>
              );
            })}
          </ul>
        </div>

        <div className="field">
          <label htmlFor="reg-confirm" className="field-label">
            Confirm Password <span className="field-required">*</span>
          </label>
          <input
            id="reg-confirm"
            type={showPassword ? 'text' : 'password'}
            autoComplete="new-password"
            className={`field-control ${fieldErrors.confirmPassword ? 'field-control--error' : ''}`}
            value={confirmPassword}
            onChange={(e) => {
              setConfirmPassword(e.target.value);
              setFieldErrors((prev) => ({ ...prev, confirmPassword: undefined }));
            }}
            placeholder="Re-enter your password"
            aria-invalid={Boolean(fieldErrors.confirmPassword)}
            aria-describedby={fieldErrors.confirmPassword ? 'reg-confirm-err' : undefined}
          />
          {fieldErrors.confirmPassword && (
            <span id="reg-confirm-err" className="field-error" role="alert">
              {fieldErrors.confirmPassword}
            </span>
          )}
        </div>

        <button type="submit" className="btn btn-primary btn-block" disabled={submitting}>
          {submitting ? (
            <>
              <Loader2 size={16} className="spinner" aria-hidden="true" />
              <span>Creating account...</span>
            </>
          ) : (
            'Create Account'
          )}
        </button>
      </form>

      <p className="auth-footer-link">
        Already have an account? <Link to="/login">Log in</Link>
      </p>
    </div>
  );
}

export default RegisterPage;
