import { useCallback, useEffect, useState } from 'react';
import { Copy, Pencil, PiggyBank, Plus, Trash2, AlertTriangle } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { deleteBudget, listBudgets } from '../services/budgetService';
import { listCategories } from '../services/categoryService';
import { KpiCard } from '../components/ui/KpiCard';
import { StatusBadge } from '../components/ui/StatusBadge';
import { CategoryIcon } from '../components/ui/CategoryIcon';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { KpiSkeletonGrid, LoadingSkeleton } from '../components/feedback/LoadingSkeleton';
import { EmptyState } from '../components/feedback/EmptyState';
import { ErrorState } from '../components/feedback/ErrorState';
import { BudgetModal } from '../components/forms/BudgetModal';
import { CopyBudgetsModal } from '../components/forms/CopyBudgetsModal';
import { BUDGET_STATUS_META } from '../utils/constants';
import {
  formatMoney,
  formatMonthYear,
  formatPercent,
  getCurrentYearMonth,
  getMonthOptions,
  getYearOptions,
} from '../utils/format';
import { extractApiError, isCanceledError } from '../utils/errorUtils';

export function BudgetsPage() {
  const { currency } = useAuth();
  const toast = useToast();
  const current = getCurrentYearMonth();

  const [year, setYear] = useState(current.year);
  const [month, setMonth] = useState(current.month);
  const [data, setData] = useState(null);
  const [expenseCategories, setExpenseCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refreshTick, setRefreshTick] = useState(0);

  const [budgetModalOpen, setBudgetModalOpen] = useState(false);
  const [editingBudget, setEditingBudget] = useState(null);
  const [copyModalOpen, setCopyModalOpen] = useState(false);
  const [deletingBudget, setDeletingBudget] = useState(null);
  const [deleteBusy, setDeleteBusy] = useState(false);

  const reload = useCallback(() => {
    setLoading(true);
    setError('');
    setRefreshTick((t) => t + 1);
  }, []);

  useEffect(() => {
    const onRefresh = () => reload();
    window.addEventListener('spendwise:data-refresh', onRefresh);
    return () => window.removeEventListener('spendwise:data-refresh', onRefresh);
  }, [reload]);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    Promise.all([
      listBudgets({ year, month }, controller.signal),
      listCategories({ type: 'EXPENSE', includeArchived: false }, controller.signal),
    ])
      .then(([budgetRes, catRes]) => {
        if (!active) return;
        setData(budgetRes);
        setExpenseCategories(Array.isArray(catRes) ? catRes : []);
        setError('');
      })
      .catch((err) => {
        if (!active || isCanceledError(err)) return;
        setError(extractApiError(err, 'Could not load budgets.').message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [year, month, refreshTick]);

  const handleBudgetSaved = (_, isEdit) => {
    setBudgetModalOpen(false);
    setEditingBudget(null);
    toast.success(isEdit ? 'Budget updated.' : 'Budget created.');
    reload();
  };

  const handleCopied = (result, dest) => {
    setCopyModalOpen(false);
    const copiedCount = result?.copiedCount ?? result?.createdCount ?? '';
    toast.success(
      copiedCount !== ''
        ? `Copied ${copiedCount} budget(s) to ${formatMonthYear(dest.targetYear, dest.targetMonth)}.`
        : `Budgets copied to ${formatMonthYear(dest.targetYear, dest.targetMonth)}.`
    );
    setYear(dest.targetYear);
    setMonth(dest.targetMonth);
    reload();
  };

  const handleConfirmDelete = async () => {
    if (!deletingBudget) return;
    setDeleteBusy(true);
    try {
      await deleteBudget(deletingBudget.id);
      toast.success('Budget deleted. Associated transactions are preserved.');
      setDeletingBudget(null);
      reload();
    } catch (err) {
      toast.error(extractApiError(err, 'Could not delete budget.').message);
    } finally {
      setDeleteBusy(false);
    }
  };

  const items = Array.isArray(data?.items) ? data.items : [];
  const monthLabel = formatMonthYear(year, month);
  const overspentPositive = data?.totalOverspent && data.totalOverspent !== '0.00';

  return (
    <>
      <div className="page-header">
        <div>
          <h1 className="page-heading">Budgets</h1>
          <p className="page-subtitle">
            Track monthly expense limits and alerts for <strong>{monthLabel}</strong>
            {data?.alertThresholdPct !== undefined ? ` (warning at ${data.alertThresholdPct}%)` : ''}.
          </p>
        </div>
        <div className="page-actions">
          <select
            aria-label="Budget month"
            className="field-control"
            style={{ width: 'auto', minWidth: 132 }}
            value={month}
            onChange={(e) => {
              const nextMonth = Number(e.target.value);
              if (nextMonth !== month) {
                setLoading(true);
                setError('');
                setMonth(nextMonth);
              }
            }}
          >
            {getMonthOptions().map((opt) => (
              <option key={opt.value} value={opt.value}>{opt.label}</option>
            ))}
          </select>
          <select
            aria-label="Budget year"
            className="field-control"
            style={{ width: 'auto', minWidth: 96 }}
            value={year}
            onChange={(e) => {
              const nextYear = Number(e.target.value);
              if (nextYear !== year) {
                setLoading(true);
                setError('');
                setYear(nextYear);
              }
            }}
          >
            {getYearOptions().map((y) => (
              <option key={y} value={y}>{y}</option>
            ))}
          </select>
          <button type="button" className="btn btn-secondary" onClick={() => setCopyModalOpen(true)}>
            <Copy size={16} aria-hidden="true" />
            <span>Copy Month</span>
          </button>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => {
              setEditingBudget(null);
              setBudgetModalOpen(true);
            }}
          >
            <Plus size={16} aria-hidden="true" />
            <span>New Budget</span>
          </button>
        </div>
      </div>

      {loading ? (
        <>
          <KpiSkeletonGrid count={4} />
          <LoadingSkeleton rows={3} height={110} />
        </>
      ) : error ? (
        <ErrorState message={error} onRetry={reload} />
      ) : (
        <>
          <div className="kpi-grid">
            <KpiCard
              label="Total Budget Limit"
              value={formatMoney(data?.totalBudgetLimit, currency)}
              icon={<PiggyBank size={18} />}
              tone="primary"
              meta={`${items.length} category budget(s)`}
            />
            <KpiCard
              label="Total Spent"
              value={formatMoney(data?.totalSpent, currency)}
              valueTone={overspentPositive ? 'expense' : ''}
              icon={<AlertTriangle size={18} />}
              tone={overspentPositive ? 'expense' : 'secondary'}
              meta={`Against ${monthLabel} limits`}
            />
            <KpiCard
              label="Total Remaining"
              value={formatMoney(data?.totalRemaining, currency)}
              valueTone={String(data?.totalRemaining || '').startsWith('-') ? 'expense' : 'income'}
              tone="income"
              meta="Budget limit minus actual spending"
            />
            <KpiCard
              label="Net Overspent (All Budgets)"
              value={formatMoney(data?.totalOverspent, currency)}
              valueTone={overspentPositive ? 'expense' : ''}
              tone={overspentPositive ? 'expense' : 'primary'}
              meta={
                overspentPositive
                  ? 'Aggregate spending exceeds total limit'
                  : items.some((i) => i.status === 'EXCEEDED')
                    ? 'Within total limit (see exceeded category cards)'
                    : 'No overspending recorded'
              }
            />
          </div>

          {items.length === 0 ? (
            <EmptyState
              title={`No budgets for ${monthLabel}`}
              message="Create a category budget or copy limits from a previous month to monitor spending."
              action={
                <div className="page-actions" style={{ justifyContent: 'center' }}>
                  <button type="button" className="btn btn-secondary btn-sm" onClick={() => setCopyModalOpen(true)}>
                    <Copy size={14} aria-hidden="true" />
                    <span>Copy from another month</span>
                  </button>
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    onClick={() => {
                      setEditingBudget(null);
                      setBudgetModalOpen(true);
                    }}
                  >
                    <Plus size={14} aria-hidden="true" />
                    <span>Create Budget</span>
                  </button>
                </div>
              }
            />
          ) : (
            <div className="budget-grid">
              {items.map((item) => {
                const statusMeta = BUDGET_STATUS_META[item.status] || { label: item.status, variant: 'neutral' };
                const rawPct = Number(item.utilizationPercent);
                const visualWidth = Number.isFinite(rawPct) ? Math.min(100, Math.max(0, rawPct)) : 0;
                const fillClass =
                  statusMeta.variant === 'expense'
                    ? 'progress-fill--expense'
                    : statusMeta.variant === 'warning'
                      ? 'progress-fill--warning'
                      : 'progress-fill--income';
                const remainingNegative = String(item.remainingAmount || '').startsWith('-');
                const hasOverspend = item.overspentAmount && item.overspentAmount !== '0.00';

                return (
                  <article key={item.id} className="budget-card">
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 'var(--space-2)' }}>
                      <div className="txn-cell-cat" style={{ minWidth: 0 }}>
                        <span
                          className="cat-dot"
                          style={{ backgroundColor: item.categoryColorHex || '#64748B' }}
                        >
                          <CategoryIcon name={item.categoryIcon} size={15} />
                        </span>
                        <div style={{ minWidth: 0 }}>
                          <h2 style={{ fontSize: 'var(--text-base)', fontWeight: 700, overflowWrap: 'anywhere' }}>
                            {item.categoryName}
                          </h2>
                          {item.categoryArchived && (
                            <span className="field-hint">Archived category (historical)</span>
                          )}
                        </div>
                      </div>
                      <StatusBadge variant={statusMeta.variant}>{statusMeta.label}</StatusBadge>
                    </div>

                    <div>
                      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 'var(--text-xs)', marginBottom: 6 }}>
                        <span className="text-muted">Utilization</span>
                        <strong className="tabular-nums">{formatPercent(item.utilizationPercent, { fallback: '0.00%' })}</strong>
                      </div>
                      <div
                        className="progress-track"
                        role="progressbar"
                        aria-label={`${item.categoryName} budget utilization`}
                        aria-valuenow={Math.round(visualWidth)}
                        aria-valuemin={0}
                        aria-valuemax={100}
                        aria-valuetext={`${formatPercent(item.utilizationPercent, { fallback: '0.00%' })} used`}
                      >
                        <div className={`progress-fill ${fillClass}`} style={{ width: `${visualWidth}%` }} />
                      </div>
                    </div>

                    <div className="budget-metrics">
                      <div>
                        <div className="budget-metric-label">Spent</div>
                        <div className="budget-metric-value tabular-nums">{formatMoney(item.spentAmount, currency)}</div>
                      </div>
                      <div>
                        <div className="budget-metric-label">Limit</div>
                        <div className="budget-metric-value tabular-nums">{formatMoney(item.amountLimit, currency)}</div>
                      </div>
                      <div>
                        <div className="budget-metric-label">Remaining</div>
                        <div className={`budget-metric-value tabular-nums ${remainingNegative ? 'text-expense' : 'text-income'}`}>
                          {formatMoney(item.remainingAmount, currency)}
                        </div>
                      </div>
                      <div>
                        <div className="budget-metric-label">Overspent</div>
                        <div className={`budget-metric-value tabular-nums ${hasOverspend ? 'text-expense' : ''}`}>
                          {formatMoney(item.overspentAmount, currency)}
                        </div>
                      </div>
                    </div>

                    <div className="category-card-actions">
                      <button
                        type="button"
                        className="btn btn-ghost btn-sm"
                        onClick={() => {
                          setEditingBudget(item);
                          setBudgetModalOpen(true);
                        }}
                      >
                        <Pencil size={14} aria-hidden="true" />
                        <span>Edit</span>
                      </button>
                      <button
                        type="button"
                        className="btn btn-ghost btn-sm"
                        onClick={() => setDeletingBudget(item)}
                      >
                        <Trash2 size={14} aria-hidden="true" />
                        <span>Delete</span>
                      </button>
                    </div>
                  </article>
                );
              })}
            </div>
          )}
        </>
      )}

      <BudgetModal
        open={budgetModalOpen}
        onClose={() => {
          setBudgetModalOpen(false);
          setEditingBudget(null);
        }}
        initialValues={editingBudget}
        expenseCategories={expenseCategories}
        year={year}
        month={month}
        onSuccess={handleBudgetSaved}
      />

      <CopyBudgetsModal
        open={copyModalOpen}
        onClose={() => setCopyModalOpen(false)}
        targetYear={year}
        targetMonth={month}
        onSuccess={handleCopied}
      />

      <ConfirmDialog
        open={Boolean(deletingBudget)}
        title="Delete Budget?"
        message={
          deletingBudget
            ? `Delete the ${formatMonthYear(deletingBudget.budgetYear, deletingBudget.budgetMonth)} budget for "${deletingBudget.categoryName}"? Existing transactions will not be deleted.`
            : ''
        }
        confirmLabel="Delete"
        danger
        loading={deleteBusy}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeletingBudget(null)}
      />
    </>
  );
}

export default BudgetsPage;
