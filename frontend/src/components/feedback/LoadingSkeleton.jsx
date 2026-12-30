export function LoadingSkeleton({ rows = 4, height = 44 }) {
  return (
    <div role="status" aria-label="Loading content" style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
      {Array.from({ length: rows }).map((_, idx) => (
        <div
          key={idx}
          className="skeleton"
          style={{ height: `${height}px`, width: '100%' }}
        />
      ))}
      <span className="sr-only">Loading...</span>
    </div>
  );
}

export function KpiSkeletonGrid({ count = 4 }) {
  return (
    <div className="kpi-grid" role="status" aria-label="Loading summary metrics">
      {Array.from({ length: count }).map((_, idx) => (
        <div key={idx} className="skeleton" style={{ height: '112px' }} />
      ))}
      <span className="sr-only">Loading metrics...</span>
    </div>
  );
}

export default LoadingSkeleton;
