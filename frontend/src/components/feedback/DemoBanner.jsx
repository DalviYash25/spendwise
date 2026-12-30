import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { FlaskConical, RotateCcw, UserPlus } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { ConfirmDialog } from '../ui/ConfirmDialog';
import { extractApiError } from '../../utils/errorUtils';

export function DemoBanner({ onDataReset }) {
  const { isDemo, resetDemo, logout } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [resetting, setResetting] = useState(false);

  if (!isDemo) return null;

  const handleReset = async () => {
    setResetting(true);
    try {
      const res = await resetDemo();
      toast.success(
        `Demo reset complete (${res.seededTransactions} transactions, ${res.seededBudgets} budgets).`
      );
      setConfirmOpen(false);
      if (typeof onDataReset === 'function') {
        onDataReset();
      }
      window.dispatchEvent(new CustomEvent('spendwise:data-refresh'));
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to reset demo data.');
      toast.error(parsed.message);
    } finally {
      setResetting(false);
    }
  };

  const handleCreateRealAccount = async () => {
    await logout();
    navigate('/register');
  };

  return (
    <>
      <div className="demo-banner" role="region" aria-label="Interactive demo notice">
        <div className="demo-banner-info">
          <FlaskConical size={16} aria-hidden="true" />
          <span>
            <strong>Demo Mode:</strong> Exploring an isolated temporary account with synthetic sample data.
          </span>
        </div>
        <div className="demo-banner-actions">
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => setConfirmOpen(true)}
          >
            <RotateCcw size={14} aria-hidden="true" />
            <span>Reset Demo Data</span>
          </button>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={handleCreateRealAccount}
          >
            <UserPlus size={14} aria-hidden="true" />
            <span>Create Free Account</span>
          </button>
          <Link to="/settings" className="btn btn-ghost btn-sm">
            Details
          </Link>
        </div>
      </div>

      <ConfirmDialog
        open={confirmOpen}
        title="Reset Demo Data?"
        message="This will clear your current demo edits and restore the baseline 6-month synthetic sample dataset."
        confirmLabel="Reset Data"
        loading={resetting}
        onConfirm={handleReset}
        onCancel={() => setConfirmOpen(false)}
      />
    </>
  );
}

export default DemoBanner;
