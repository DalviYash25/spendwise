import CountUp from './CountUp';

/** Counts a sample figure up when it scrolls into view; shows it plainly where unsupported. */
export function Figure({ value, prefix = '', suffix = '' }) {
  const plain = `${prefix}${value.toLocaleString('en-IN', { minimumFractionDigits: 2 })}${suffix}`;
  if (typeof IntersectionObserver === 'undefined') return plain;
  return (
    <CountUp to={value} decimals={2} separator="," prefix={prefix} suffix={suffix} duration={1.4} />
  );
}
