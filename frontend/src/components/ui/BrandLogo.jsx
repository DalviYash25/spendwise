import { useId } from 'react';

export function BrandLogo({ compact = false, tone = 'default', size = 34 }) {
  const gradId = useId();

  return (
    <span className={`brand ${tone === 'light' ? 'brand--light' : ''}`}>
      <span className="brand-mark" style={{ width: size, height: size }} aria-hidden="true">
        <svg viewBox="0 0 40 40" width={size} height={size} fill="none" aria-hidden="true">
          <rect
            width="40"
            height="40"
            rx="11"
            fill={tone === 'light' ? '#112240' : '#0B1628'}
          />
          <rect
            x="1"
            y="1"
            width="38"
            height="38"
            rx="10"
            stroke="rgba(255,255,255,0.14)"
            strokeWidth="1.2"
          />
          <path
            d="M9.5 27L16.5 19L22.5 23.5L30.5 12.5"
            stroke={`url(#${gradId})`}
            strokeWidth="3.2"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
          <path
            d="M25.2 12.5H30.5V17.8"
            stroke="#14B8A6"
            strokeWidth="3"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
          <circle cx="9.5" cy="27" r="2.2" fill="#059669" />
          <circle cx="22.5" cy="23.5" r="2" fill="#3B82F6" />
          <defs>
            <linearGradient id={gradId} x1="9.5" y1="27" x2="30.5" y2="12.5" gradientUnits="userSpaceOnUse">
              <stop stopColor="#059669" />
              <stop offset="0.55" stopColor="#14B8A6" />
              <stop offset="1" stopColor="#3B82F6" />
            </linearGradient>
          </defs>
        </svg>
      </span>
      {!compact && (
        <span className="brand-text">
          Spend<span className="brand-text-accent">Wise</span>
        </span>
      )}
    </span>
  );
}

export default BrandLogo;
