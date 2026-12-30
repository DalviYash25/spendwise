import { Link } from 'react-router-dom';
import { ArrowLeft, Compass } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { usePageTitle } from '../hooks/usePageTitle';

export function NotFoundPage() {
  const { isAuthenticated } = useAuth();
  usePageTitle('Page Not Found');

  return (
    <div className="boot-loader" style={{ padding: 'var(--space-6)' }}>
      <div className="state-panel" style={{ maxWidth: 480, width: '100%' }}>
        <span className="state-icon" aria-hidden="true">
          <Compass size={22} />
        </span>
        <div className="notfound-code" aria-hidden="true">404</div>
        <h1 className="page-heading">Page not found</h1>
        <p className="state-text">
          The page you are looking for does not exist, may have moved, or the address might be mistyped.
        </p>
        <Link to={isAuthenticated ? '/dashboard' : '/'} className="btn btn-primary btn-pill">
          <ArrowLeft size={16} aria-hidden="true" />
          <span>{isAuthenticated ? 'Back to Dashboard' : 'Back to Home'}</span>
        </Link>
      </div>
    </div>
  );
}

export default NotFoundPage;
