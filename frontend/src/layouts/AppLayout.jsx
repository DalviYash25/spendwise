import { Link, Outlet } from 'react-router-dom';
import { Wallet } from 'lucide-react';

function AppLayout() {
  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-header-inner">
          <Link to="/" className="brand" aria-label="SpendWise home">
            <span className="brand-mark" aria-hidden="true">
              <Wallet size={18} />
            </span>
            <span>SpendWise</span>
          </Link>
          <span className="header-badge">Phase 2 Foundation</span>
        </div>
      </header>

      <main className="app-main">
        <Outlet />
      </main>

      <footer className="app-footer">
        SpendWise &mdash; Smart Expense Management &amp; Analytics System &middot; Project Owner: Yash Ravindra Dalvi
      </footer>
    </div>
  );
}

export default AppLayout;
