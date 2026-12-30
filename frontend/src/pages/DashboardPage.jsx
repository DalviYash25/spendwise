import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowDownRight,
  ArrowRight,
  ArrowUpRight,
  MinusCircle,
  PiggyBank,
  Plus,
  PlusCircle,
  ReceiptText,
  TrendingUp,
  Wallet,
} from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { getDashboardSummary } from '../services/dashboardService';
import { getIncomeVsExpense } from '../services/analyticsService';
import { listCategories } from '../services/categoryService';
import { KpiCard } from '../components/ui/KpiCard';
import { StatusBadge } from '../components/ui/StatusBadge';
import { CategoryIcon } from '../components/ui/CategoryIcon';
import { ChartContainer } from '../components/charts/ChartContainer';
import { KpiSkeletonGrid, LoadingSkeleton } from '../components/feedback/LoadingSkeleton';
import { EmptyState } from '../components/feedback/EmptyState';
import { ErrorState } from '../components/feedback/ErrorState';
import { TransactionModal } from '../components/forms/TransactionModal';
import { BUDGET_STATUS_META, PAYMENT_METHOD_LABELS } from '../utils/constants';
import {
  formatAxisAmount,
  formatDate,
  formatMoney,
  formatMonthYear,
  formatPercent,
  getCurrentYearMonth,
  getMonthOptions,
  getYearOptions,
  toChartNumber,
} from '../utils/format';
import { extractApiError, isCanceledError } from '../utils/errorUtils';

function getFirstName(fullName) {
  if (!fullName) return '';
  return fullName.trim().split(/\s+/)[0] || '';
}

