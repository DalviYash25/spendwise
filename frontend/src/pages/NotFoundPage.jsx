import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

function NotFoundPage() {
  return (
    <section className="state-box" aria-labelledby="not-found-title">
      <div className="not-found-code" aria-hidden="true">404</div>
      <h1 id="not-found-title" className="state-box-title">Page not found</h1>
      <p className="state-box-message">
        The route you requested does not exist in this Phase 2 foundation build.
      </p>
      <div className="actions-row">
        <Link to="/" className="btn btn-primary">
          <ArrowLeft size={15} aria-hidden="true" />
          Back to Home
        </Link>
      </div>
    </section>
  );
}

export default NotFoundPage;
