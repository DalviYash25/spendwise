export function KpiCard({ label, value, meta, icon, tone = 'primary', valueTone = '' }) {
  return (
    <article className="kpi-card">
      <div className="kpi-top">
        <span className="kpi-label">{label}</span>
        {icon && (
          <span className={`kpi-icon kpi-icon--${tone}`} aria-hidden="true">
            {icon}
          </span>
        )}
      </div>
      <div className={`kpi-value tabular-nums ${valueTone ? `kpi-value--${valueTone}` : ''}`}>
        {value}
      </div>
      {meta && <p className="kpi-meta">{meta}</p>}
    </article>
  );
}

export default KpiCard;
