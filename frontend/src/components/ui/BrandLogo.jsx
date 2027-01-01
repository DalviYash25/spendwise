export function BrandLogo({ compact = false, tone = 'default', size = 34 }) {
  return (
    <span className={`brand ${tone === 'light' ? 'brand--light' : ''}`}>
      <span className="brand-mark" style={{ width: size, height: size }} aria-hidden="true">
        <svg viewBox="0 0 40 40" width={size} height={size} fill="none" aria-hidden="true">
          <rect width="40" height="40" rx="11" fill="#1F3D2E" />
          <path d="M11 13H29M11 20H25M11 27H19" stroke="#FAF6EF" strokeWidth="3" strokeLinecap="round" />
          <circle cx="28" cy="27" r="3.2" fill="#C8673F" />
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
