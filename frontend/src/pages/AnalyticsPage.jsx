import { useCallback, useEffect, useState } from 'react';
import { ArrowDownRight, ArrowUpRight, Calendar, TrendingUp } from 'lucide-react';
import {
  Area,
  AreaChart,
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
import {
  comparePeriods,
  getCategoryBreakdown,
  getIncomeVsExpense,
  getMonthlySummary,
  getSpendingTrends,
} from '../services/analyticsService';
import { KpiCard } from '../components/ui/KpiCard';
import { ChartContainer } from '../components/charts/ChartContainer';
import { KpiSkeletonGrid, LoadingSkeleton } from '../components/feedback/LoadingSkeleton';
import { EmptyState } from '../components/feedback/EmptyState';
import { ErrorState } from '../components/feedback/ErrorState';
import {
  formatAxisAmount,
  formatMoney,
  formatMonthYear,
  formatPercent,
  getCurrentYearMonth,
  getMonthDateBounds,
  getMonthOptions,
  getYearOptions,
  shiftYearMonth,
  toChartNumber,
} from '../utils/format';
import { extractApiError, isCanceledError } from '../utils/errorUtils';

export function AnalyticsPage() {
  const { currency } = useAuth();
  const current = getCurrentYearMonth();

  const [monthsRange, setMonthsRange] = useState(6);
  const [selectedYear, setSelectedYear] = useState(current.year);
  const [selectedMonth, setSelectedMonth] = useState(current.month);
  const [trendGranularity, setTrendGranularity] = useState('DAILY');
  const [breakdownType, setBreakdownType] = useState('EXPENSE');

  const [incomeVsExpense, setIncomeVsExpense] = useState([]);
  const [breakdown, setBreakdown] = useState(null);
  const [trends, setTrends] = useState([]);
  const [monthlySummary, setMonthlySummary] = useState(null);
  const [comparison, setComparison] = useState(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refreshTick, setRefreshTick] = useState(0);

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

    const curBounds = getMonthDateBounds(selectedYear, selectedMonth);
    const prev = shiftYearMonth(selectedYear, selectedMonth, -1);
    const prevBounds = getMonthDateBounds(prev.year, prev.month);

    const trendBounds =
      trendGranularity === 'MONTHLY'
        ? {
            startDate: getMonthDateBounds(
              shiftYearMonth(selectedYear, selectedMonth, -(monthsRange - 1)).year,
              shiftYearMonth(selectedYear, selectedMonth, -(monthsRange - 1)).month
            ).startDate,
            endDate: curBounds.endDate,
          }
        : curBounds;

    Promise.all([
      getIncomeVsExpense({ months: monthsRange }, controller.signal),
      getCategoryBreakdown(
        { type: breakdownType, startDate: curBounds.startDate, endDate: curBounds.endDate },
        controller.signal
      ),
      getSpendingTrends(
        {
          granularity: trendGranularity,
          type: 'EXPENSE',
          startDate: trendBounds.startDate,
          endDate: trendBounds.endDate,
        },
        controller.signal
      ),
      getMonthlySummary({ year: selectedYear, month: selectedMonth }, controller.signal),
      comparePeriods(
        {
          currentStart: curBounds.startDate,
          currentEnd: curBounds.endDate,
          previousStart: prevBounds.startDate,
          previousEnd: prevBounds.endDate,
        },
        controller.signal
      ),
    ])
      .then(([iveRes, catRes, trendRes, summaryRes, compareRes]) => {
        if (!active) return;
        setIncomeVsExpense(Array.isArray(iveRes?.series) ? iveRes.series : []);
        setBreakdown(catRes);
        setTrends(Array.isArray(trendRes?.points) ? trendRes.points : []);
        setMonthlySummary(summaryRes);
        setComparison(compareRes);
        setError('');
      })
      .catch((err) => {
        if (!active || isCanceledError(err)) return;
        setError(extractApiError(err, 'Could not load analytics data.').message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [monthsRange, selectedYear, selectedMonth, trendGranularity, breakdownType, refreshTick]);

  const monthLabel = formatMonthYear(selectedYear, selectedMonth);
  const prevPeriod = shiftYearMonth(selectedYear, selectedMonth, -1);
  const prevLabel = formatMonthYear(prevPeriod.year, prevPeriod.month);

  const iveData = incomeVsExpense.map((pt) => ({
    label: pt.label,
    income: toChartNumber(pt.income),
    expense: toChartNumber(pt.expense),
    incomeRaw: pt.income,
    expenseRaw: pt.expense,
    netRaw: pt.net,
  }));

  const categories = Array.isArray(breakdown?.categories) ? breakdown.categories : [];
  const pieData = categories.map((item) => ({
    name: item.categoryArchived ? `${item.categoryName} (Archived)` : item.categoryName,
    value: toChartNumber(item.amount),
    amountRaw: item.amount,
    sharePercent: item.sharePercent,
    count: item.transactionCount,
    color: item.categoryColorHex || '#64748B',
  }));

  const trendData = trends.map((pt) => ({
    period: pt.period,
    amount: toChartNumber(pt.amount),
    amountRaw: pt.amount,
    count: pt.transactionCount,
  }));

  const hasIveActivity = iveData.some((d) => d.income > 0 || d.expense > 0);
  const hasTrendActivity = trendData.some((d) => d.amount > 0);
  const netNegative = String(monthlySummary?.netSavings || '').startsWith('-');
  const delta = comparison?.delta;

  return (
    <>
      <div className="page-header">
        <div>
          <h1 className="page-heading">Analytics</h1>
          <p className="page-subtitle">
            Server-computed financial comparisons, category share, and spending trends for{' '}
            <strong>{monthLabel}</strong>.
          </p>
        </div>
        <div className="page-actions">
          <select
            aria-label="Analytics month"
            className="field-control"
            style={{ width: 'auto', minWidth: 132 }}
            value={selectedMonth}
            onChange={(e) => {
              const nextMonth = Number(e.target.value);
              if (nextMonth !== selectedMonth) {
                setLoading(true);
                setSelectedMonth(nextMonth);
              }
            }}
          >
            {getMonthOptions().map((opt) => (
              <option key={opt.value} value={opt.value}>{opt.label}</option>
            ))}
          </select>
          <select
            aria-label="Analytics year"
            className="field-control"
            style={{ width: 'auto', minWidth: 96 }}
            value={selectedYear}
            onChange={(e) => {
              const nextYear = Number(e.target.value);
              if (nextYear !== selectedYear) {
                setLoading(true);
                setSelectedYear(nextYear);
              }
            }}
          >
            {getYearOptions().map((y) => (
              <option key={y} value={y}>{y}</option>
            ))}
          </select>
          <select
            aria-label="Lookback range"
            className="field-control"
            style={{ width: 'auto', minWidth: 120 }}
            value={monthsRange}
            onChange={(e) => {
              const nextRange = Number(e.target.value);
              if (nextRange !== monthsRange) {
                setLoading(true);
                setMonthsRange(nextRange);
              }
            }}
          >
            <option value={3}>Last 3 months</option>
            <option value={6}>Last 6 months</option>
            <option value={12}>Last 12 months</option>
          </select>
        </div>
      </div>

      {loading ? (
        <>
          <KpiSkeletonGrid count={4} />
          <div className="grid-asymmetric">
            <div className="card"><LoadingSkeleton rows={5} height={46} /></div>
            <div className="card"><LoadingSkeleton rows={5} height={46} /></div>
          </div>
        </>
      ) : error ? (
        <ErrorState message={error} onRetry={reload} />
      ) : (
        <>
          <div className="kpi-grid">
            <KpiCard
              label={`Income (${monthLabel})`}
              value={formatMoney(monthlySummary?.income, currency)}
              valueTone="income"
              icon={<ArrowUpRight size={18} />}
              tone="income"
              meta={
                delta
                  ? `vs ${prevLabel}: ${formatMoney(delta.incomeAmount, currency)} (${formatPercent(delta.incomePercent, { showPlus: true })})`
                  : `${monthlySummary?.transactionCount ?? 0} total txns`
              }
            />
            <KpiCard
              label={`Expenses (${monthLabel})`}
              value={formatMoney(monthlySummary?.expense, currency)}
              valueTone="expense"
              icon={<ArrowDownRight size={18} />}
              tone="expense"
              meta={
                delta
                  ? `vs ${prevLabel}: ${formatMoney(delta.expenseAmount, currency)} (${formatPercent(delta.expensePercent, { showPlus: true })})`
                  : `Avg/day: ${formatMoney(monthlySummary?.averageDailyExpense, currency)}`
              }
            />
            <KpiCard
              label={`Net Savings (${monthLabel})`}
              value={formatMoney(monthlySummary?.netSavings, currency)}
              valueTone={netNegative ? 'expense' : 'income'}
              icon={<TrendingUp size={18} />}
              tone={netNegative ? 'expense' : 'primary'}
              meta={`Savings rate: ${formatPercent(monthlySummary?.savingsRatePercent, { fallback: 'Not available' })}`}
            />
            <KpiCard
              label="Top Expense Category"
              value={monthlySummary?.topExpenseCategory?.categoryName || 'None'}
              icon={<Calendar size={18} />}
              tone="secondary"
              meta={
                monthlySummary?.topExpenseCategory
                  ? `${formatMoney(monthlySummary.topExpenseCategory.amount, currency)} (${formatPercent(monthlySummary.topExpenseCategory.sharePercent)})`
                  : `No expenses in ${monthLabel}`
              }
            />
          </div>

          <div className="grid-asymmetric">
            <ChartContainer
              title="Income vs. Expense Comparison"
              subtitle={`Last ${monthsRange} months`}
              summaryText={`Bar chart comparing monthly income and expenses across ${iveData.length} months.`}
            >
              {!hasIveActivity ? (
                <EmptyState
                  inline
                  title="No cash-flow data"
                  message="Record income or expense transactions to view multi-month comparisons."
                />
              ) : (
                <div className="chart-box">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={iveData} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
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
                      <Bar dataKey="income" name="Income" fill="var(--chart-income)" radius={[4, 4, 0, 0]} />
                      <Bar dataKey="expense" name="Expenses" fill="var(--chart-expense)" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              )}
            </ChartContainer>

            <ChartContainer
              title="Category Breakdown"
              subtitle={`${monthLabel} · Total: ${formatMoney(breakdown?.totalAmount, currency)}`}
              summaryText={`Donut chart showing ${breakdownType.toLowerCase()} distribution across ${pieData.length} categories for ${monthLabel}.`}
              actions={
                <div role="tablist" aria-label="Breakdown type" style={{ display: 'flex', gap: 4 }}>
                  <button
                    type="button"
                    role="tab"
                    aria-selected={breakdownType === 'EXPENSE'}
                    className={`btn btn-sm ${breakdownType === 'EXPENSE' ? 'btn-primary' : 'btn-secondary'}`}
                    onClick={() => {
                      setLoading(true);
                      setBreakdownType('EXPENSE');
                    }}
                  >
                    Expense
                  </button>
                  <button
                    type="button"
                    role="tab"
                    aria-selected={breakdownType === 'INCOME'}
                    className={`btn btn-sm ${breakdownType === 'INCOME' ? 'btn-primary' : 'btn-secondary'}`}
                    onClick={() => {
                      setLoading(true);
                      setBreakdownType('INCOME');
                    }}
                  >
                    Income
                  </button>
                </div>
              }
            >
              {pieData.length === 0 ? (
                <EmptyState
                  inline
                  title={`No ${breakdownType.toLowerCase()} data`}
                  message={`No ${breakdownType.toLowerCase()} transactions recorded in ${monthLabel}.`}
                />
              ) : (
                <>
                  <div className="chart-box chart-box--compact">
                    <ResponsiveContainer width="100%" height="100%">
                      <PieChart>
                        <Pie
                          data={pieData}
                          dataKey="value"
                          nameKey="name"
                          cx="50%"
                          cy="50%"
                          innerRadius={52}
                          outerRadius={84}
                          paddingAngle={2}
                        >
                          {pieData.map((entry, idx) => (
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
                    {pieData.map((item, idx) => (
                      <li key={`${item.name}-${idx}`} className="chart-legend-item">
                        <span style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', minWidth: 0 }}>
                          <span className="chart-legend-dot" style={{ backgroundColor: item.color }} aria-hidden="true" />
                          <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                            {item.name}
                          </span>
                        </span>
                        <span className="tabular-nums text-muted" style={{ flexShrink: 0 }}>
                          {formatMoney(item.amountRaw, currency)} ({formatPercent(item.sharePercent, { fallback: '—' })})
                        </span>
                      </li>
                    ))}
                  </ul>
                </>
              )}
            </ChartContainer>
          </div>

          <ChartContainer
            title="Spending Trends"
            subtitle={trendGranularity === 'DAILY' ? `Daily expenses in ${monthLabel}` : `Monthly expenses over last ${monthsRange} months`}
            summaryText={`Area chart showing ${trendGranularity.toLowerCase()} spending trend across ${trendData.length} periods.`}
            actions={
              <div role="tablist" aria-label="Trend granularity" style={{ display: 'flex', gap: 4 }}>
                <button
                  type="button"
                  role="tab"
                  aria-selected={trendGranularity === 'DAILY'}
                  className={`btn btn-sm ${trendGranularity === 'DAILY' ? 'btn-primary' : 'btn-secondary'}`}
                  onClick={() => {
                    setLoading(true);
                    setTrendGranularity('DAILY');
                  }}
                >
                  Daily
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={trendGranularity === 'MONTHLY'}
                  className={`btn btn-sm ${trendGranularity === 'MONTHLY' ? 'btn-primary' : 'btn-secondary'}`}
                  onClick={() => {
                    setLoading(true);
                    setTrendGranularity('MONTHLY');
                  }}
                >
                  Monthly
                </button>
              </div>
            }
          >
            {!hasTrendActivity ? (
              <EmptyState
                inline
                title="No expense trend yet"
                message="Add expense transactions to inspect your spending trajectory over time."
              />
            ) : (
              <div className="chart-box">
                <ResponsiveContainer width="100%" height="100%">
                  <AreaChart data={trendData} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
                    <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" vertical={false} />
                    <XAxis
                      dataKey="period"
                      tick={{ fill: 'var(--chart-axis)', fontSize: 11 }}
                      tickFormatter={(val) => (val.length === 10 ? val.slice(8) : val)}
                      minTickGap={16}
                    />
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
                      formatter={(_, __, props) => [
                        formatMoney(props?.payload?.amountRaw, currency),
                        `Expenses (${props?.payload?.count ?? 0} txn)`,
                      ]}
                    />
                    <Area
                      type="monotone"
                      dataKey="amount"
                      name="Expenses"
                      stroke="var(--chart-expense)"
                      fill="var(--expense-soft)"
                      strokeWidth={2}
                      dot={trendData.length === 1}
                    />
                  </AreaChart>
                </ResponsiveContainer>
              </div>
            )}
          </ChartContainer>

          {comparison && (
            <section className="card" aria-label="Period comparison table">
              <div className="card-header">
                <div>
                  <h2 className="card-title">Period-over-Period Comparison</h2>
                  <p className="card-subtitle">
                    {monthLabel} compared against {prevLabel}. Percentage change is shown as &ldquo;Not available&rdquo; when the prior period was zero.
                  </p>
                </div>
              </div>
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Metric</th>
                      <th className="text-right">{prevLabel}</th>
                      <th className="text-right">{monthLabel}</th>
                      <th className="text-right">Difference</th>
                      <th className="text-right">% Change</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td><strong>Income</strong></td>
                      <td className="text-right tabular-nums">{formatMoney(comparison.previousPeriod?.income, currency)}</td>
                      <td className="text-right tabular-nums text-income">{formatMoney(comparison.currentPeriod?.income, currency)}</td>
                      <td className="text-right tabular-nums">{formatMoney(delta?.incomeAmount, currency, { showPlus: true })}</td>
                      <td className="text-right tabular-nums">{formatPercent(delta?.incomePercent, { showPlus: true })}</td>
                    </tr>
                    <tr>
                      <td><strong>Expenses</strong></td>
                      <td className="text-right tabular-nums">{formatMoney(comparison.previousPeriod?.expense, currency)}</td>
                      <td className="text-right tabular-nums text-expense">{formatMoney(comparison.currentPeriod?.expense, currency)}</td>
                      <td className="text-right tabular-nums">{formatMoney(delta?.expenseAmount, currency, { showPlus: true })}</td>
                      <td className="text-right tabular-nums">{formatPercent(delta?.expensePercent, { showPlus: true })}</td>
                    </tr>
                    <tr>
                      <td><strong>Net Cash Flow</strong></td>
                      <td className="text-right tabular-nums">{formatMoney(comparison.previousPeriod?.net, currency)}</td>
                      <td className="text-right tabular-nums">{formatMoney(comparison.currentPeriod?.net, currency)}</td>
                      <td className="text-right tabular-nums">{formatMoney(delta?.netAmount, currency, { showPlus: true })}</td>
                      <td className="text-right tabular-nums">{formatPercent(delta?.netPercent, { showPlus: true })}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </section>
          )}
        </>
      )}
    </>
  );
}

export default AnalyticsPage;
