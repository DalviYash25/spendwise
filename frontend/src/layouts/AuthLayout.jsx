import { Link, Outlet } from 'react-router-dom';
import { BarChart3, Lock, PiggyBank, ReceiptText } from 'lucide-react';
import { BrandLogo } from '../components/ui/BrandLogo';
import { ThemeToggle } from '../components/ui/ThemeToggle';

const HIGHLIGHTS = [
  { icon: ReceiptText, text: 'Exact BigDecimal INR tracking with custom categories' },
  { icon: PiggyBank, text: 'Monthly budgets with threshold alerts and month copy' },
  { icon: BarChart3, text: 'Interactive trends, breakdowns, and formula-safe CSV export' },
  { icon: Lock, text: 'HttpOnly session cookies, BCrypt hashing, and CSRF protection' },
];

export function AuthLayout() {
  return (
    <div className="auth-shell">
      <a href="#main-content" className="skip-link">
        Skip to main content
      </a>

      <aside className="auth-aside" aria-label="SpendWise highlights">
        <div>
          <Link to="/" aria-label="Back to SpendWise home">
            <BrandLogo tone="light" />
          </Link>
        </div>

        <div>
          <h2 className="auth-aside-title">
            Make every <span>rupee</span> easier to understand.
          </h2>
          <p className="auth-aside-copy">
            Keep income, expenses, budgets, and monthly reviews inside one calm, isolated workspace
            built without external bank logins.
          </p>

          <ul className="auth-feature-list">
            {HIGHLIGHTS.map((item) => {
              const Icon = item.icon;
              return (
                <li key={item.text} className="auth-feature-item">
                  <span className="auth-feature-icon" aria-hidden="true">
                    <Icon size={16} />
                  </span>
                  <span>{item.text}</span>
                </li>
              );
            })}
          </ul>
        </div>

        <p className="auth-aside-foot">
          SpendWise &middot; Privacy-first personal expense management in INR (₹)
        </p>
      </aside>

      <div className="auth-panel">
        <header className="auth-topbar">
          <Link to="/" aria-label="Back to SpendWise home" className="auth-topbar-brand">
            <BrandLogo />
          </Link>
          <div style={{ marginLeft: 'auto' }}>
            <ThemeToggle />
          </div>
        </header>

        <main id="main-content" className="auth-main">
          <Outlet />
        </main>
      </div>
    </div>
  );
}

export default AuthLayout;
