import { AlertTriangle, RotateCw } from 'lucide-react';

export function ErrorState({ title = 'Could not load data', message, onRetry, inline = false }) {
  return (
    <div className={`state-panel ${inline ? 'state-panel--inline' : ''}`} role="alert">
      <span className="state-icon state-icon--error" aria-hidden="true">
        <AlertTriangle size={20} />
      </span>
      <h3 className="state-title">{title}</h3>
      {message && <p className="state-text">{message}</p>}
      {onRetry && (
        <button type="button" className="btn btn-secondary btn-sm" onClick={onRetry}>
          <RotateCw size={14} aria-hidden="true" />
          <span>Try again</span>
        </button>
      )}
    </div>
  );
}

export default ErrorState;
