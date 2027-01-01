import { useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  ArrowUpRight,
  BarChart3,
  CheckCircle2,
  Code2,
  Cookie,
  Download,
  FlaskConical,
  KeyRound,
  Layers,
  Loader2,
  Lock,
  PiggyBank,
  ReceiptText,
  ShieldCheck,
  Sparkles,
  Tags,
  TrendingUp,
  UserCheck,
  Wallet,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { usePageTitle } from '../hooks/usePageTitle';
import { useRevealOnScroll } from '../hooks/useRevealOnScroll';
import { ProductShowcase } from '../components/landing/ProductShowcase';
import { AnalyticsShowcase } from '../components/landing/AnalyticsShowcase';
import { Figure } from '../components/reactbits/Figure';
import { FaqSection } from '../components/landing/FaqSection';
import { extractApiError } from '../utils/errorUtils';

const HERO_BARS = [
  { label: 'Jul', inc: 68, exp: 42 },
  { label: 'Aug', inc: 74, exp: 51 },
  { label: 'Sep', inc: 66, exp: 39 },
  { label: 'Oct', inc: 84, exp: 56 },
  { label: 'Nov', inc: 78, exp: 44 },
  { label: 'Dec', inc: 90, exp: 49 },
];

const JOURNEY_STEPS = [
  {
    num: '01',
    icon: UserCheck,
    title: 'Create your account',
    desc: 'Register in seconds with 13 ready-to-use default categories, or launch an isolated interactive demo first.',
  },
  {
    num: '02',
    icon: ReceiptText,
    title: 'Record income & expenses',
    desc: 'Log entries in exact INR decimals across UPI, cards, cash, or bank transfers with search and notes.',
  },
  {
    num: '03',
    icon: PiggyBank,
    title: 'Set monthly budgets',
    desc: 'Configure category limits, copy prior months forward, and track On Track, Warning, and Exceeded alerts.',
  },
  {
    num: '04',
    icon: BarChart3,
    title: 'Review financial insights',
    desc: 'Compare months, inspect category breakdowns, monitor daily trends, and export formula-safe CSV reports.',
  },
];

const SECURITY_ITEMS = [
  {
    icon: Cookie,
    title: 'Session-based authentication',
    desc: 'Server-managed HttpOnly session cookies keep credentials out of localStorage and sessionStorage.',
  },
  {
    icon: KeyRound,
    title: 'BCrypt password hashing',
    desc: 'User passwords are hashed using BCrypt with enforced strength rules and revocation on password change.',
  },
  {
    icon: ShieldCheck,
    title: 'CSRF protection',
    desc: 'Spring Security SPA CSRF token handling protects every state-changing API request.',
  },
  {
    icon: Lock,
    title: 'User-owned financial records',
    desc: 'Every query scopes transactions, categories, and budgets strictly to the authenticated user.',
  },
  {
    icon: FlaskConical,
    title: 'Isolated temporary demo accounts',
    desc: 'Each demo visitor receives a separate temporary account seeded strictly with synthetic data.',
  },
  {
    icon: CheckCircle2,
    title: 'No bank credentials required',
    desc: 'Manual tracking keeps full control in your hands—no external bank linking or aggregator tokens.',
  },
];

const TECH_STACK = [
  { name: 'Java 21', role: 'Backend Runtime' },
  { name: 'Spring Boot 4.1', role: 'REST API & Security' },
  { name: 'React 19', role: 'Interactive UI (Vite 8)' },
  { name: 'MariaDB 11.4', role: 'Relational Persistence' },
  { name: 'REST APIs', role: '37 /api/v1 Endpoints' },
  { name: 'Flyway', role: 'Versioned Migrations' },
  { name: 'JUnit 5', role: '103 Backend Tests' },
  { name: 'Vitest', role: 'Automated UI Tests' },
];

export function LandingPage() {
  usePageTitle('');
  const pageRef = useRef(null);
  useRevealOnScroll(pageRef);

  const { startDemo, isAuthenticated } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const [startingDemo, setStartingDemo] = useState(false);

  const handleTryDemo = async () => {
    setStartingDemo(true);
    try {
      await startDemo();
      toast.success('Interactive demo workspace ready.');
      navigate('/dashboard');
    } catch (err) {
      toast.error(extractApiError(err, 'Could not start demo session.').message);
    } finally {
      setStartingDemo(false);
    }
  };

  return (
    <div ref={pageRef}>
      {/* ================= HERO ================= */}
      <section className="hero-band" aria-labelledby="landing-heading">
        <div className="hero-bg-grid" aria-hidden="true" />
        <div className="hero-inner">
          <div>
            <span className="land-eyebrow land-eyebrow--dark">
              <Wallet size={13} aria-hidden="true" />
              <span>Personal Finance &amp; Expense Analytics</span>
            </span>

            <h1 id="landing-heading" className="hero-headline">
              Understand your money. Make every{' '}
              <span className="hero-accent">rupee count</span>.
            </h1>

            <p className="hero-subtitle">
              SpendWise combines exact decimal INR expense tracking, monthly category budgets,
              interactive analytics, and formula-safe CSV exports inside one calm, privacy-first
              workspace.
            </p>

            <div className="hero-cta-row">
              {isAuthenticated ? (
                <Link to="/dashboard" className="btn btn-primary btn-lg btn-pill">
                  <span>Open Dashboard</span>
                  <ArrowRight size={18} aria-hidden="true" />
                </Link>
              ) : (
                <>
                  <button
                    type="button"
                    className="btn btn-primary btn-lg btn-pill"
                    onClick={handleTryDemo}
                    disabled={startingDemo}
                  >
                    {startingDemo ? (
                      <>
                        <Loader2 size={18} className="spinner" aria-hidden="true" />
                        <span>Preparing Demo...</span>
                      </>
                    ) : (
                      <>
                        <Sparkles size={18} aria-hidden="true" />
                        <span>Try Interactive Demo</span>
                      </>
                    )}
                  </button>
                  <Link to="/register" className="btn btn-hero-ghost btn-lg btn-pill">
                    <span>Create Free Account</span>
                    <ArrowRight size={18} aria-hidden="true" />
                  </Link>
                </>
              )}
            </div>

            <div className="hero-trust-row">
              <span className="hero-trust-item">
                <CheckCircle2 size={14} aria-hidden="true" />
                <span>Exact INR BigDecimal math</span>
              </span>
              <span className="hero-trust-item">
                <CheckCircle2 size={14} aria-hidden="true" />
                <span>Isolated demo sandbox</span>
              </span>
              <span className="hero-trust-item">
                <CheckCircle2 size={14} aria-hidden="true" />
                <span>No bank logins</span>
              </span>
            </div>
          </div>

          <div className="hero-stage" aria-label="Illustrative SpendWise preview">
            <div className="hero-orbit hero-orbit--outer" aria-hidden="true" />
            <div className="hero-orbit hero-orbit--inner" aria-hidden="true" />

            <div className="hero-float hero-float--balance" aria-hidden="true">
              <span className="hero-float-icon" style={{ background: '#d1fae5', color: '#065f46' }}>
                <TrendingUp size={18} />
              </span>
              <div>
                <div className="hero-float-label">Sample Savings</div>
                <div className="hero-float-value tabular-nums">₹26,550.00</div>
              </div>
            </div>

            <aside className="hero-preview-card">
              <div className="hero-preview-head">
                <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                  <span className="hero-window-dots" aria-hidden="true">
                    <span className="hero-window-dot" />
                    <span className="hero-window-dot" />
                    <span className="hero-window-dot" />
                  </span>
                  <strong style={{ fontSize: '0.8rem', color: 'var(--text)' }}>SpendWise Overview</strong>
                </div>
                <span className="hero-sample-tag">Sample Data</span>
              </div>

              <div className="hero-preview-kpis">
                <div className="hero-preview-kpi">
                  <div className="hero-preview-kpi-label">Income</div>
                  <div className="hero-preview-kpi-val hero-preview-kpi-val--income tabular-nums">
                    <Figure value={65000} prefix="₹" />
                  </div>
                </div>
                <div className="hero-preview-kpi">
                  <div className="hero-preview-kpi-label">Expenses</div>
                  <div className="hero-preview-kpi-val hero-preview-kpi-val--expense tabular-nums">
                    <Figure value={38450} prefix="₹" />
                  </div>
                </div>
                <div className="hero-preview-kpi">
                  <div className="hero-preview-kpi-label">Rate</div>
                  <div className="hero-preview-kpi-val tabular-nums"><Figure value={40.85} suffix="%" /></div>
                </div>
              </div>

              <div className="hero-chart-surface">
                <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.7rem', color: 'var(--text-muted)' }}>
                  <span>6-month cash flow (illustrative)</span>
                  <span style={{ display: 'inline-flex', gap: 8 }}>
                    <span style={{ color: 'var(--income)' }}>● In</span>
                    <span style={{ color: 'var(--expense)' }}>● Out</span>
                  </span>
                </div>
                <div className="hero-bars" aria-hidden="true">
                  {HERO_BARS.map((bar, idx) => (
                    <div key={bar.label} className="hero-bar-group">
                      <div className="hero-bar-pair">
                        <span
                          className="hero-bar-col hero-bar-col--inc"
                          style={{ height: `${bar.inc}%`, animationDelay: `${idx * 70}ms` }}
                        />
                        <span
                          className="hero-bar-col hero-bar-col--exp"
                          style={{ height: `${bar.exp}%`, animationDelay: `${idx * 70 + 40}ms` }}
                        />
                      </div>
                      <span className="hero-bar-lbl">{bar.label}</span>
                    </div>
                  ))}
                </div>
              </div>

              <div className="hero-preview-rows">
                <div className="hero-preview-row">
                  <span style={{ color: 'var(--text)', fontWeight: 600 }}>Groceries</span>
                  <span className="tabular-nums" style={{ color: 'var(--text-muted)' }}>₹6,800 / ₹10,000</span>
                </div>
                <div className="progress-track progress-track--slim" style={{ background: 'rgba(255,255,255,0.08)', borderColor: 'transparent' }} aria-hidden="true">
                  <div className="progress-fill progress-fill--income" style={{ width: '68%' }} />
                </div>
              </div>
            </aside>

            <div className="hero-float hero-float--budget" aria-hidden="true">
              <span className="hero-float-icon" style={{ background: '#fef3c7', color: '#b45309' }}>
                <PiggyBank size={18} />
              </span>
              <div>
                <div className="hero-float-label">Dining Budget</div>
                <div className="hero-float-value tabular-nums">86.5% · Warning</div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* ================= PRODUCT SHOWCASE ================= */}
      <section className="land-band land-band--white" aria-labelledby="showcase-heading">
        <div className="land-inner">
          <div className="land-header" data-reveal>
            <span className="land-eyebrow">
              <Layers size={13} aria-hidden="true" />
              <span>Product Walkthrough</span>
            </span>
            <h2 id="showcase-heading" className="land-title">
              Every financial workflow, thoughtfully connected
            </h2>
            <p className="land-desc">
              Switch through SpendWise’s core screens below. All values shown in this walkthrough
              are synthetic sample figures.
            </p>
          </div>
          <ProductShowcase />
        </div>
      </section>

      {/* ================= BENTO FEATURES ================= */}
      <section id="features" className="land-band land-band--ivory" aria-labelledby="features-heading">
        <div className="land-inner">
          <div className="land-header land-header--center" data-reveal>
            <span className="land-eyebrow land-eyebrow--emerald">
              <Sparkles size={13} aria-hidden="true" />
              <span>Core Capabilities</span>
            </span>
            <h2 id="features-heading" className="land-title">
              Built for clarity, accuracy, and everyday calm
            </h2>
            <p className="land-desc">
              Every calculation runs server-side with BigDecimal precision and MariaDB persistence—no
              floating-point drift on displayed totals.
            </p>
          </div>

          <div className="bento-grid">
            {/* 1. Expense Tracking (7 cols) */}
            <article className="bento-card bento-span-7" data-reveal>
              <div className="bento-head">
                <span className="kpi-icon kpi-icon--expense" aria-hidden="true">
                  <ReceiptText size={18} />
                </span>
                <h3 className="bento-title">Expense Tracking</h3>
                <p className="bento-desc">
                  Capture daily expenses with exact two-decimal amounts, payment methods (UPI, card,
                  cash, bank transfer), descriptions, debounced search, and multi-field filtering.
                </p>
              </div>
              <div className="bento-visual" aria-hidden="true">
                <div className="mini-row">
                  <span><strong>Weekly Groceries</strong> · UPI</span>
                  <span className="tabular-nums text-expense">-₹2,450.00</span>
                </div>
                <div className="mini-row">
                  <span><strong>Electricity Bill</strong> · Bank Transfer</span>
                  <span className="tabular-nums text-expense">-₹1,820.50</span>
                </div>
              </div>
            </article>

            {/* 2. Income Management (5 cols) */}
            <article className="bento-card bento-span-5" data-reveal data-reveal-delay="1">
              <div className="bento-head">
                <span className="kpi-icon kpi-icon--income" aria-hidden="true">
                  <ArrowUpRight size={18} />
                </span>
                <h3 className="bento-title">Income Management</h3>
                <p className="bento-desc">
                  Track salaries, freelance payouts, and other inflows separately from expenses so
                  monthly net savings and savings rate remain transparent.
                </p>
              </div>
              <div className="bento-visual" aria-hidden="true">
                <div className="mini-row">
                  <span><strong>Monthly Salary</strong></span>
                  <span className="tabular-nums text-income">+₹65,000.00</span>
                </div>
                <div className="mini-row">
                  <span><strong>Freelance Invoice</strong></span>
                  <span className="tabular-nums text-income">+₹12,500.00</span>
                </div>
              </div>
            </article>

            {/* 3. Monthly Budgets (4 cols) */}
            <article className="bento-card bento-span-4" data-reveal>
              <div className="bento-head">
                <span className="kpi-icon kpi-icon--warning" aria-hidden="true">
                  <PiggyBank size={18} />
                </span>
                <h3 className="bento-title">Monthly Budgets</h3>
                <p className="bento-desc">
                  Set limits per expense category, copy previous months forward, and receive
                  threshold-based Warning and Exceeded alerts.
                </p>
              </div>
              <div className="bento-visual" aria-hidden="true">
                <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.72rem' }}>
                  <strong>Dining Out</strong>
                  <span className="tabular-nums text-muted">86.5%</span>
                </div>
                <div className="progress-track progress-track--slim">
                  <div className="progress-fill progress-fill--warning" style={{ width: '86.5%' }} />
                </div>
              </div>
            </article>

            {/* 4. Category Management (4 cols) */}
            <article className="bento-card bento-span-4" data-reveal data-reveal-delay="1">
              <div className="bento-head">
                <span className="kpi-icon kpi-icon--teal" aria-hidden="true">
                  <Tags size={18} />
                </span>
                <h3 className="bento-title">Category Management</h3>
                <p className="bento-desc">
                  Start with 13 default categories or create custom ones with icons and colors.
                  Archive referenced categories to preserve historical reports.
                </p>
              </div>
              <div className="bento-visual" aria-hidden="true">
                <div className="mini-chips">
                  <span className="mini-chip"><span className="mini-chip-dot" style={{ background: '#059669' }} />Groceries</span>
                  <span className="mini-chip"><span className="mini-chip-dot" style={{ background: '#2563EB' }} />Housing</span>
                  <span className="mini-chip"><span className="mini-chip-dot" style={{ background: '#F59E0B' }} />Dining</span>
                  <span className="mini-chip"><span className="mini-chip-dot" style={{ background: '#14B8A6' }} />Utilities</span>
                </div>
              </div>
            </article>

            {/* 5. Financial Analytics (4 cols) */}
            <article className="bento-card bento-span-4" data-reveal data-reveal-delay="2">
              <div className="bento-head">
                <span className="kpi-icon kpi-icon--secondary" aria-hidden="true">
                  <BarChart3 size={18} />
                </span>
                <h3 className="bento-title">Financial Analytics</h3>
                <p className="bento-desc">
                  Visualize 3, 6, or 12-month cash flow, category share donuts, daily or monthly
                  trends, and period-over-period comparisons.
                </p>
              </div>
              <div className="bento-visual" aria-hidden="true">
                <div className="mini-spark">
                  {[38, 62, 48, 76, 58, 86, 70].map((h, i) => (
                    <span key={i} className="mini-spark-bar" style={{ height: `${h}%` }} />
                  ))}
                </div>
              </div>
            </article>

            {/* 6. Secure Accounts (6 cols) */}
            <article className="bento-card bento-span-6" data-reveal>
              <div className="bento-head">
                <span className="kpi-icon kpi-icon--primary" aria-hidden="true">
                  <ShieldCheck size={18} />
                </span>
                <h3 className="bento-title">Secure Accounts</h3>
                <p className="bento-desc">
                  HttpOnly session cookies, BCrypt password hashing, SPA CSRF protection, strict
                  ownership checks, and password-change session revocation.
                </p>
              </div>
              <div className="bento-visual" aria-hidden="true">
                <div className="mini-chips">
                  <span className="mini-chip">HttpOnly Cookie</span>
                  <span className="mini-chip">BCrypt Hash</span>
                  <span className="mini-chip">CSRF Token</span>
                  <span className="mini-chip">User Isolation</span>
                </div>
              </div>
            </article>

            {/* 7. CSV Reporting (6 cols) */}
            <article className="bento-card bento-span-6" data-reveal data-reveal-delay="1">
              <div className="bento-head">
                <span className="kpi-icon kpi-icon--secondary" aria-hidden="true">
                  <Download size={18} />
                </span>
                <h3 className="bento-title">CSV Reporting</h3>
                <p className="bento-desc">
                  Generate monthly summary tables and export filtered transactions as UTF-8 CSV
                  files neutralized against spreadsheet formula injection.
                </p>
              </div>
              <div className="bento-visual" aria-hidden="true">
                <div className="mini-row" style={{ fontFamily: 'var(--font-mono)', fontSize: '0.72rem' }}>
                  <span>transactions-2026-12.csv</span>
                  <span className="badge badge--income">Formula-Safe</span>
                </div>
              </div>
            </article>
          </div>
        </div>
      </section>

      {/* ================= HOW IT WORKS ================= */}
      <section id="how-it-works" className="land-band land-band--navy" aria-labelledby="journey-heading">
        <div className="land-inner">
          <div className="land-header land-header--center" data-reveal>
            <span className="land-eyebrow land-eyebrow--dark">
              <ArrowRight size={13} aria-hidden="true" />
              <span>How SpendWise Works</span>
            </span>
            <h2 id="journey-heading" className="land-title land-title--light">
              Four calm steps to clear financial visibility
            </h2>
            <p className="land-desc land-desc--light">
              From your first entry to monthly budget reviews, SpendWise keeps every workflow
              straightforward and transparent.
            </p>
          </div>

          <div className="steps-grid">
            {JOURNEY_STEPS.map((step, idx) => {
              const Icon = step.icon;
              return (
                <article
                  key={step.num}
                  className="step-card"
                  data-reveal
                  data-reveal-delay={idx > 0 ? String(idx) : undefined}
                >
                  <div className="step-num-row">
                    <span className="step-badge" aria-hidden="true">{step.num}</span>
                    <Icon size={20} style={{ color: 'var(--text-muted)' }} aria-hidden="true" />
                  </div>
                  <h3 className="step-title">{step.title}</h3>
                  <p className="step-desc">{step.desc}</p>
                </article>
              );
            })}
          </div>
        </div>
      </section>

      {/* ================= ANALYTICS SHOWCASE ================= */}
      <section id="analytics" className="land-band land-band--white" aria-labelledby="analytics-heading">
        <div className="land-inner">
          <div className="land-header" data-reveal>
            <span className="land-eyebrow">
              <BarChart3 size={13} aria-hidden="true" />
              <span>Financial Analytics</span>
            </span>
            <h2 id="analytics-heading" className="land-title">
              Spot patterns before the month ends
            </h2>
            <p className="land-desc">
              Explore how SpendWise visualizes spending trends, category shares, monthly income vs.
              expense totals, and budget utilization using sample INR data.
            </p>
          </div>
          <AnalyticsShowcase />
        </div>
      </section>

      {/* ================= SECURITY & TECH STACK ================= */}
      <section className="land-band land-band--ivory" aria-labelledby="security-heading">
        <div className="land-inner">
          <div className="sec-tech-grid">
            <div data-reveal>
              <span className="land-eyebrow land-eyebrow--emerald">
                <ShieldCheck size={13} aria-hidden="true" />
                <span>Security &amp; Privacy</span>
              </span>
              <h2 id="security-heading" className="land-title">
                Honest, implemented safeguards
              </h2>
              <p className="land-desc" style={{ marginBottom: 'var(--space-6)' }}>
                SpendWise focuses on concrete application-layer security controls verified by
                automated tests—without claiming bank-grade compliance or external certifications.
              </p>

              <div className="sec-list">
                {SECURITY_ITEMS.map((item) => {
                  const Icon = item.icon;
                  return (
                    <article key={item.title} className="sec-card">
                      <Icon size={18} style={{ color: 'var(--emerald)' }} aria-hidden="true" />
                      <h3 className="sec-card-title">{item.title}</h3>
                      <p className="sec-card-desc">{item.desc}</p>
                    </article>
                  );
                })}
              </div>
            </div>

            <aside className="tech-panel" aria-label="Technology and engineering stack" data-reveal data-reveal-delay="1">
              <div>
                <span className="land-eyebrow" style={{ marginBottom: 'var(--space-3)' }}>
                  <Code2 size={13} aria-hidden="true" />
                  <span>Technology &amp; Engineering</span>
                </span>
                <h3 className="land-title" style={{ fontSize: 'var(--text-xl)' }}>
                  Production-minded full-stack architecture
                </h3>
                <p className="field-hint" style={{ marginTop: 6 }}>
                  Verified stack and automated test metrics powering this repository.
                </p>
              </div>

              <div className="tech-chips">
                {TECH_STACK.map((t) => (
                  <div key={t.name} className="tech-item">
                    <span className="tech-name">{t.name}</span>
                    <span className="tech-role">{t.role}</span>
                  </div>
                ))}
              </div>

              <div className="verified-metrics">
                <div>
                  <div className="verified-metric-num tabular-nums">37</div>
                  <div className="verified-metric-lbl">REST API Endpoints</div>
                </div>
                <div>
                  <div className="verified-metric-num tabular-nums">103</div>
                  <div className="verified-metric-lbl">Backend Tests</div>
                </div>
                <div>
                  <div className="verified-metric-num tabular-nums">5</div>
                  <div className="verified-metric-lbl">Normalized DB Tables</div>
                </div>
              </div>
            </aside>
          </div>
        </div>
      </section>

      {/* ================= FAQ ================= */}
      <section id="faq" className="land-band land-band--white" aria-labelledby="faq-heading">
        <div className="land-inner">
          <div className="land-header land-header--center" data-reveal>
            <span className="land-eyebrow">
              <CheckCircle2 size={13} aria-hidden="true" />
              <span>Frequently Asked Questions</span>
            </span>
            <h2 id="faq-heading" className="land-title">
              Clear answers about how SpendWise works
            </h2>
            <p className="land-desc">
              Straightforward details on accounts, demo data, currency handling, and exports.
            </p>
          </div>
          <FaqSection />
        </div>
      </section>

      {/* ================= FINAL CTA ================= */}
      <section className="land-band land-band--navy" aria-labelledby="final-cta-heading">
        <div className="land-inner">
          <div className="final-cta-card" data-reveal>
            <span className="land-eyebrow land-eyebrow--dark">
              <Sparkles size={13} aria-hidden="true" />
              <span>Start Exploring Today</span>
            </span>
            <h2 id="final-cta-heading" className="land-title land-title--light" style={{ fontSize: 'clamp(1.9rem, 3.6vw, 2.75rem)' }}>
              Take a clearer look at every month’s cash flow
            </h2>
            <p className="land-desc land-desc--light" style={{ maxWidth: '52ch' }}>
              Launch an isolated interactive demo workspace with synthetic 6-month data, or create
              your own free SpendWise account in under a minute.
            </p>
            <div className="final-cta-actions">
              <button
                type="button"
                className="btn btn-primary btn-lg btn-pill"
                onClick={handleTryDemo}
                disabled={startingDemo}
              >
                <Sparkles size={18} aria-hidden="true" />
                <span>{startingDemo ? 'Preparing Demo...' : 'Try Interactive Demo'}</span>
              </button>
              <Link to="/register" className="btn btn-royal btn-lg btn-pill">
                <span>Create Account</span>
                <ArrowRight size={18} aria-hidden="true" />
              </Link>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}

export default LandingPage;