export function DashboardPage() {
  const { user, currency } = useAuth();
  const toast = useToast();
  const current = getCurrentYearMonth();

  const [year, setYear] = useState(current.year);
  const [month, setMonth] = useState(current.month);
  const [summary, setSummary] = useState(null);
  const [trendData, setTrendData] = useState([]);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refreshTick, setRefreshTick] = useState(0);
  const [txnModalOpen, setTxnModalOpen] = useState(false);
  const [quickAddType, setQuickAddType] = useState('EXPENSE');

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
      getDashboardSummary({ year, month, recentLimit: 5 }, controller.signal),
      getIncomeVsExpense({ months: 6 }, controller.signal),
      listCategories({ includeArchived: true }, controller.signal),
    ])
      .then(([summaryRes, trendRes, catsRes]) => {
        if (!active) return;
        setSummary(summaryRes);
        const series = Array.isArray(trendRes?.series) ? trendRes.series : [];
        setTrendData(series);
        setCategories(Array.isArray(catsRes) ? catsRes : []);
        setError('');
      })
      .catch((err) => {
        if (!active || isCanceledError(err)) return;
        setError(extractApiError(err, 'Could not load dashboard summary.').message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [year, month, refreshTick]);

  const openQuickAdd = (type = 'EXPENSE') => {
    setQuickAddType(type);
    setTxnModalOpen(true);
  };

  const handleTransactionSaved = () => {
    setTxnModalOpen(false);
    toast.success('Transaction added.');
    reload();
  };

  const firstName = getFirstName(user?.fullName);
  const monthLabel = formatMonthYear(year, month);
  const allTime = summary?.allTime;
  const monthly = summary?.monthlySummary;
  const breakdown = Array.isArray(summary?.categoryBreakdown) ? summary.categoryBreakdown : [];
  const alerts = Array.isArray(summary?.budgetAlerts) ? summary.budgetAlerts : [];
  const recent = Array.isArray(summary?.recentTransactions) ? summary.recentTransactions : [];
  const budgetSummary = summary?.budgetSummary;

  const barChartData = trendData.map((item) => ({
    label: item.label || item.period || `${item.year}-${String(item.month).padStart(2, '0')}`,
    incomeRaw: item.income,
    expenseRaw: item.expense,
    income: toChartNumber(item.income),
    expense: toChartNumber(item.expense),
  }));

  const pieChartData = breakdown.map((item) => ({
    name: item.categoryArchived ? `${item.categoryName} (Archived)` : item.categoryName,
    value: toChartNumber(item.amount),
    amountRaw: item.amount,
    sharePercent: item.sharePercent,
    color: item.categoryColorHex || '#64748B',
  }));

  const balanceIsNegative = String(allTime?.availableBalance || '').startsWith('-');
  const netIsNegative = String(monthly?.netSavings || '').startsWith('-');

  return (
    <>
      <div className="page-header">
        <div>
          <h1 className="page-heading">
            {firstName ? `Welcome back, ${firstName}` : 'Dashboard'}
          </h1>
          <p className="page-subtitle">
            All-time account totals alongside monthly activity for <strong>{monthLabel}</strong>.
          </p>
        </div>
        <div className="page-actions">
          <select
            aria-label="Select dashboard month"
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
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
          <select
            aria-label="Select dashboard year"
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
              <option key={y} value={y}>
                {y}
              </option>
            ))}
          </select>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => openQuickAdd('EXPENSE')}
            disabled={categories.length === 0}
          >
            <Plus size={16} aria-hidden="true" />
            <span>Quick Add</span>
          </button>
        </div>
      </div>

      {loading ? (
        <>
          <KpiSkeletonGrid count={5} />
          <div className="grid-asymmetric">
            <div className="card">
              <LoadingSkeleton rows={5} height={46} />
            </div>
            <div className="card">
              <LoadingSkeleton rows={5} height={46} />
            </div>
          </div>
        </>
      ) : error ? (
        <ErrorState message={error} onRetry={reload} />
      ) : (
        <>
          <section aria-label="Account and monthly key metrics" className="dashboard-top-grid">
            <article className="balance-hero-card">
              <div>
                <div className="balance-hero-top">
                  <span className="balance-hero-label">Available Balance</span>
                  <span className="balance-scope-pill">
                    <Wallet size={12} aria-hidden="true" />
                    <span>All-Time</span>
                  </span>
                </div>
                <div
                  className={`balance-hero-value tabular-nums ${balanceIsNegative ? 'balance-hero-value--negative' : ''}`}
                  style={{ marginTop: 'var(--space-3)' }}
                >
                  {formatMoney(allTime?.availableBalance, currency)}
                </div>
                <p className="balance-hero-sub tabular-nums">
                  {allTime?.transactionCount ?? 0} total transactions recorded in INR
                </p>
              </div>

              <div className="balance-hero-actions">
                <button
                  type="button"
                  className="btn btn-sm btn-hero-income"
                  onClick={() => openQuickAdd('INCOME')}
                  disabled={categories.length === 0}
                >
                  <PlusCircle size={15} aria-hidden="true" />
                  <span>Add Income</span>
                </button>
                <button
                  type="button"
                  className="btn btn-sm btn-hero-expense"
                  onClick={() => openQuickAdd('EXPENSE')}
                  disabled={categories.length === 0}
                >
                  <MinusCircle size={15} aria-hidden="true" />
                  <span>Add Expense</span>
                </button>
              </div>
            </article>

            <div className="dashboard-metrics-stack">
              <KpiCard
                label="Total Income (All-Time)"
                value={formatMoney(allTime?.totalIncome, currency)}
                valueTone="income"
                icon={<ArrowUpRight size={18} />}
                tone="income"
                meta="Cumulative recorded income"
              />
              <KpiCard
                label="Total Expenses (All-Time)"
                value={formatMoney(allTime?.totalExpense, currency)}
                valueTone="expense"
                icon={<ArrowDownRight size={18} />}
                tone="expense"
                meta="Cumulative recorded expenses"
              />
              <KpiCard
                label={`Net Savings (${monthLabel})`}
                value={formatMoney(monthly?.netSavings, currency)}
                valueTone={netIsNegative ? 'expense' : 'income'}
                icon={<PiggyBank size={18} />}
                tone={netIsNegative ? 'expense' : 'secondary'}
                meta={`In: ${formatMoney(monthly?.income, currency)} · Out: ${formatMoney(monthly?.expense, currency)}`}
              />
              <KpiCard
                label={`Savings Rate (${monthLabel})`}
                value={formatPercent(monthly?.savingsRatePercent, { fallback: 'Not available' })}
                icon={<TrendingUp size={18} />}
                tone="teal"
                meta={`${monthly?.transactionCount ?? 0} transactions in ${monthLabel}`}
              />
            </div>
          </section>

          <div className="grid-asymmetric">
            <ChartContainer
              title="Income vs. Expenses"
              subtitle="Trailing 6 months comparison"
              summaryText={`6-month income versus expense chart showing ${barChartData.length} periods.`}
              actions={
                <Link to="/analytics" className="btn btn-ghost btn-sm">
                  <span>Full Analytics</span>
                  <ArrowRight size={14} aria-hidden="true" />
                </Link>
              }
            >
              {barChartData.every((d) => d.income === 0 && d.expense === 0) ? (
                <EmptyState
                  inline
                  title="No activity yet"
                  message="Add income or expense transactions to populate your 6-month trend."
                />
              ) : (
                <div className="chart-box">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={barChartData} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
                      <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" vertical={false} />
                      <XAxis dataKey="label" tick={{ fill: 'var(--chart-axis)', fontSize: 12 }} />
                      <YAxis
                        tickFormatter={(v) => formatAxisAmount(v, currency)}
                        tick={{ fill: 'var(--chart-axis)', fontSize: 12 }}
                        width={64}
                      />
                      <Tooltip
                        contentStyle={{
                          backgroundColor: 'var(--chart-tooltip-bg)',
                          borderColor: 'var(--chart-tooltip-border)',
                          borderRadius: '10px',
                          color: 'var(--text)',
                        }}
                        formatter={(value, name, props) => {
                          const raw = name === 'Income' ? props?.payload?.incomeRaw : props?.payload?.expenseRaw;
                          return [formatMoney(raw ?? value, currency), name];
                        }}
                      />
                      <Legend />
                      <Bar dataKey="income" name="Income" fill="var(--chart-income)" radius={[5, 5, 0, 0]} />
                      <Bar dataKey="expense" name="Expenses" fill="var(--chart-expense)" radius={[5, 5, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              )}
            </ChartContainer>

            <ChartContainer
              title="Category Spending"
              subtitle={monthLabel}
              summaryText={`Category spending breakdown for ${monthLabel} across ${pieChartData.length} categories.`}
            >
              {pieChartData.length === 0 ? (
                <EmptyState
                  inline
                  title="No expenses this month"
                  message={`No expense categories recorded for ${monthLabel}.`}
                />
              ) : (
                <>
                  <div className="chart-box chart-box--compact">
                    <ResponsiveContainer width="100%" height="100%">
                      <PieChart>
                        <Pie
                          data={pieChartData}
                          dataKey="value"
                          nameKey="name"
                          cx="50%"
                          cy="50%"
                          innerRadius={54}
                          outerRadius={86}
                          paddingAngle={2}
                        >
                          {pieChartData.map((entry, idx) => (
                            <Cell key={`${entry.name}-${idx}`} fill={entry.color} />
                          ))}
                        </Pie>
                        <Tooltip
                          contentStyle={{
                            backgroundColor: 'var(--chart-tooltip-bg)',
                            borderColor: 'var(--chart-tooltip-border)',
                            borderRadius: '10px',
                            color: 'var(--text)',
                          }}
                          formatter={(_, __, props) => [
                            `${formatMoney(props?.payload?.amountRaw, currency)} (${formatPercent(props?.payload?.sharePercent)})`,
                            props?.payload?.name,
                          ]}
                        />
                      </PieChart>
                    </ResponsiveContainer>
                  </div>
                  <ul className="chart-legend-list">
                    {pieChartData.slice(0, 6).map((item, idx) => (
                      <li key={`${item.name}-${idx}`} className="chart-legend-item">
                        <span style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', minWidth: 0 }}>
                          <span className="chart-legend-dot" style={{ backgroundColor: item.color }} aria-hidden="true" />
                          <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                            {item.name}
                          </span>
                        </span>
                        <span className="tabular-nums text-muted" style={{ flexShrink: 0 }}>
                          {formatMoney(item.amountRaw, currency)} · {formatPercent(item.sharePercent, { fallback: '—' })}
                        </span>
                      </li>
                    ))}
                  </ul>
                </>
              )}
            </ChartContainer>
          </div>

          <div className="grid-asymmetric">
            <section className="card" aria-label="Recent transactions">
              <div className="card-header">
                <div>
                  <h2 className="card-title">
                    <ReceiptText size={18} aria-hidden="true" />
                    <span>Recent Transactions</span>
                  </h2>
                  <p className="card-subtitle">Latest entries recorded in SpendWise</p>
                </div>
                <Link to="/transactions" className="btn btn-ghost btn-sm">
                  <span>View all</span>
                  <ArrowRight size={14} aria-hidden="true" />
                </Link>
              </div>
              {recent.length === 0 ? (
                <EmptyState
                  inline
                  title="No transactions yet"
                  message="Start tracking your income and expenses with your first transaction."
                  action={
                    <button type="button" className="btn btn-primary btn-sm" onClick={() => openQuickAdd('EXPENSE')}>
                      <Plus size={14} aria-hidden="true" />
                      <span>Add Transaction</span>
                    </button>
                  }
                />
              ) : (
                <ul className="clean-list">
                  {recent.map((txn) => (
                    <li key={txn.id} className="clean-list-row">
                      <div className="txn-cell-cat" style={{ minWidth: 0 }}>
                        <span
                          className="cat-dot"
                          style={{ backgroundColor: txn.categoryColorHex || '#64748B' }}
                        >
                          <CategoryIcon name={txn.categoryIcon} size={15} />
                        </span>
                        <div style={{ minWidth: 0 }}>
                          <div style={{ fontWeight: 600, fontSize: 'var(--text-sm)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                            {txn.title}
                          </div>
                          <div className="field-hint">
                            {txn.categoryName} · {PAYMENT_METHOD_LABELS[txn.paymentMethod] || txn.paymentMethod} · {formatDate(txn.transactionDate)}
                          </div>
                        </div>
                      </div>
                      <span
                        className={`tabular-nums ${txn.type === 'INCOME' ? 'text-income' : 'text-expense'}`}
                        style={{ flexShrink: 0 }}
                      >
                        {txn.type === 'INCOME' ? '+' : '-'}
                        {formatMoney(txn.amount, currency)}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </section>

            <section className="card" aria-label="Budget alerts summary">
              <div className="card-header">
                <div>
                  <h2 className="card-title">
                    <AlertTriangle size={18} aria-hidden="true" />
                    <span>Budget Alerts</span>
                  </h2>
                  <p className="card-subtitle">
                    {budgetSummary?.budgetCount
                      ? `${budgetSummary.budgetCount} budgets · ${formatPercent(budgetSummary.overallUtilizationPercent, { fallback: '0.00%' })} overall used`
                      : `No budgets set for ${monthLabel}`}
                  </p>
                </div>
                <Link to="/budgets" className="btn btn-ghost btn-sm">
                  <span>Manage</span>
                  <ArrowRight size={14} aria-hidden="true" />
                </Link>
              </div>
              {alerts.length === 0 ? (
                <EmptyState
                  inline
                  title={budgetSummary?.budgetCount ? 'All budgets on track' : 'No monthly budgets yet'}
                  message={
                    budgetSummary?.budgetCount
                      ? 'None of your budgets have reached your alert threshold this month.'
                      : `Create monthly budgets for ${monthLabel} to monitor spending limits.`
                  }
                />
              ) : (
                <ul className="clean-list">
                  {alerts.map((alert) => {
                    const meta = BUDGET_STATUS_META[alert.status] || { label: alert.status, variant: 'neutral' };
                    const rawPct = Number(alert.utilizationPercent);
                    const width = Number.isFinite(rawPct) ? Math.min(100, Math.max(0, rawPct)) : 0;
                    const fillCls =
                      meta.variant === 'expense'
                        ? 'progress-fill--expense'
                        : meta.variant === 'warning'
                          ? 'progress-fill--warning'
                          : 'progress-fill--income';
                    return (
                      <li key={alert.budgetId} className="clean-list-row">
                        <div className="alert-row-stack">
                          <div className="alert-row-head">
                            <span style={{ fontWeight: 600, fontSize: 'var(--text-sm)' }}>
                              {alert.categoryName}
                            </span>
                            <StatusBadge variant={meta.variant}>{meta.label}</StatusBadge>
                          </div>
                          <div
                            className="progress-track progress-track--slim"
                            role="progressbar"
                            aria-label={`${alert.categoryName} utilization`}
                            aria-valuenow={Math.round(width)}
                            aria-valuemin={0}
                            aria-valuemax={100}
                            aria-valuetext={`${formatPercent(alert.utilizationPercent)} used`}
                          >
                            <div className={`progress-fill ${fillCls}`} style={{ width: `${width}%` }} />
                          </div>
                          <div className="field-hint tabular-nums">
                            {formatPercent(alert.utilizationPercent)} used
                            {alert.overspentAmount && alert.overspentAmount !== '0.00'
                              ? ` · Overspent ${formatMoney(alert.overspentAmount, currency)}`
                              : ''}
                          </div>
                        </div>
                      </li>
                    );
                  })}
                </ul>
              )}
            </section>
          </div>
        </>
      )}

      <TransactionModal
        open={txnModalOpen}
        onClose={() => setTxnModalOpen(false)}
        initialValues={{ type: quickAddType }}
        categories={categories}
        onSuccess={handleTransactionSaved}
      />
    </>
  );
}

export default DashboardPage;
