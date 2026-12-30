export function ChartContainer({ title, subtitle, summaryText, actions, children }) {
  return (
    <section className="card" aria-label={title}>
      <div className="card-header">
        <div>
          <h2 className="card-title">{title}</h2>
          {subtitle && <p className="card-subtitle">{subtitle}</p>}
        </div>
        {actions && <div className="page-actions">{actions}</div>}
      </div>
      {summaryText && <p className="sr-only">{summaryText}</p>}
      {children}
    </section>
  );
}

export default ChartContainer;
