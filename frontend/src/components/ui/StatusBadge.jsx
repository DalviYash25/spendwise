import { AlertCircle, AlertTriangle, CheckCircle2, Info } from 'lucide-react';

export function StatusBadge({ variant = 'neutral', icon = true, children }) {
  const Icon =
    variant === 'income'
      ? CheckCircle2
      : variant === 'warning'
        ? AlertTriangle
        : variant === 'expense'
          ? AlertCircle
          : Info;

  return (
    <span className={`badge badge--${variant}`}>
      {icon && <Icon size={12} aria-hidden="true" />}
      <span>{children}</span>
    </span>
  );
}

export default StatusBadge;
