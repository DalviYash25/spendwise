import { useCallback, useEffect, useState } from 'react';
import { Download, FileSpreadsheet } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import {
  exportTransactionsCsv,
  getMonthlyReport,
  getTransactionReportSummary,
  triggerCsvDownload,
} from '../services/reportService';
import { listCategories } from '../services/categoryService';
import { KpiCard } from '../components/ui/KpiCard';
import { StatusBadge } from '../components/ui/StatusBadge';
import { KpiSkeletonGrid, LoadingSkeleton } from '../components/feedback/LoadingSkeleton';
import { EmptyState } from '../components/feedback/EmptyState';
import { ErrorState } from '../components/feedback/ErrorState';
import { BUDGET_STATUS_META, PAYMENT_METHOD_LABELS, PAYMENT_METHODS, TRANSACTION_TYPES } from '../utils/constants';
import {
  formatMoney,
  formatMonthYear,
  formatPercent,
  getCurrentYearMonth,
  getMonthDateBounds,
  getMonthOptions,
  getYearOptions,
} from '../utils/format';
import { validateDateRange } from '../utils/validation';
import { extractApiError, isCanceledError } from '../utils/errorUtils';

export function ReportsPage() {
  const { currency } = useAuth();
  const toast = useToast();
  const current = getCurrentYearMonth();

  const [year, setYear] = useState(current.year);
  const [month, setMonth] = useState(current.month);
  const [monthlyReport, setMonthlyReport] = useState(null);
  const [monthlyLoading, setMonthlyLoading] = useState(true);
  const [monthlyError, setMonthlyError] = useState('');

  const [categories, setCategories] = useState([]);
  const [filters, setFilters] = useState({
    type: '',
    categoryId: '',
    paymentMethod: '',
    startDate: '',
    endDate: '',
  });
  const [summaryReport, setSummaryReport] = useState(null);
  const [summaryLoading, setSummaryLoading] = useState(true);
  const [summaryError, setSummaryError] = useState('');
  const [exporting, setExporting] = useState(false);
  const [refreshTick, setRefreshTick] = useState(0);

  const dateRangeError = validateDateRange(filters.startDate, filters.endDate);

  const reload = useCallback(() => {
    setMonthlyLoading(true);
    setSummaryLoading(true);
    setMonthlyError('');
    setSummaryError('');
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
    listCategories({ includeArchived: true }, controller.signal)
      .then((res) => {
        if (active) setCategories(Array.isArray(res) ? res : []);
      })
      .catch(() => {});
    return () => {
      active = false;
      controller.abort();
    };
  }, [refreshTick]);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;
    getMonthlyReport({ year, month }, controller.signal)
      .then((res) => {
        if (!active) return;
        setMonthlyReport(res);
        setMonthlyError('');
      })
      .catch((err) => {
        if (!active || isCanceledError(err)) return;
        setMonthlyError(extractApiError(err, 'Could not load monthly report.').message);
      })
      .finally(() => {
        if (active) setMonthlyLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [year, month, refreshTick]);

  useEffect(() => {
    if (dateRangeError) return undefined;
    const controller = new AbortController();
    let active = true;
    getTransactionReportSummary(filters, controller.signal)
      .then((res) => {
        if (!active) return;
        setSummaryReport(res);
        setSummaryError('');
      })
      .catch((err) => {
        if (!active || isCanceledError(err)) return;
        setSummaryError(extractApiError(err, 'Could not load filtered summary.').message);
      })
      .finally(() => {
        if (active) setSummaryLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [filters, dateRangeError, refreshTick]);

  const handleDownloadCsv = async (targetFilters, label) => {
    setExporting(true);
    try {
      const { blob, filename } = await exportTransactionsCsv(targetFilters);
      triggerCsvDownload(blob, filename);
      toast.success(`${label} CSV downloaded.`);
    } catch (err) {
      toast.error(extractApiError(err, 'CSV download failed.').message);
    } finally {
      setExporting(false);
    }
  };

  const monthLabel = formatMonthYear(year, month);
  const mSummary = monthlyReport?.summary;
  const expenseList = Array.isArray(monthlyReport?.expenseBreakdown) ? monthlyReport.expenseBreakdown : [];
  const incomeList = Array.isArray(monthlyReport?.incomeBreakdown) ? monthlyReport.incomeBreakdown : [];
  const pmList = Array.isArray(monthlyReport?.paymentMethodBreakdown) ? monthlyReport.paymentMethodBreakdown : [];
  const budgetVariance = Array.isArray(monthlyReport?.budgetVariance) ? monthlyReport.budgetVariance : [];

  return (
    <>
      <div className="page-header">
        <div>
          <h1 className="page-heading">Reports &amp; Export</h1>
          <p className="page-subtitle">
            Generate monthly financial summaries and download UTF-8 formula-injection-safe CSV files.
          </p>
        </div>
        <div className="page-actions">
          <select
            aria-label="Report month"
            className="field-control"
            style={{ width: 'auto', minWidth: 132 }}
            value={month}
            onChange={(e) => {
              const nextMonth = Number(e.target.value);
              if (nextMonth !== month) {
                setMonthlyLoading(true);
                setMonth(nextMonth);
              }
            }}
          >
            {getMonthOptions().map((opt) => (
              <option key={opt.value} value={opt.value}>{opt.label}</option>
            ))}
          </select>
          <select
            aria-label="Report year"
            className="field-control"
            style={{ width: 'auto', minWidth: 96 }}
            value={year}
            onChange={(e) => {
              const nextYear = Number(e.target.value);
              if (nextYear !== year) {
                setMonthlyLoading(true);
                setYear(nextYear);
              }
            }}
          >
            {getYearOptions().map((y) => (
              <option key={y} value={y}>{y}</option>
            ))}
          </select>
          <button
            type="button"
            className="btn btn-primary"
            disabled={exporting}
            onClick={() => handleDownloadCsv(getMonthDateBounds(year, month), monthLabel)}
          >
            <Download size={16} aria-hidden="true" />
            <span>{exporting ? 'Exporting...' : `Export ${monthLabel} CSV`}</span>
          </button>
        </div>
      </div>

      {monthlyLoading ? (
        <KpiSkeletonGrid count={4} />
      ) : monthlyError ? (
        <ErrorState message={monthlyError} onRetry={reload} />
      ) : (
        <>
          <div className="kpi-grid">
            <KpiCard
              label={`Income (${monthLabel})`}
              value={formatMoney(mSummary?.income, currency)}
              valueTone="income"
              meta={`${mSummary?.transactionCount ?? 0} total transactions`}
            />
            <KpiCard
              label={`Expenses (${monthLabel})`}
              value={formatMoney(mSummary?.expense, currency)}
              valueTone="expense"
              meta={`Daily avg: ${formatMoney(mSummary?.averageDailyExpense, currency)}`}
            />
            <KpiCard
              label="Net Savings"
              value={formatMoney(mSummary?.netSavings, currency)}
              valueTone={String(mSummary?.netSavings || '').startsWith('-') ? 'expense' : 'income'}
              meta="Monthly income minus expenses"
            />
            <KpiCard
              label="Savings Rate"
              value={formatPercent(mSummary?.savingsRatePercent, { fallback: 'Not available' })}
              meta="Not available when income is zero"
            />
          </div>

          <div className="grid-2">
            <section className="card" aria-label="Monthly expense breakdown">
              <div className="card-header">
                <h2 className="card-title">Expense Breakdown ({monthLabel})</h2>
              </div>
              {expenseList.length === 0 ? (
                <EmptyState inline title="No expenses recorded" message={`No expense entries for ${monthLabel}.`} />
              ) : (
                <div className="table-wrap">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Category</th>
                        <th className="text-right">Txns</th>
                        <th className="text-right">Share</th>
                        <th className="text-right">Amount</th>
                      </tr>
                    </thead>
                    <tbody>
                      {expenseList.map((row) => (
                        <tr key={row.categoryId}>
                          <td>{row.categoryName}{row.categoryArchived ? ' (Archived)' : ''}</td>
                          <td className="text-right tabular-nums">{row.transactionCount}</td>
                          <td className="text-right tabular-nums">{formatPercent(row.sharePercent, { fallback: '—' })}</td>
                          <td className="text-right tabular-nums text-expense">{formatMoney(row.amount, currency)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            <section className="card" aria-label="Monthly income breakdown">
              <div className="card-header">
                <h2 className="card-title">Income Breakdown ({monthLabel})</h2>
              </div>
              {incomeList.length === 0 ? (
                <EmptyState inline title="No income recorded" message={`No income entries for ${monthLabel}.`} />
              ) : (
                <div className="table-wrap">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Category</th>
                        <th className="text-right">Txns</th>
                        <th className="text-right">Share</th>
                        <th className="text-right">Amount</th>
                      </tr>
                    </thead>
                    <tbody>
                      {incomeList.map((row) => (
                        <tr key={row.categoryId}>
                          <td>{row.categoryName}{row.categoryArchived ? ' (Archived)' : ''}</td>
                          <td className="text-right tabular-nums">{row.transactionCount}</td>
                          <td className="text-right tabular-nums">{formatPercent(row.sharePercent, { fallback: '—' })}</td>
                          <td className="text-right tabular-nums text-income">{formatMoney(row.amount, currency)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          </div>

          <div className="grid-2">
            <section className="card" aria-label="Payment method breakdown">
              <div className="card-header">
                <h2 className="card-title">Payment Method Summary</h2>
              </div>
              {pmList.length === 0 ? (
                <EmptyState inline title="No payment data" message={`No transactions found for ${monthLabel}.`} />
              ) : (
                <div className="table-wrap">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Method</th>
                        <th>Type</th>
                        <th className="text-right">Txns</th>
                        <th className="text-right">Total</th>
                      </tr>
                    </thead>
                    <tbody>
                      {pmList.map((row, idx) => (
                        <tr key={`${row.paymentMethod}-${row.type}-${idx}`}>
                          <td>{PAYMENT_METHOD_LABELS[row.paymentMethod] || row.paymentMethod}</td>
                          <td>
                            <StatusBadge variant={row.type === 'INCOME' ? 'income' : 'expense'} icon={false}>
                              {row.type === 'INCOME' ? 'Income' : 'Expense'}
                            </StatusBadge>
                          </td>
                          <td className="text-right tabular-nums">{row.transactionCount}</td>
                          <td className="text-right tabular-nums">{formatMoney(row.totalAmount, currency)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            <section className="card" aria-label="Budget variance">
              <div className="card-header">
                <h2 className="card-title">Budget Variance ({monthLabel})</h2>
              </div>
              {budgetVariance.length === 0 ? (
                <EmptyState inline title="No budgets configured" message={`Create budgets for ${monthLabel} to track variance.`} />
              ) : (
                <div className="table-wrap">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Category</th>
                        <th className="text-right">Limit</th>
                        <th className="text-right">Spent</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {budgetVariance.map((row) => {
                        const meta = BUDGET_STATUS_META[row.status] || { label: row.status, variant: 'neutral' };
                        return (
                          <tr key={row.id}>
                            <td>{row.categoryName}</td>
                            <td className="text-right tabular-nums">{formatMoney(row.amountLimit, currency)}</td>
                            <td className="text-right tabular-nums">{formatMoney(row.spentAmount, currency)}</td>
                            <td>
                              <StatusBadge variant={meta.variant}>{meta.label}</StatusBadge>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          </div>
        </>
      )}

      <section className="card" aria-label="Custom filtered transaction report">
        <div className="card-header">
          <div>
            <h2 className="card-title">
              <FileSpreadsheet size={18} aria-hidden="true" />
              <span>Custom Transaction Summary &amp; CSV Export</span>
            </h2>
            <p className="card-subtitle">
              Filter any date range, type, category, or payment method. CSV files are generated server-side with formula-injection protection.
            </p>
          </div>
          <button
            type="button"
            className="btn btn-secondary"
            disabled={exporting || Boolean(dateRangeError)}
            onClick={() => handleDownloadCsv(filters, 'Filtered transactions')}
          >
            <Download size={16} aria-hidden="true" />
            <span>Download Filtered CSV</span>
          </button>
        </div>

        <div className="filter-bar" style={{ marginBottom: 'var(--space-4)' }}>
          <div className="field">
            <label htmlFor="rpt-type" className="field-label">Type</label>
            <select
              id="rpt-type"
              className="field-control"
              value={filters.type}
              onChange={(e) => {
                setSummaryLoading(true);
                setFilters((prev) => ({ ...prev, type: e.target.value }));
              }}
            >
              <option value="">All types</option>
              {TRANSACTION_TYPES.map((opt) => (
                <option key={opt.value} value={opt.value}>{opt.label}</option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="rpt-cat" className="field-label">Category</label>
            <select
              id="rpt-cat"
              className="field-control"
              value={filters.categoryId}
              onChange={(e) => {
                setSummaryLoading(true);
                setFilters((prev) => ({ ...prev, categoryId: e.target.value }));
              }}
            >
              <option value="">All categories</option>
              {categories.map((cat) => (
                <option key={cat.id} value={cat.id}>
                  {cat.name}{cat.isArchived ? ' (Archived)' : ''}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="rpt-pm" className="field-label">Payment Method</label>
            <select
              id="rpt-pm"
              className="field-control"
              value={filters.paymentMethod}
              onChange={(e) => {
                setSummaryLoading(true);
                setFilters((prev) => ({ ...prev, paymentMethod: e.target.value }));
              }}
            >
              <option value="">All methods</option>
              {PAYMENT_METHODS.map((pm) => (
                <option key={pm.value} value={pm.value}>{pm.label}</option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="rpt-start" className="field-label">Start Date</label>
            <input
              id="rpt-start"
              type="date"
              className="field-control"
              value={filters.startDate}
              onChange={(e) => {
                const next = { ...filters, startDate: e.target.value };
                setFilters(next);
                setSummaryLoading(!validateDateRange(next.startDate, next.endDate));
              }}
            />
          </div>
          <div className="field">
            <label htmlFor="rpt-end" className="field-label">End Date</label>
            <input
              id="rpt-end"
              type="date"
              className="field-control"
              value={filters.endDate}
              onChange={(e) => {
                const next = { ...filters, endDate: e.target.value };
                setFilters(next);
                setSummaryLoading(!validateDateRange(next.startDate, next.endDate));
              }}
            />
          </div>
        </div>

        {dateRangeError && (
          <p className="field-error" role="alert" style={{ marginBottom: 'var(--space-3)' }}>
            {dateRangeError}
          </p>
        )}

        {summaryLoading ? (
          <LoadingSkeleton rows={2} height={48} />
        ) : summaryError ? (
          <ErrorState inline message={summaryError} onRetry={reload} />
        ) : (
          <div className="kpi-grid">
            <KpiCard
              label="Matching Records"
              value={String(summaryReport?.recordCount ?? 0)}
              meta="Transactions matching active filters"
            />
            <KpiCard
              label="Total Income"
              value={formatMoney(summaryReport?.totalIncome, currency)}
              valueTone="income"
            />
            <KpiCard
              label="Total Expenses"
              value={formatMoney(summaryReport?.totalExpense, currency)}
              valueTone="expense"
            />
            <KpiCard
              label="Net Cash Flow"
              value={formatMoney(summaryReport?.netCashFlow, currency)}
              valueTone={String(summaryReport?.netCashFlow || '').startsWith('-') ? 'expense' : 'income'}
            />
          </div>
        )}
      </section>
    </>
  );
}

export default ReportsPage;
