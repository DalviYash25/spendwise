import { useEffect, useState } from 'react';
import { CheckCircle2, Database, Layers, Server, ShieldCheck, Sparkles } from 'lucide-react';
import { fetchDevStatus } from '../services/apiClient';
import LoadingState from '../components/LoadingState';
import ErrorState from '../components/ErrorState';

function WelcomePage() {
  const [reloadToken, setReloadToken] = useState(0);
  const [statusState, setStatusState] = useState({
    loading: true,
    data: null,
    error: null,
  });

  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    fetchDevStatus(controller.signal)
      .then((data) => {
        if (active) {
          setStatusState({ loading: false, data, error: null });
        }
      })
      .catch((err) => {
        if (!active || err?.name === 'CanceledError' || err?.code === 'ERR_CANCELED') {
          return;
        }
        setStatusState({
          loading: false,
          data: null,
          error: 'Backend dev smoke endpoint is unavailable on /api/dev/status. Start Spring Boot on port 8080 with profile "dev" and SPENDWISE_DEV_STATUS_ENABLED=true to verify connectivity.',
        });
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [reloadToken]);

  const handleRetry = () => {
    setStatusState({ loading: true, data: null, error: null });
    setReloadToken((count) => count + 1);
  };

  return (
    <>
      <section className="hero-card" aria-labelledby="welcome-heading">
        <span className="hero-eyebrow">
          <Sparkles size={14} aria-hidden="true" />
          Development Foundation Active
        </span>
        <h1 id="welcome-heading" className="hero-title">
          Welcome to SpendWise
        </h1>
        <p className="hero-subtitle">
          Smart Expense Management &amp; Analytics System. This Phase 2 foundation confirms that the
          React + Vite frontend, routing, styles, and same-origin API client are operational.
          No financial data, authentication screens, or analytics modules are active yet.
        </p>
      </section>

      <section className="grid-2" aria-label="Environment status">
        <article className="card">
          <h2 className="card-title">
            <Server size={18} aria-hidden="true" />
            Backend Connectivity (Dev-Only Smoke Check)
          </h2>
          {statusState.loading ? (
            <LoadingState inline message="Checking /api/dev/status via Vite proxy..." />
          ) : statusState.error ? (
            <ErrorState
              inline
              title="Backend Offline"
              message={statusState.error}
              onRetry={handleRetry}
            />
          ) : (
            <>
              <div className="status-row">
                <span className="status-pill status-pill--up">
                  <CheckCircle2 size={14} aria-hidden="true" />
                  {statusState.data.status}
                </span>
              </div>
              <ul className="meta-list">
                <li>Service: <code>{statusState.data.service}</code></li>
                <li>Phase: <code>{statusState.data.phase}</code></li>
                <li>Database configured: <code>{String(statusState.data.databaseConfigured)}</code></li>
                <li>Endpoint scope: <code>/api/dev/status (dev-only)</code></li>
              </ul>
            </>
          )}
        </article>

        <article className="card">
          <h2 className="card-title">
            <Database size={18} aria-hidden="true" />
            Database &amp; Security Status
          </h2>
          <div className="status-row">
            <span className="status-pill status-pill--pending">Planned for Phases 3&ndash;4</span>
          </div>
          <p className="card-text">
            Phase 2 intentionally runs without any database server. MariaDB 11.4 LTS schemas
            (<code>spendwise</code> and <code>spendwise_test</code>) and Flyway migrations begin in Phase 3.
            Session-based Spring Security begins in Phase 4.
          </p>
        </article>
      </section>

      <section className="grid-3" aria-label="Planned architecture">
        <article className="card">
          <h2 className="card-title">
            <Layers size={18} aria-hidden="true" />
            Modular Monolith
          </h2>
          <p className="card-text">
            Java 21 + Spring Boot 4.1.x backend organized into clear domain packages with
            BigDecimal precision and two-decimal INR JSON strings.
          </p>
        </article>

        <article className="card">
          <h2 className="card-title">
            <ShieldCheck size={18} aria-hidden="true" />
            Security by Design
          </h2>
          <p className="card-text">
            Same-origin Vite dev proxy for <code>/api</code> prepares for HttpOnly session cookies,
            CSRF protection, and strict per-user data isolation.
          </p>
        </article>

        <article className="card">
          <h2 className="card-title">
            <Sparkles size={18} aria-hidden="true" />
            Honest Progress
          </h2>
          <p className="card-text">
            Dashboard KPIs, transactions, budgets, Recharts analytics, CSV reports, and isolated
            demo accounts are scheduled across Phases 5&ndash;8.
          </p>
        </article>
      </section>
    </>
  );
}

export default WelcomePage;
