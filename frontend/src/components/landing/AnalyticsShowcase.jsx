import { useState } from 'react';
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
import { formatAxisAmount, formatMoney } from '../../utils/format';

const VIEWS = [
  { id: 'trends', label: 'Spending Trends' },
  { id: 'categories', label: 'Category Breakdown' },
  { id: 'monthly', label: 'Monthly Summaries' },
  { id: 'budgets', label: 'Budget Utilization' },
];

const SAMPLE_TRENDS = [
  { month: 'Jul', spending: 34200 },
  { month: 'Aug', spending: 39800 },
  { month: 'Sep', spending: 31500 },
  { month: 'Oct', spending: 42100 },
  { month: 'Nov', spending: 35600 },
  { month: 'Dec', spending: 38450 },
];

const SAMPLE_MONTHLY = [
  { month: 'Jul', income: 62000, expense: 34200 },
  { month: 'Aug', income: 64000, expense: 39800 },
  { month: 'Sep', income: 62000, expense: 31500 },
  { month: 'Oct', income: 68000, expense: 42100 },
  { month: 'Nov', income: 65000, expense: 35600 },
  { month: 'Dec', income: 65000, expense: 38450 },
];

const SAMPLE_CATEGORIES = [
  { name: 'Rent & Housing', value: 16500, share: '42.91%', color: '#2563EB' },
  { name: 'Groceries', value: 6800, share: '17.69%', color: '#059669' },
  { name: 'Dining Out', value: 4325, share: '11.25%', color: '#F59E0B' },
  { name: 'Utilities', value: 3825, share: '9.95%', color: '#14B8A6' },
  { name: 'Transport', value: 3400, share: '8.84%', color: '#6366F1' },
  { name: 'Other', value: 3600, share: '9.36%', color: '#64748B' },
];

const SAMPLE_BUDGETS = [
  { category: 'Groceries', spent: '6800.00', limit: '10000.00', pct: 68.0, status: 'ON_TRACK' },
  { category: 'Transport', spent: '3400.00', limit: '5000.00', pct: 68.0, status: 'ON_TRACK' },
  { category: 'Utilities', spent: '3825.00', limit: '4500.00', pct: 85.0, status: 'WARNING' },
  { category: 'Dining Out', spent: '4325.00', limit: '5000.00', pct: 86.5, status: 'WARNING' },
  { category: 'Shopping', spent: '6250.00', limit: '5000.00', pct: 125.0, status: 'EXCEEDED' },
];

const TOOLTIP_STYLE = {
  backgroundColor: 'var(--chart-tooltip-bg)',
  borderColor: 'var(--chart-tooltip-border)',
  borderRadius: '10px',
  color: 'var(--text)',
  fontSize: '0.825rem',
};

