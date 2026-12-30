import { useEffect, useRef, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  BarChart3,
  ChevronLeft,
  ChevronRight,
  FileSpreadsheet,
  LayoutDashboard,
  LogOut,
  Menu,
  PiggyBank,
  ReceiptText,
  Settings,
  Tags,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { useToast } from '../context/ToastContext';
import { usePageTitle } from '../hooks/usePageTitle';
import { BrandLogo } from '../components/ui/BrandLogo';
import { ThemeToggle } from '../components/ui/ThemeToggle';
import { DemoBanner } from '../components/feedback/DemoBanner';
import { updateProfile } from '../services/authService';
import { extractApiError } from '../utils/errorUtils';

const NAV_ITEMS = [
  { to: '/dashboard', label: 'Dashboard', Icon: LayoutDashboard },
  { to: '/transactions', label: 'Transactions', Icon: ReceiptText },
  { to: '/categories', label: 'Categories', Icon: Tags },
  { to: '/budgets', label: 'Budgets', Icon: PiggyBank },
  { to: '/analytics', label: 'Analytics', Icon: BarChart3 },
  { to: '/reports', label: 'Reports', Icon: FileSpreadsheet },
];

const ROUTE_TITLES = {
  '/dashboard': 'Dashboard',
  '/transactions': 'Transactions',
  '/categories': 'Categories',
  '/budgets': 'Budgets',
  '/analytics': 'Analytics',
  '/reports': 'Reports',
  '/settings': 'Settings',
};

function getInitials(name) {
  if (!name) return 'U';
  const parts = name.trim().split(/\s+/).filter(Boolean);
  return parts.length >= 2
    ? `${parts[0][0]}${parts[1][0]}`.toUpperCase()
    : parts[0].slice(0, 2).toUpperCase();
}

export function AppLayout() {
  const { user, isDemo, logout, updateUser } = useAuth();
  const { setThemePreference } = useTheme();
  const toast = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef(null);

  const pageTitle = ROUTE_TITLES[location.pathname] || 'SpendWise';
  usePageTitle(pageTitle);

  useEffect(() => {
    const handleOutside = (event) => {
      if (menuRef.current && !menuRef.current.contains(event.target)) {
        setMenuOpen(false);
      }
    };
    const handleEsc = (event) => {
      if (event.key === 'Escape') {
        setMenuOpen(false);
        setMobileOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    document.addEventListener('keydown', handleEsc);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      document.removeEventListener('keydown', handleEsc);
    };
  }, []);

  const handleLogout = async () => {
    setMenuOpen(false);
    setMobileOpen(false);
    await logout();
    toast.info('You have been signed out.');
    navigate('/');
  };

  const handleThemeSync = async (nextTheme) => {
    setThemePreference(nextTheme);
    if (!user) return;
    try {
      const updated = await updateProfile({
        fullName: user.fullName,
        preferredCurrency: user.preferredCurrency,
        themePreference: nextTheme,
        budgetAlertThresholdPct: user.budgetAlertThresholdPct,
      });
      updateUser(updated);
    } catch (err) {
      const parsed = extractApiError(err, 'Theme updated locally, but could not sync to profile.');
      toast.warning(parsed.message);
    }
  };

  return (
    <div className="shell">
      <a href="#main-content" className="skip-link">
        Skip to main content
      </a>

      {mobileOpen && (
        <div
          className="sidebar-backdrop"
          aria-hidden="true"
          onClick={() => setMobileOpen(false)}
        />
      )}

      <aside
        className={`sidebar ${collapsed ? 'sidebar--collapsed' : ''} ${mobileOpen ? 'sidebar--mobile-open' : ''}`}
        aria-label="Sidebar navigation"
      >
        <div className="sidebar-brand-row">
          <NavLink to="/dashboard" aria-label="SpendWise dashboard" onClick={() => setMobileOpen(false)}>
            <BrandLogo compact={collapsed && !mobileOpen} tone="light" size={32} />
          </NavLink>
          <button
            type="button"
            className="btn btn-ghost btn-icon collapse-toggle-btn"
            onClick={() => setCollapsed((prev) => !prev)}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            title={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          >
            {collapsed ? <ChevronRight size={16} aria-hidden="true" /> : <ChevronLeft size={16} aria-hidden="true" />}
          </button>
          {mobileOpen && (
            <button
              type="button"
              className="btn btn-ghost btn-icon mobile-menu-btn"
              onClick={() => setMobileOpen(false)}
              aria-label="Close navigation menu"
            >
              <X size={18} aria-hidden="true" />
            </button>
          )}
        </div>

        <nav className="sidebar-nav" aria-label="Main sections">
          <div className="sidebar-section-label">Workspace</div>
          {NAV_ITEMS.map(({ to, label, Icon }) => (
            <NavLink
              key={to}
              to={to}
              onClick={() => setMobileOpen(false)}
              className={({ isActive }) => `nav-item ${isActive ? 'nav-item--active' : ''}`}
              title={collapsed ? label : undefined}
            >
              <Icon size={18} strokeWidth={1.9} aria-hidden="true" />
              <span className="nav-label">{label}</span>
            </NavLink>
          ))}
          <div className="sidebar-section-label" style={{ marginTop: 'var(--space-4)' }}>
            Account
          </div>
          <NavLink
            to="/settings"
            onClick={() => setMobileOpen(false)}
            className={({ isActive }) => `nav-item ${isActive ? 'nav-item--active' : ''}`}
            title={collapsed ? 'Settings' : undefined}
          >
            <Settings size={18} strokeWidth={1.9} aria-hidden="true" />
            <span className="nav-label">Settings</span>
          </NavLink>
        </nav>

        <div className="sidebar-footer">
          <button type="button" className="nav-item" onClick={handleLogout} title="Log out">
            <LogOut size={18} strokeWidth={1.9} aria-hidden="true" />
            <span className="nav-label">Log out</span>
          </button>
        </div>
      </aside>

      <div className={`shell-main ${collapsed ? 'shell-main--collapsed' : ''}`}>
        <header className="topbar">
          <div className="topbar-left">
            <button
              type="button"
              className="btn btn-ghost btn-icon mobile-menu-btn"
              onClick={() => setMobileOpen(true)}
              aria-label="Open navigation menu"
              aria-expanded={mobileOpen}
            >
              <Menu size={20} aria-hidden="true" />
            </button>
            <h1 className="topbar-title">{pageTitle}</h1>
          </div>

          <div className="topbar-right">
            <ThemeToggle onSelect={handleThemeSync} />

            <div className="profile-menu" ref={menuRef}>
              <button
                type="button"
                className="profile-trigger"
                aria-expanded={menuOpen}
                aria-haspopup="menu"
                onClick={() => setMenuOpen((prev) => !prev)}
                aria-label="Open user menu"
              >
                <span className="avatar" aria-hidden="true">
                  {getInitials(user?.fullName)}
                </span>
                <span className="profile-name">{user?.fullName || 'Account'}</span>
              </button>

              {menuOpen && (
                <div className="dropdown-menu" role="menu">
                  <div className="dropdown-header">
                    <div style={{ fontWeight: 700, fontSize: '0.875rem' }}>{user?.fullName}</div>
                    <div className="text-muted" style={{ fontSize: '0.75rem', overflowWrap: 'anywhere' }}>
                      {isDemo ? 'Temporary Demo Account' : user?.email}
                    </div>
                  </div>
                  <button
                    type="button"
                    className="dropdown-item"
                    role="menuitem"
                    onClick={() => {
                      setMenuOpen(false);
                      navigate('/settings');
                    }}
                  >
                    <Settings size={15} aria-hidden="true" />
                    <span>Settings &amp; Profile</span>
                  </button>
                  <button
                    type="button"
                    className="dropdown-item dropdown-item--danger"
                    role="menuitem"
                    onClick={handleLogout}
                  >
                    <LogOut size={15} aria-hidden="true" />
                    <span>Log out</span>
                  </button>
                </div>
              )}
            </div>
          </div>
        </header>

        <DemoBanner />

        <main id="main-content" className="page-content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}

export default AppLayout;
