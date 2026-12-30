import { Inbox } from 'lucide-react';

export function EmptyState({ icon, title, message, action, inline = false }) {
  return (
    <div className={`state-panel ${inline ? 'state-panel--inline' : ''}`}>
      <span className="state-icon" aria-hidden="true">
        {icon || <Inbox size={20} />}
      </span>
      <h3 className="state-title">{title}</h3>
      {message && <p className="state-text">{message}</p>}
      {action}
    </div>
  );
}

export default EmptyState;