export function AnalyticsShowcase() {
  const [view, setView] = useState('trends');

  return (
    <div className="analytics-showcase-card" data-reveal>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 'var(--space-3)' }}>
        <div className="analytics-view-tabs" role="tablist" aria-label="Sample analytics views">
          {VIEWS.map((item) => (
            <button
              key={item.id}
              type="button"
              role="tab"
              aria-selected={view === item.id}
              className={`showcase-tab ${view === item.id ? 'showcase-tab--active' : ''}`}
              onClick={() => setView(item.id)}
            >
              {item.label}
            </button>
          ))}
        </div>
        <span className="badge badge--warning">Illustrative Sample Data</span>
      </div>

      {view === 'trends' && (
        <div className="analytics-sample-box" aria-label="Sample spending trend chart">
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={SAMPLE_TRENDS} margin={{ top: 12, right: 12, left: 0, bottom: 4 }}>
              <defs>
                <linearGradient id="landTrendGrad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor="#2563EB" stopOpacity={0.28} />
                  <stop offset="95%" stopColor="#2563EB" stopOpacity={0.02} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" vertical={false} />
              <XAxis dataKey="month" tick={{ fill: 'var(--chart-axis)', fontSize: 12 }} />
              <YAxis tickFormatter={(v) => formatAxisAmount(v, 'INR')} tick={{ fill: 'var(--chart-axis)', fontSize: 12 }} width={64} />
              <Tooltip contentStyle={TOOLTIP_STYLE} formatter={(v) => [formatMoney(String(v), 'INR'), 'Sample Spending']} />
              <Area
                type="monotone"
                dataKey="spending"
                name="Sample Spending"
                stroke="#2563EB"
                strokeWidth={2.5}
                fill="url(#landTrendGrad)"
              />
            </AreaChart>
          </ResponsiveContainer>
        </div>
      )}

      {view === 'monthly' && (
        <div className="analytics-sample-box" aria-label="Sample monthly income versus expense chart">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={SAMPLE_MONTHLY} margin={{ top: 12, right: 12, left: 0, bottom: 4 }}>
              <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" vertical={false} />
              <XAxis dataKey="month" tick={{ fill: 'var(--chart-axis)', fontSize: 12 }} />
              <YAxis tickFormatter={(v) => formatAxisAmount(v, 'INR')} tick={{ fill: 'var(--chart-axis)', fontSize: 12 }} width={64} />
              <Tooltip contentStyle={TOOLTIP_STYLE} formatter={(v, name) => [formatMoney(String(v), 'INR'), name]} />
              <Legend />
              <Bar dataKey="income" name="Sample Income" fill="var(--chart-income)" radius={[5, 5, 0, 0]} />
              <Bar dataKey="expense" name="Sample Expenses" fill="var(--chart-expense)" radius={[5, 5, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}

      {view === 'categories' && (
        <div className="grid-asymmetric" style={{ marginTop: 'var(--space-5)', alignItems: 'center' }}>
          <div style={{ height: 260, width: '100%' }} aria-label="Sample category breakdown donut chart">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={SAMPLE_CATEGORIES}
                  dataKey="value"
                  nameKey="name"
                  cx="50%"
                  cy="50%"
                  innerRadius={58}
                  outerRadius={94}
                  paddingAngle={2}
                >
                  {SAMPLE_CATEGORIES.map((entry) => (
                    <Cell key={entry.name} fill={entry.color} />
                  ))}
                </Pie>
                <Tooltip
                  contentStyle={TOOLTIP_STYLE}
                  formatter={(_, __, props) => [
                    `${formatMoney(String(props?.payload?.value), 'INR')} (${props?.payload?.share})`,
                    props?.payload?.name,
                  ]}
                />
              </PieChart>
            </ResponsiveContainer>
          </div>
          <ul className="chart-legend-list" style={{ margin: 0 }}>
            {SAMPLE_CATEGORIES.map((item) => (
              <li key={item.name} className="chart-legend-item" style={{ padding: '6px 0', borderBottom: '1px solid var(--border)' }}>
                <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
                  <span className="chart-legend-dot" style={{ backgroundColor: item.color }} aria-hidden="true" />
                  <span>{item.name}</span>
                </span>
                <span className="tabular-nums text-muted">
                  {formatMoney(String(item.value), 'INR')} · {item.share}
                </span>
              </li>
            ))}
          </ul>
        </div>
      )}

      {view === 'budgets' && (
        <div style={{ display: 'grid', gap: 'var(--space-4)', marginTop: 'var(--space-5)' }} aria-label="Sample budget utilization breakdown">
          {SAMPLE_BUDGETS.map((b) => {
            const fillCls =
              b.status === 'EXCEEDED'
                ? 'progress-fill--expense'
                : b.status === 'WARNING'
                  ? 'progress-fill--warning'
                  : 'progress-fill--income';
            const badgeCls =
              b.status === 'EXCEEDED'
                ? 'badge--expense'
                : b.status === 'WARNING'
                  ? 'badge--warning'
                  : 'badge--income';
            const label =
              b.status === 'EXCEEDED' ? 'Exceeded' : b.status === 'WARNING' ? 'Warning' : 'On Track';
            return (
              <div key={b.category} style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8, fontSize: 'var(--text-sm)' }}>
                  <strong>{b.category}</strong>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                    <span className="tabular-nums text-muted" style={{ fontSize: 'var(--text-xs)' }}>
                      {formatMoney(b.spent, 'INR')} / {formatMoney(b.limit, 'INR')} ({b.pct.toFixed(1)}%)
                    </span>
                    <span className={`badge ${badgeCls}`}>{label}</span>
                  </div>
                </div>
                <div className="progress-track" aria-hidden="true">
                  <div className={`progress-fill ${fillCls}`} style={{ width: `${Math.min(100, b.pct)}%` }} />
                </div>
              </div>
            );
          })}
        </div>
      )}

      <p className="field-hint" style={{ marginTop: 'var(--space-4)', textAlign: 'right' }}>
        All charts above use static sample figures to demonstrate SpendWise’s reporting views.
      </p>
    </div>
  );
}

export default AnalyticsShowcase;
