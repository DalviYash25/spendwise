import { AlertCircle, RefreshCw } from 'lucide-react';

function ErrorState({
  title = 'Unable to load data',
  message = 'Please try again in a moment.',
  onRetry,
  inline = false,
}) {
  return (
    <div
      className={inline ? 'state-box state-box--inline' : 'state-box'}
      role="alert"
    >
      <AlertCircle size={18} color="var(--danger)" aria-hidden="true" />
      <div>
        <p className="state-box-title">{title}</p>
        <p className="state-box-message">{message}</p>
        {onRetry ? (
          <div style={{ marginTop: '0.75rem' }}>
            <button type="button" className="btn btn-secondary" onClick={onRetry}>
              <RefreshCw size={14} aria-hidden="true" />
              Retry
            </button>
          </div>
        ) : null}
      </div>
    </div>
  );
}

export default ErrorState;
