import { Loader2 } from 'lucide-react';

function LoadingState({ message = 'Loading...', inline = false }) {
  return (
    <div
      className={inline ? 'state-box state-box--inline' : 'state-box'}
      role="status"
      aria-live="polite"
    >
      <Loader2 size={18} className="spinner" aria-hidden="true" />
      <p className="state-box-message">{message}</p>
    </div>
  );
}

export default LoadingState;
