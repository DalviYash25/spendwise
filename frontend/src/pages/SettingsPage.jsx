import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  CheckCircle2,
  Circle,
  Eye,
  EyeOff,
  Info,
  Lock,
  LogOut,
  Save,
  User,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { useToast } from '../context/ToastContext';
import { changePassword, getProfile, updateProfile } from '../services/authService';
import { StatusBadge } from '../components/ui/StatusBadge';
import { LoadingSkeleton } from '../components/feedback/LoadingSkeleton';
import { ErrorState } from '../components/feedback/ErrorState';
import { PASSWORD_RULES, THEME_OPTIONS } from '../utils/constants';
import { formatDateTime } from '../utils/format';
import { isStrongPassword } from '../utils/validation';
import { extractApiError, isCanceledError } from '../utils/errorUtils';

export function SettingsPage() {
  const { user, isDemo, updateUser, logout, clearSessionAfterPasswordChange } = useAuth();
  const { setThemePreference } = useTheme();
  const toast = useToast();
  const navigate = useNavigate();

  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [refreshTick, setRefreshTick] = useState(0);

  const [fullName, setFullName] = useState('');
  const [preferredCurrency, setPreferredCurrency] = useState('INR');
  const [themePref, setThemePref] = useState('SYSTEM');
  const [thresholdPct, setThresholdPct] = useState('80');
  const [profileErrors, setProfileErrors] = useState({});
  const [profileMsg, setProfileMsg] = useState('');
  const [savingProfile, setSavingProfile] = useState(false);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPasswords, setShowPasswords] = useState(false);
  const [pwdErrors, setPwdErrors] = useState({});
  const [pwdFormError, setPwdFormError] = useState('');
  const [savingPwd, setSavingPwd] = useState(false);

  const reload = useCallback(() => {
    setLoading(true);
    setLoadError('');
    setRefreshTick((t) => t + 1);
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;
    getProfile(controller.signal)
      .then((res) => {
        if (!active) return;
        setProfile(res);
        setFullName(res.fullName || '');
        setPreferredCurrency(res.preferredCurrency || 'INR');
        setThemePref(res.themePreference || 'SYSTEM');
        setThresholdPct(
          res.budgetAlertThresholdPct !== undefined && res.budgetAlertThresholdPct !== null
            ? String(res.budgetAlertThresholdPct)
            : '80'
        );
        setLoadError('');
      })
      .catch((err) => {
        if (!active || isCanceledError(err)) return;
        setLoadError(extractApiError(err, 'Could not load profile.').message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [refreshTick]);

  const handleSaveProfile = async (event) => {
    event.preventDefault();
    setProfileMsg('');

    const errors = {};
    const cleanName = fullName.trim();
    if (cleanName.length < 2 || cleanName.length > 100) {
      errors.fullName = 'Full name must be between 2 and 100 characters.';
    }
    const pctNum = Number(thresholdPct);
    if (!Number.isInteger(pctNum) || pctNum < 50 || pctNum > 100) {
      errors.budgetAlertThresholdPct = 'Alert threshold must be a whole number between 50 and 100.';
    }
    if (Object.keys(errors).length > 0) {
      setProfileErrors(errors);
      return;
    }

    setProfileErrors({});
    setSavingProfile(true);
    try {
      const updated = await updateProfile({
        fullName: cleanName,
        preferredCurrency,
        themePreference: themePref,
        budgetAlertThresholdPct: pctNum,
      });
      setProfile(updated);
      updateUser({ ...user, ...updated });
      setThemePreference(updated.themePreference || themePref);
      toast.success('Profile preferences saved.');
    } catch (err) {
      const parsed = extractApiError(err, 'Could not update profile.');
      if (Object.keys(parsed.fieldErrors).length > 0) {
        setProfileErrors(parsed.fieldErrors);
      }
      setProfileMsg(parsed.message);
    } finally {
      setSavingProfile(false);
    }
  };

  const handleChangePassword = async (event) => {
    event.preventDefault();
    setPwdFormError('');

    const errors = {};
    if (!currentPassword) {
      errors.currentPassword = 'Current password is required.';
    }
    if (!isStrongPassword(newPassword)) {
      errors.newPassword = 'New password does not meet all security requirements.';
    }
    if (confirmPassword !== newPassword) {
      errors.confirmPassword = 'Passwords do not match.';
    }
    if (Object.keys(errors).length > 0) {
      setPwdErrors(errors);
      return;
    }

    setPwdErrors({});
    setSavingPwd(true);
    try {
      await changePassword({ currentPassword, newPassword, confirmPassword });
      toast.success('Password updated. Please log in again with your new password.');
      await clearSessionAfterPasswordChange();
      navigate('/login', { replace: true });
    } catch (err) {
      const parsed = extractApiError(err, 'Could not change password.');
      if (Object.keys(parsed.fieldErrors).length > 0) {
        setPwdErrors(parsed.fieldErrors);
      }
      setPwdFormError(parsed.message);
    } finally {
      setSavingPwd(false);
    }
  };

  const handleLogout = async () => {
    await logout();
    toast.info('You have been logged out.');
    navigate('/', { replace: true });
  };

  return (
    <>
      <div className="page-header">
        <div>
          <h1 className="page-heading">Settings &amp; Profile</h1>
          <p className="page-subtitle">
            Manage your profile, display preferences, budget alerts, and account security.
          </p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={handleLogout}>
          <LogOut size={16} aria-hidden="true" />
          <span>Log out</span>
        </button>
      </div>

      {loading ? (
        <div className="card">
          <LoadingSkeleton rows={5} height={44} />
        </div>
      ) : loadError ? (
        <ErrorState message={loadError} onRetry={reload} />
      ) : (
        <div className="grid-2">
          <section className="card" aria-label="Profile preferences">
            <div className="card-header">
              <div>
                <h2 className="card-title">
                  <User size={18} aria-hidden="true" />
                  <span>Profile &amp; Preferences</span>
                </h2>
                <p className="card-subtitle">
                  Member since {formatDateTime(profile?.createdAt)}
                </p>
              </div>
              {isDemo ? (
                <StatusBadge variant="warning">Demo Account</StatusBadge>
              ) : (
                <StatusBadge variant="income">Standard Account</StatusBadge>
              )}
            </div>

            {profileMsg && (
              <div className="form-alert form-alert--error" role="alert" style={{ marginBottom: 'var(--space-4)' }}>
                <AlertCircle size={18} aria-hidden="true" style={{ flexShrink: 0, marginTop: 1 }} />
                <span>{profileMsg}</span>
              </div>
            )}

            <form className="form-stack" onSubmit={handleSaveProfile} noValidate>
              <div className="field">
                <label htmlFor="set-email" className="field-label">Email Address</label>
                <input
                  id="set-email"
                  type="email"
                  className="field-control"
                  value={profile?.email || ''}
                  disabled
                />
                <span className="field-hint">Email address cannot be modified.</span>
              </div>

              <div className="field">
                <label htmlFor="set-name" className="field-label">
                  Full Name <span className="field-required">*</span>
                </label>
                <input
                  id="set-name"
                  type="text"
                  className={`field-control ${profileErrors.fullName ? 'field-control--error' : ''}`}
                  value={fullName}
                  maxLength={100}
                  onChange={(e) => {
                    setFullName(e.target.value);
                    setProfileErrors((prev) => ({ ...prev, fullName: undefined }));
                  }}
                  aria-invalid={Boolean(profileErrors.fullName)}
                />
                {profileErrors.fullName && (
                  <span className="field-error" role="alert">{profileErrors.fullName}</span>
                )}
              </div>

              <div className="form-row-2">
                <div className="field">
                  <label htmlFor="set-currency" className="field-label">Ledger Currency</label>
                  <input
                    id="set-currency"
                    type="text"
                    className="field-control"
                    value="INR (₹) — Indian Rupee"
                    disabled
                    aria-describedby="set-currency-hint"
                  />
                  <span id="set-currency-hint" className="field-hint">
                    {preferredCurrency && preferredCurrency !== 'INR'
                      ? `Stored preference is ${preferredCurrency}, but all ledger amounts remain displayed in INR (₹) because currency conversion is not supported.`
                      : 'All records are stored and displayed in INR (₹). Currency conversion is not supported.'}
                  </span>
                </div>

                <div className="field">
                  <label htmlFor="set-theme" className="field-label">Theme Preference</label>
                  <select
                    id="set-theme"
                    className="field-control"
                    value={themePref}
                    onChange={(e) => setThemePref(e.target.value)}
                  >
                    {THEME_OPTIONS.map((t) => (
                      <option key={t.value} value={t.value}>{t.label}</option>
                    ))}
                  </select>
                </div>
              </div>

              <div className="field">
                <label htmlFor="set-threshold" className="field-label">
                  Budget Alert Threshold (%)
                </label>
                <input
                  id="set-threshold"
                  type="number"
                  min={50}
                  max={100}
                  step={1}
                  className={`field-control tabular-nums ${profileErrors.budgetAlertThresholdPct ? 'field-control--error' : ''}`}
                  value={thresholdPct}
                  onChange={(e) => {
                    setThresholdPct(e.target.value);
                    setProfileErrors((prev) => ({ ...prev, budgetAlertThresholdPct: undefined }));
                  }}
                  aria-invalid={Boolean(profileErrors.budgetAlertThresholdPct)}
                />
                {profileErrors.budgetAlertThresholdPct ? (
                  <span className="field-error" role="alert">
                    {profileErrors.budgetAlertThresholdPct}
                  </span>
                ) : (
                  <span className="field-hint">
                    Budgets switch to Warning once utilization reaches this percentage (50–100%).
                  </span>
                )}
              </div>

              <div>
                <button type="submit" className="btn btn-primary" disabled={savingProfile}>
                  <Save size={16} aria-hidden="true" />
                  <span>{savingProfile ? 'Saving...' : 'Save Preferences'}</span>
                </button>
              </div>
            </form>
          </section>

          <section className="card" aria-label="Change password">
            <div className="card-header">
              <div>
                <h2 className="card-title">
                  <Lock size={18} aria-hidden="true" />
                  <span>Password &amp; Security</span>
                </h2>
                <p className="card-subtitle">
                  Changing your password revokes all active sessions across devices.
                </p>
              </div>
            </div>

            {isDemo ? (
              <div className="form-alert form-alert--info">
                <Info size={18} aria-hidden="true" style={{ flexShrink: 0, marginTop: 1 }} />
                <span>
                  Password changes are disabled for temporary demo accounts. Create a free account
                  to keep your own data with full security controls.
                </span>
              </div>
            ) : (
              <form className="form-stack" onSubmit={handleChangePassword} noValidate>
                {pwdFormError && (
                  <div className="form-alert form-alert--error" role="alert">
                    <AlertCircle size={18} aria-hidden="true" style={{ flexShrink: 0, marginTop: 1 }} />
                    <span>{pwdFormError}</span>
                  </div>
                )}

                <div className="field">
                  <label htmlFor="pwd-current" className="field-label">
                    Current Password <span className="field-required">*</span>
                  </label>
                  <div className="input-group">
                    <input
                      id="pwd-current"
                      type={showPasswords ? 'text' : 'password'}
                      autoComplete="current-password"
                      className={`field-control ${pwdErrors.currentPassword ? 'field-control--error' : ''}`}
                      value={currentPassword}
                      onChange={(e) => {
                        setCurrentPassword(e.target.value);
                        setPwdErrors((prev) => ({ ...prev, currentPassword: undefined }));
                      }}
                    />
                    <button
                      type="button"
                      className="input-group-btn"
                      onClick={() => setShowPasswords((p) => !p)}
                      aria-label={showPasswords ? 'Hide passwords' : 'Show passwords'}
                    >
                      {showPasswords ? <EyeOff size={18} aria-hidden="true" /> : <Eye size={18} aria-hidden="true" />}
                    </button>
                  </div>
                  {pwdErrors.currentPassword && (
                    <span className="field-error" role="alert">{pwdErrors.currentPassword}</span>
                  )}
                </div>

                <div className="field">
                  <label htmlFor="pwd-new" className="field-label">
                    New Password <span className="field-required">*</span>
                  </label>
                  <input
                    id="pwd-new"
                    type={showPasswords ? 'text' : 'password'}
                    autoComplete="new-password"
                    className={`field-control ${pwdErrors.newPassword ? 'field-control--error' : ''}`}
                    value={newPassword}
                    maxLength={72}
                    onChange={(e) => {
                      setNewPassword(e.target.value);
                      setPwdErrors((prev) => ({ ...prev, newPassword: undefined }));
                    }}
                  />
                  {pwdErrors.newPassword && (
                    <span className="field-error" role="alert">{pwdErrors.newPassword}</span>
                  )}
                  <ul className="password-rules" aria-label="New password requirements">
                    {PASSWORD_RULES.map((rule) => {
                      const met = rule.test(newPassword);
                      return (
                        <li key={rule.id} className={`password-rule ${met ? 'password-rule--met' : ''}`}>
                          {met ? <CheckCircle2 size={13} aria-hidden="true" /> : <Circle size={13} aria-hidden="true" />}
                          <span>{rule.label}</span>
                        </li>
                      );
                    })}
                  </ul>
                </div>

                <div className="field">
                  <label htmlFor="pwd-confirm" className="field-label">
                    Confirm New Password <span className="field-required">*</span>
                  </label>
                  <input
                    id="pwd-confirm"
                    type={showPasswords ? 'text' : 'password'}
                    autoComplete="new-password"
                    className={`field-control ${pwdErrors.confirmPassword ? 'field-control--error' : ''}`}
                    value={confirmPassword}
                    onChange={(e) => {
                      setConfirmPassword(e.target.value);
                      setPwdErrors((prev) => ({ ...prev, confirmPassword: undefined }));
                    }}
                  />
                  {pwdErrors.confirmPassword && (
                    <span className="field-error" role="alert">{pwdErrors.confirmPassword}</span>
                  )}
                </div>

                <div>
                  <button type="submit" className="btn btn-primary" disabled={savingPwd}>
                    <Lock size={16} aria-hidden="true" />
                    <span>{savingPwd ? 'Updating...' : 'Update Password'}</span>
                  </button>
                </div>
              </form>
            )}
          </section>
        </div>
      )}
    </>
  );
}

export default SettingsPage;
