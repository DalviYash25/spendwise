import { useState } from 'react';
import {
  BarChart3,
  CheckCircle2,
  Download,
  FileSpreadsheet,
  LayoutDashboard,
  PiggyBank,
  ReceiptText,
} from 'lucide-react';

const TABS = [
  {
    id: 'dashboard',
    label: 'Dashboard Overview',
    icon: LayoutDashboard,
    title: 'Clear view of all-time balance and monthly momentum',
    summary:
      'Separates all-time ledger totals from selected-month income, expenses, savings rate, and active budget alerts—so you never confuse cumulative cash flow with monthly spending.',
    points: [
      'Distinct all-time available balance card',
      'Trailing 6-month income vs. expense bar chart',
      'One-click expense and income quick actions',
    ],
    routeLabel: '/dashboard',
  },
  {
    id: 'transactions',
    label: 'Transactions',
    icon: ReceiptText,
    title: 'Structured ledger with server-side search and filters',
    summary:
      'Filter by date range, category, type, payment method (UPI, card, bank transfer, cash), or amount bounds. Every amount stays a strict two-decimal string in INR.',
    points: [
      'Debounced keyword search and pagination',
      'Accessible desktop table & mobile card list',
      'Inline view, edit, delete, and CSV export',
    ],
    routeLabel: '/transactions',
  },
  {
    id: 'budgets',
    label: 'Budgets',
    icon: PiggyBank,
    title: 'Monthly category limits with clear alert thresholds',
    summary:
      'Assign limits per expense category, track On Track / Warning / Exceeded statuses against your configurable alert threshold, and copy last month’s plan in one click.',
    points: [
      'Exact utilization percentage labels (even above 100%)',
      'Progress bars visually capped cleanly at 100%',
      'Copy budgets across months without overwriting unexpectedly',
    ],
    routeLabel: '/budgets',
  },
  {
    id: 'analytics',
    label: 'Analytics',
    icon: BarChart3,
    title: 'Server-computed trends and period comparisons',
    summary:
      'Switch between 3, 6, and 12-month lookbacks, toggle daily or monthly expense curves, inspect category shares, and compare periods with safe zero-denominator handling.',
    points: [
      'Interactive Recharts tooltips using exact strings',
      'Category breakdown toggle for Expense or Income',
      'Graceful “Not available” state for zero baselines',
    ],
    routeLabel: '/analytics',
  },
  {
    id: 'reports',
    label: 'Reports & CSV',
    icon: FileSpreadsheet,
    title: 'Monthly statements ready for spreadsheets',
    summary:
      'Review payment method summaries, category totals, and budget variance for any month—then download UTF-8 CSV exports neutralized against formula injection.',
    points: [
      'Custom date range summary cards',
      'Formula-safe CSV serialization on the server',
      'Clean monthly income, expense, and variance tables',
    ],
    routeLabel: '/reports',
  },
];

