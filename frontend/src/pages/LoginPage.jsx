import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { AlertCircle, Eye, EyeOff, Info, Loader2, Sparkles } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { usePageTitle } from '../hooks/usePageTitle';
import { isValidEmail } from '../utils/validation';
import { extractApiError } from '../utils/errorUtils';

export function LoginPage() {
  usePageTitle('Log in');
  const { login, startDemo, sessionExpiredNotice, clearExpiredNotice } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = location.state?.from?.pathname || '/dashboard';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [startingDemo, setStartingDemo] = useState(false);

  const handleSubmit = async (event) => {
    event.preventDefault();
    setFormError('');
    clearExpiredNotice();

    const errors = {};
    if (!isValidEmail(email)) {
      errors.email = 'Enter a valid email address.';
    }
    if (!password) {
      errors.password = 'Password is required.';
    }
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);
    try {
      await login({ email: email.trim(), password });
      toast.success('Welcome back to SpendWise.');
      navigate(redirectTo, { replace: true });
    } catch (err) {
      const parsed = extractApiError(err, 'Invalid email or password.');
      if (Object.keys(parsed.fieldErrors).length > 0) {
        setFieldErrors(parsed.fieldErrors);
      }
      setFormError(parsed.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleTryDemo = async () => {
    setFormError('');
    clearExpiredNotice();
    setStartingDemo(true);
    try {
      await startDemo();
      toast.success('Interactive demo workspace ready.');
      navigate('/dashboard', { replace: true });
    } catch (err) {
      setFormError(extractApiError(err, 'Could not start demo session.').message);
    } finally {
      setStartingDemo(false);
    }
  };

  return (
    <div className="auth-card">
      <h1 className="auth-title">Log in to SpendWise</h1>
      <p className="auth-subtitle">Access your personal expense dashboard and budgets.</p>

      {sessionExpiredNotice && (
        <div className="form-alert form-alert--warning" role="alert" style={{ marginBottom: 'var(--space-4)' }}>
          <Info size={18} aria-hidden="true" style={{ flexShrink: 0, marginTop: 1 }} />
          <span>
            {sessionExpiredNotice === 'demo'
              ? 'Your temporary demo session has expired. Start a new demo or create an account to continue.'
              : 'Your session has expired. Please log in again.'}
          </span>
        </div>
      )}

      {formError && (
        <div className="form-alert form-alert--error" role="alert" style={{ marginBottom: 'var(--space-4)' }}>
          <AlertCircle size={18} aria-hidden="true" style={{ flexShrink: 0, marginTop: 1 }} />
          <span>{formError}</span>
        </div>
      )}

      <form className="form-stack" onSubmit={handleSubmit} noValidate>
        <div className="field">
          <label htmlFor="login-email" className="field-label">
            Email Address <span className="field-required">*</span>
          </label>
          <input
            id="login-email"
            type="email"
            autoComplete="email"
            className={`field-control ${fieldErrors.email ? 'field-control--error' : ''}`}
            value={email}
            onChange={(e) => {
              setEmail(e.target.value);
              setFieldErrors((prev) => ({ ...prev, email: undefined }));
            }}
            placeholder="you@example.com"
            aria-invalid={Boolean(fieldErrors.email)}
            aria-describedby={fieldErrors.email ? 'login-email-err' : undefined}
          />
          {fieldErrors.email && (
            <span id="login-email-err" className="field-error" role="alert">
              {fieldErrors.email}
            </span>
          )}
        </div>

        <div className="field">
          <label htmlFor="login-password" className="field-label">
            Password <span className="field-required">*</span>
          </label>
          <div className="input-group">
            <input
              id="login-password"
              type={showPassword ? 'text' : 'password'}
              autoComplete="current-password"
              className={`field-control ${fieldErrors.password ? 'field-control--error' : ''}`}
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                setFieldErrors((prev) => ({ ...prev, password: undefined }));
              }}
              placeholder="Enter your password"
              aria-invalid={Boolean(fieldErrors.password)}
              aria-describedby={fieldErrors.password ? 'login-password-err' : undefined}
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
            <span id="login-password-err" className="field-error" role="alert">
              {fieldErrors.password}
            </span>
          )}
        </div>

        <button type="submit" className="btn btn-primary btn-block" disabled={submitting || startingDemo}>
          {submitting ? (
            <>
              <Loader2 size={16} className="spinner" aria-hidden="true" />
              <span>Logging in...</span>
            </>
          ) : (
            'Log in'
          )}
        </button>
      </form>

      <div className="auth-divider">or explore first</div>

      <button
        type="button"
        className="btn btn-secondary btn-block"
        onClick={handleTryDemo}
        disabled={startingDemo || submitting}
      >
        {startingDemo ? (
          <>
            <Loader2 size={16} className="spinner" aria-hidden="true" />
            <span>Starting Demo...</span>
          </>
        ) : (
          <>
            <Sparkles size={16} aria-hidden="true" />
            <span>Try Interactive Demo</span>
          </>
        )}
      </button>

      <p className="auth-footer-link">
        New to SpendWise? <Link to="/register">Create an account</Link>
      </p>
    </div>
  );
}

export default LoginPage;
