import { useEffect, useState } from 'react';
import { Link, Outlet, useNavigate } from 'react-router-dom';
import { ArrowUpRight, ChevronRight, Loader2, Menu, Sparkles, X } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { BrandLogo } from '../components/ui/BrandLogo';
import { ThemeToggle } from '../components/ui/ThemeToggle';
import { BackToTopButton } from '../components/ui/BackToTopButton';
import { extractApiError } from '../utils/errorUtils';

const NAV_ANCHORS = [
  { id: 'features', label: 'Features' },
  { id: 'how-it-works', label: 'How It Works' },
  { id: 'analytics', label: 'Analytics' },
  { id: 'faq', label: 'FAQ' },
];

const GITHUB_REPO_URL = 'https://github.com/DalviYash25/spendwise';
const GITHUB_PROFILE_URL = 'https://github.com/DalviYash25';
const PORTFOLIO_URL = 'https://dalviyash25.github.io/';

export function PublicLayout() {
  const { isAuthenticated, startDemo } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();

  const [scrolled, setScrolled] = useState(false);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [activeSection, setActiveSection] = useState('');
  const [startingDemo, setStartingDemo] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 18);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  useEffect(() => {
    if (typeof IntersectionObserver === 'undefined') return undefined;
    const sections = NAV_ANCHORS.map((n) => document.getElementById(n.id)).filter(Boolean);
    if (sections.length === 0) return undefined;

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            setActiveSection(entry.target.id);
          }
        });
      },
      { rootMargin: '-28% 0px -58% 0px', threshold: 0.05 }
    );

    sections.forEach((s) => observer.observe(s));
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    if (!drawerOpen) return undefined;
    const onKey = (e) => {
      if (e.key === 'Escape') setDrawerOpen(false);
    };
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    document.addEventListener('keydown', onKey);
    return () => {
      document.body.style.overflow = prev;
      document.removeEventListener('keydown', onKey);
    };
  }, [drawerOpen]);

  const handleAnchorClick = (event, id) => {
    const el = document.getElementById(id);
    if (el) {
      event.preventDefault();
      setDrawerOpen(false);
      setActiveSection(id);
      const prefersReduced =
        window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
      el.scrollIntoView({ behavior: prefersReduced ? 'auto' : 'smooth', block: 'start' });
    }
  };

  const handleTryDemo = async () => {
    setDrawerOpen(false);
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
    <div style={{ minHeight: '100vh', display: 'flex', flexDirection: 'column' }}>
      <a href="#main-content" className="skip-link">
        Skip to main content
      </a>

      <header className={`pub-header ${scrolled ? 'pub-header--scrolled' : ''}`}>
        <div className="pub-header-inner">
          <Link to="/" aria-label="SpendWise home" onClick={() => setDrawerOpen(false)}>
            <BrandLogo tone="light" />
          </Link>

          <nav className="pub-nav-links" aria-label="Landing sections">
            {NAV_ANCHORS.map((item) => (
              <a
                key={item.id}
                href={`#${item.id}`}
                onClick={(e) => handleAnchorClick(e, item.id)}
                className={`pub-nav-link ${activeSection === item.id ? 'pub-nav-link--active' : ''}`}
              >
                {item.label}
              </a>
            ))}
          </nav>

          <div className="pub-nav-actions">
            <div className="theme-toggle--dark">
              <ThemeToggle />
            </div>
            {isAuthenticated ? (
              <Link to="/dashboard" className="btn btn-primary btn-sm btn-pill">
                Open Dashboard
              </Link>
            ) : (
              <>
                <Link to="/login" className="pub-login-link">
                  Login
                </Link>
                <button
                  type="button"
                  className="btn btn-primary btn-sm btn-pill"
                  onClick={handleTryDemo}
                  disabled={startingDemo}
                >
                  {startingDemo ? (
                    <>
                      <Loader2 size={14} className="spinner" aria-hidden="true" />
                      <span>Starting...</span>
                    </>
                  ) : (
                    <>
                      <Sparkles size={14} aria-hidden="true" />
                      <span>Try Live Demo</span>
                    </>
                  )}
                </button>
              </>
            )}
          </div>

          <button
            type="button"
            className="pub-mobile-toggle"
            aria-label={drawerOpen ? 'Close navigation menu' : 'Open navigation menu'}
            aria-expanded={drawerOpen}
            onClick={() => setDrawerOpen((prev) => !prev)}
          >
            {drawerOpen ? <X size={20} aria-hidden="true" /> : <Menu size={20} aria-hidden="true" />}
          </button>
        </div>
      </header>

      {drawerOpen && (
        <div
          className="pub-mobile-drawer"
          role="presentation"
          onClick={(e) => {
            if (e.target === e.currentTarget) setDrawerOpen(false);
          }}
        >
          <nav className="pub-mobile-panel" aria-label="Mobile navigation">
            {NAV_ANCHORS.map((item) => (
              <a
                key={item.id}
                href={`#${item.id}`}
                onClick={(e) => handleAnchorClick(e, item.id)}
                className={`pub-mobile-link ${activeSection === item.id ? 'pub-mobile-link--active' : ''}`}
              >
                {item.label}
              </a>
            ))}
            <div className="pub-mobile-divider" />
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', padding: '4px 6px' }}>
              <span style={{ fontSize: 'var(--text-sm)', color: 'var(--text-secondary)', fontWeight: 600 }}>Theme</span>
              <div className="theme-toggle--dark">
                <ThemeToggle />
              </div>
            </div>
            <div className="pub-mobile-actions">
              {isAuthenticated ? (
                <Link
                  to="/dashboard"
                  className="btn btn-primary btn-pill btn-block"
                  onClick={() => setDrawerOpen(false)}
                >
                  Open Dashboard
                </Link>
              ) : (
                <>
                  <button
                    type="button"
                    className="btn btn-primary btn-pill btn-block"
                    onClick={handleTryDemo}
                    disabled={startingDemo}
                  >
                    <Sparkles size={15} aria-hidden="true" />
                    <span>{startingDemo ? 'Preparing Demo...' : 'Try Live Demo'}</span>
                  </button>
                  <Link
                    to="/register"
                    className="btn btn-royal btn-pill btn-block"
                    onClick={() => setDrawerOpen(false)}
                  >
                    Create Free Account
                  </Link>
                  <Link
                    to="/login"
                    className="btn btn-hero-ghost btn-pill btn-block"
                    onClick={() => setDrawerOpen(false)}
                  >
                    Login
                  </Link>
                </>
              )}
            </div>
          </nav>
        </div>
      )}

      <main id="main-content" style={{ flex: 1 }}>
        <Outlet />
      </main>

      <footer className="pub-footer">
        <div className="pub-footer-inner">
          <div className="pub-footer-grid">
            <div>
              <Link to="/" aria-label="SpendWise home">
                <BrandLogo tone="light" />
              </Link>
              <p style={{ marginTop: 'var(--space-4)', fontSize: 'var(--text-sm)', color: 'var(--text-muted)', maxWidth: '38ch', lineHeight: 1.65 }}>
                A privacy-first personal expense management and analytics workspace built with exact
                decimal precision in INR (₹). No bank logins or third-party trackers required.
              </p>
            </div>

            <div>
              <h2 className="pub-footer-heading">Product</h2>
              <ul className="pub-footer-links">
                {NAV_ANCHORS.map((item) => (
                  <li key={item.id}>
                    <a
                      href={`#${item.id}`}
                      onClick={(e) => handleAnchorClick(e, item.id)}
                      className="pub-footer-link"
                    >
                      <ChevronRight size={14} aria-hidden="true" />
                      <span>{item.label}</span>
                    </a>
                  </li>
                ))}
              </ul>
            </div>

            <div>
              <h2 className="pub-footer-heading">Workspace</h2>
              <ul className="pub-footer-links">
                <li>
                  <button
                    type="button"
                    onClick={handleTryDemo}
                    className="pub-footer-link"
                    style={{ background: 'none', border: 'none', padding: 0, cursor: 'pointer' }}
                  >
                    <ChevronRight size={14} aria-hidden="true" />
                    <span>Try Interactive Demo</span>
                  </button>
                </li>
                <li>
                  <Link to="/register" className="pub-footer-link">
                    <ChevronRight size={14} aria-hidden="true" />
                    <span>Create Account</span>
                  </Link>
                </li>
                <li>
                  <Link to="/login" className="pub-footer-link">
                    <ChevronRight size={14} aria-hidden="true" />
                    <span>Login</span>
                  </Link>
                </li>
              </ul>
            </div>

            <div>
              <h2 className="pub-footer-heading">Engineering &amp; Credits</h2>
              <ul className="pub-footer-links">
                <li>
                  <a
                    href={PORTFOLIO_URL}
                    target="_blank"
                    rel="noreferrer"
                    className="pub-footer-link"
                  >
                    <span>Developer Portfolio</span>
                    <ArrowUpRight size={14} aria-hidden="true" />
                  </a>
                </li>
                <li>
                  <a
                    href={GITHUB_REPO_URL}
                    target="_blank"
                    rel="noreferrer"
                    className="pub-footer-link"
                  >
                    <span>GitHub Repository</span>
                    <ArrowUpRight size={14} aria-hidden="true" />
                  </a>
                </li>
                <li>
                  <a
                    href={GITHUB_PROFILE_URL}
                    target="_blank"
                    rel="noreferrer"
                    className="pub-footer-link"
                  >
                    <span>Yash Ravindra Dalvi</span>
                    <ArrowUpRight size={14} aria-hidden="true" />
                  </a>
                </li>
              </ul>
            </div>
          </div>

          <div className="pub-footer-bottom">
            <span>
              SpendWise &middot; Designed &amp; engineered by{' '}
              <strong style={{ color: 'var(--text)' }}>Yash Ravindra Dalvi</strong>
            </span>
            <span>All ledger values displayed strictly in INR (₹) · Portfolio engineering project</span>
          </div>
        </div>
      </footer>

      <BackToTopButton />
    </div>
  );
}

export default PublicLayout;