function ShowcasePreview({ tabId }) {
  if (tabId === 'transactions') {
    return (
      <div className="showcase-mock" aria-label="Sample transactions interface preview">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <strong style={{ fontSize: 'var(--text-sm)' }}>Recent Entries</strong>
          <span className="badge badge--neutral">UPI · Filtered</span>
        </div>
        {[
          { title: 'Organic Groceries', cat: 'Groceries', date: '18 Dec', amt: '-₹2,450.00', cls: 'text-expense' },
          { title: 'Monthly Salary', cat: 'Salary', date: '01 Dec', amt: '+₹65,000.00', cls: 'text-income' },
          { title: 'Electricity Bill', cat: 'Utilities', date: '12 Dec', amt: '-₹1,820.50', cls: 'text-expense' },
          { title: 'Metro Pass', cat: 'Transport', date: '09 Dec', amt: '-₹900.00', cls: 'text-expense' },
        ].map((row) => (
          <div key={row.title} className="mini-row">
            <div>
              <div style={{ fontWeight: 600, color: 'var(--text)' }}>{row.title}</div>
              <div className="text-muted" style={{ fontSize: '0.7rem' }}>{row.cat} · {row.date}</div>
            </div>
            <span className={`tabular-nums ${row.cls}`}>{row.amt}</span>
          </div>
        ))}
      </div>
    );
  }

  if (tabId === 'budgets') {
    return (
      <div className="showcase-mock" aria-label="Sample budget monitoring interface preview">
        {[
          { name: 'Groceries', spent: '₹6,800.00', limit: '₹10,000.00', pct: 68, cls: 'progress-fill--income', badge: 'badge--income', status: 'On Track' },
          { name: 'Dining Out', spent: '₹4,325.00', limit: '₹5,000.00', pct: 86.5, cls: 'progress-fill--warning', badge: 'badge--warning', status: 'Warning' },
          { name: 'Shopping', spent: '₹6,250.00', limit: '₹5,000.00', pct: 100, displayPct: '125.00%', cls: 'progress-fill--expense', badge: 'badge--expense', status: 'Exceeded' },
        ].map((b) => (
          <div key={b.name} style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: 'var(--text-xs)' }}>
              <strong style={{ color: 'var(--text)' }}>{b.name}</strong>
              <span className={`badge ${b.badge}`}>{b.status}</span>
            </div>
            <div className="progress-track progress-track--slim" aria-hidden="true">
              <div className={`progress-fill ${b.cls}`} style={{ width: `${b.pct}%` }} />
            </div>
            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.7rem' }} className="text-muted tabular-nums">
              <span>{b.spent} / {b.limit}</span>
              <span>{b.displayPct || `${b.pct.toFixed(1)}%`}</span>
            </div>
          </div>
        ))}
      </div>
    );
  }

  if (tabId === 'analytics') {
    return (
      <div className="showcase-mock" aria-label="Sample analytics interface preview">
        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 'var(--text-xs)' }}>
          <strong style={{ color: 'var(--text)' }}>6-Month Cash Flow Rhythm</strong>
          <span className="text-muted tabular-nums">Sample</span>
        </div>
        <div style={{ display: 'flex', alignItems: 'flex-end', gap: 10, height: 120, paddingTop: 12 }}>
          {[
            { m: 'Jul', h1: 68, h2: 44 },
            { m: 'Aug', h1: 72, h2: 50 },
            { m: 'Sep', h1: 66, h2: 39 },
            { m: 'Oct', h1: 80, h2: 54 },
            { m: 'Nov', h1: 76, h2: 45 },
            { m: 'Dec', h1: 86, h2: 49 },
          ].map((col) => (
            <div key={col.m} style={{ flex: 1, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 4, height: '100%', justifyContent: 'flex-end' }}>
              <div style={{ display: 'flex', alignItems: 'flex-end', gap: 3, height: 92 }}>
                <span style={{ width: 9, height: `${col.h1}%`, background: 'var(--chart-income)', borderRadius: '3px 3px 0 0' }} />
                <span style={{ width: 9, height: `${col.h2}%`, background: 'var(--chart-expense)', borderRadius: '3px 3px 0 0' }} />
              </div>
              <span style={{ fontSize: '0.68rem' }} className="text-muted">{col.m}</span>
            </div>
          ))}
        </div>
        <div className="mini-row">
          <span className="text-muted">Period Savings Rate</span>
          <strong className="tabular-nums text-income">40.85%</strong>
        </div>
      </div>
    );
  }

  if (tabId === 'reports') {
    return (
      <div className="showcase-mock" aria-label="Sample CSV export preview">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <strong style={{ fontSize: 'var(--text-sm)' }}>Monthly Statement</strong>
          <span className="badge badge--primary">
            <Download size={11} aria-hidden="true" />
            <span>UTF-8 CSV</span>
          </span>
        </div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, minmax(0, 1fr))', gap: 8 }}>
          <div className="mini-row" style={{ flexDirection: 'column', alignItems: 'flex-start', gap: 2 }}>
            <span className="text-muted" style={{ fontSize: '0.68rem' }}>Income</span>
            <strong className="tabular-nums text-income">₹65,000.00</strong>
          </div>
          <div className="mini-row" style={{ flexDirection: 'column', alignItems: 'flex-start', gap: 2 }}>
            <span className="text-muted" style={{ fontSize: '0.68rem' }}>Expenses</span>
            <strong className="tabular-nums text-expense">₹38,450.00</strong>
          </div>
          <div className="mini-row" style={{ flexDirection: 'column', alignItems: 'flex-start', gap: 2 }}>
            <span className="text-muted" style={{ fontSize: '0.68rem' }}>Net</span>
            <strong className="tabular-nums">₹26,550.00</strong>
          </div>
        </div>
        <div style={{ fontFamily: 'var(--font-mono)', fontSize: '0.7rem', padding: '10px 12px', borderRadius: '8px', background: 'var(--navy-900)', color: '#cfc6b4', overflowX: 'auto' }}>
          <div>Date,Title,Category,Type,Amount</div>
          <div>2026-12-18,Groceries,Food,EXPENSE,2450.00</div>
          <div>2026-12-01,Monthly Salary,Salary,INCOME,65000.00</div>
        </div>
      </div>
    );
  }

  return (
    <div className="showcase-mock" aria-label="Sample dashboard interface preview">
      <div style={{ borderRadius: '14px', padding: '16px', background: 'linear-gradient(135deg, #1c1b18 0%, #1f3d2e 100%)', color: '#fff' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span style={{ fontSize: '0.7rem', color: '#9c9587', letterSpacing: '0.06em', textTransform: 'uppercase', fontWeight: 700 }}>
            Available Balance
          </span>
          <span className="balance-scope-pill">All-Time</span>
        </div>
        <div className="tabular-nums" style={{ fontFamily: 'var(--font-display)', fontSize: '1.6rem', fontWeight: 800, marginTop: 6 }}>
          ₹1,42,850.00
        </div>
      </div>
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: 8 }}>
        <div className="mini-row" style={{ flexDirection: 'column', alignItems: 'flex-start', gap: 2 }}>
          <span className="text-muted" style={{ fontSize: '0.68rem' }}>Selected Month Income</span>
          <strong className="tabular-nums text-income">₹65,000.00</strong>
        </div>
        <div className="mini-row" style={{ flexDirection: 'column', alignItems: 'flex-start', gap: 2 }}>
          <span className="text-muted" style={{ fontSize: '0.68rem' }}>Selected Month Expense</span>
          <strong className="tabular-nums text-expense">₹38,450.00</strong>
        </div>
      </div>
    </div>
  );
}

export function ProductShowcase() {
  const [activeId, setActiveId] = useState('dashboard');
  const active = TABS.find((t) => t.id === activeId) || TABS[0];

  return (
    <div className="showcase-shell" data-reveal>
      <div className="showcase-tabs" role="tablist" aria-label="SpendWise product walkthrough">
        {TABS.map((tab) => {
          const Icon = tab.icon;
          const isSelected = tab.id === active.id;
          return (
            <button
              key={tab.id}
              type="button"
              role="tab"
              id={`showcase-tab-${tab.id}`}
              aria-selected={isSelected}
              aria-controls={`showcase-panel-${tab.id}`}
              className="showcase-tab"
              onClick={() => setActiveId(tab.id)}
            >
              <Icon size={16} aria-hidden="true" />
              <span>{tab.label}</span>
            </button>
          );
        })}
      </div>

      <div
        className="showcase-frame"
        role="tabpanel"
        id={`showcase-panel-${active.id}`}
        aria-labelledby={`showcase-tab-${active.id}`}
      >
        <div className="showcase-chrome">
          <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <span className="hero-window-dots" aria-hidden="true">
              <span className="hero-window-dot" />
              <span className="hero-window-dot" />
              <span className="hero-window-dot" />
            </span>
            <span style={{ fontFamily: 'var(--font-mono)', fontSize: '0.72rem', color: '#9c9587' }}>
              spendwise.app{active.routeLabel}
            </span>
          </div>
          <span className="hero-sample-tag">Sample Data Preview</span>
        </div>

        <div key={active.id} className="showcase-body">
          <div>
            <h3 className="land-title" style={{ fontSize: 'clamp(1.3rem, 2.1vw, 1.65rem)' }}>
              {active.title}
            </h3>
            <p className="land-desc" style={{ fontSize: 'var(--text-sm)', marginTop: 'var(--space-3)' }}>
              {active.summary}
            </p>
            <ul style={{ listStyle: 'none', margin: 'var(--space-5) 0 0', padding: 0, display: 'grid', gap: 10 }}>
              {active.points.map((pt) => (
                <li key={pt} style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 'var(--text-sm)', color: 'var(--text-secondary)' }}>
                  <CheckCircle2 size={16} style={{ color: 'var(--emerald)', flexShrink: 0 }} aria-hidden="true" />
                  <span>{pt}</span>
                </li>
              ))}
            </ul>
          </div>

          <ShowcasePreview tabId={active.id} />
        </div>
      </div>
    </div>
  );
}

export default ProductShowcase;
