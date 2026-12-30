import { CURRENCY_SYMBOLS } from './constants';

const MONTH_NAMES = [
  'January', 'February', 'March', 'April', 'May', 'June',
  'July', 'August', 'September', 'October', 'November', 'December',
];

const SHORT_MONTH_NAMES = [
  'Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun',
  'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec',
];

/**
 * Formats an exact decimal string using Indian digit grouping (en-IN) for INR
 * or standard 3-digit grouping for USD/EUR/GBP, strictly without float arithmetic
 * so arbitrarily large aggregate totals (e.g. "19999999999999.98") never lose precision.
 */
export function formatMoney(rawAmount, currency = 'INR', options = {}) {
  const { showPlus = false } = options;
  if (rawAmount === null || rawAmount === undefined || rawAmount === '') {
    return '—';
  }
  const str = String(rawAmount).trim();
  const match = /^(-?)(\d+)(?:\.(\d+))?$/.exec(str);
  if (!match) {
    return str;
  }

  const isNegative = match[1] === '-';
  let intPart = match[2].replace(/^0+(?=\d)/, '');
  const rawFrac = match[3] || '';
  const fracPart = (rawFrac + '00').slice(0, 2);

  if (currency === 'INR') {
    if (intPart.length > 3) {
      const lastThree = intPart.slice(-3);
      const rest = intPart.slice(0, -3).replace(/\B(?=(\d{2})+(?!\d))/g, ',');
      intPart = `${rest},${lastThree}`;
    }
  } else {
    intPart = intPart.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  }

  const symbol = CURRENCY_SYMBOLS[currency] || '₹';
  const isZero = /^0+$/.test(match[2]) && fracPart === '00';
  let sign = '';
  if (isNegative && !isZero) {
    sign = '-';
  } else if (showPlus && !isZero) {
    sign = '+';
  }
  return `${sign}${symbol}${intPart}.${fracPart}`;
}

/**
 * Converts a backend decimal string to a JavaScript number strictly for
 * Recharts plotting. Never use for displayed monetary values or API payloads.
 */
export function toChartNumber(rawAmount) {
  if (rawAmount === null || rawAmount === undefined || rawAmount === '') {
    return 0;
  }
  const num = Number(rawAmount);
  return Number.isFinite(num) ? num : 0;
}

/**
 * Formats compact chart axis tick values (e.g., 15000 -> "₹15k", 120000 -> "₹1.2L").
 */
export function formatAxisAmount(value, currency = 'INR') {
  const symbol = CURRENCY_SYMBOLS[currency] || '₹';
  const num = Number(value);
  if (!Number.isFinite(num)) return `${symbol}0`;
  const abs = Math.abs(num);
  const sign = num < 0 ? '-' : '';
  if (currency === 'INR') {
    if (abs >= 1e7) return `${sign}${symbol}${(abs / 1e7).toFixed(1)}Cr`;
    if (abs >= 1e5) return `${sign}${symbol}${(abs / 1e5).toFixed(1)}L`;
    if (abs >= 1e3) return `${sign}${symbol}${(abs / 1e3).toFixed(0)}k`;
  } else {
    if (abs >= 1e6) return `${sign}${symbol}${(abs / 1e6).toFixed(1)}M`;
    if (abs >= 1e3) return `${sign}${symbol}${(abs / 1e3).toFixed(0)}k`;
  }
  return `${sign}${symbol}${abs.toFixed(0)}`;
}

export function formatPercent(rawPercent, options = {}) {
  const { fallback = 'Not available', showPlus = false } = options;
  if (rawPercent === null || rawPercent === undefined || rawPercent === '') {
    return fallback;
  }
  const str = String(rawPercent).trim();
  if (str === 'NaN' || str === 'Infinity' || str === '-Infinity') {
    return fallback;
  }
  const isNegative = str.startsWith('-');
  const isZero = /^-?0+(\.0+)?$/.test(str);
  const prefix = showPlus && !isNegative && !isZero ? '+' : '';
  return `${prefix}${str}%`;
}

export function formatDate(isoDate) {
  if (!isoDate) return '—';
  const parts = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(isoDate));
  if (!parts) return String(isoDate);
  const day = Number(parts[3]);
  const monthIdx = Number(parts[2]) - 1;
  const year = parts[1];
  return `${day} ${SHORT_MONTH_NAMES[monthIdx] || parts[2]} ${year}`;
}

export function formatDateTime(isoInstant) {
  if (!isoInstant) return '—';
  const date = new Date(isoInstant);
  if (Number.isNaN(date.getTime())) return String(isoInstant);
  return date.toLocaleString('en-IN', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function formatMonthYear(year, month) {
  const idx = Number(month) - 1;
  if (idx < 0 || idx > 11) return `${year}-${month}`;
  return `${MONTH_NAMES[idx]} ${year}`;
}

export function getMonthOptions() {
  return MONTH_NAMES.map((label, idx) => ({ value: idx + 1, label }));
}

export function getYearOptions(centerYear = new Date().getFullYear()) {
  const years = [];
  for (let y = centerYear + 1; y >= Math.max(2000, centerYear - 5); y -= 1) {
    years.push(y);
  }
  return years;
}

export function getCurrentYearMonth() {
  const now = new Date();
  return { year: now.getFullYear(), month: now.getMonth() + 1 };
}

export function getTodayIsoDate() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function getMonthDateBounds(year, month) {
  const mStr = String(month).padStart(2, '0');
  const lastDay = new Date(year, month, 0).getDate();
  return {
    startDate: `${year}-${mStr}-01`,
    endDate: `${year}-${mStr}-${String(lastDay).padStart(2, '0')}`,
  };
}

export function shiftYearMonth(year, month, deltaMonths) {
  const date = new Date(year, month - 1 + deltaMonths, 1);
  return { year: date.getFullYear(), month: date.getMonth() + 1 };
}

export function compareDecimalStrings(a, b) {
  const parse = (s) => {
    const m = /^(-?)(\d+)(?:\.(\d+))?$/.exec(String(s).trim());
    if (!m) return null;
    const neg = m[1] === '-';
    const intP = m[2].replace(/^0+(?=\d)/, '');
    const frac = (m[3] || '').padEnd(2, '0').slice(0, 2);
    return { neg, intP, frac };
  };
  const pa = parse(a);
  const pb = parse(b);
  if (!pa || !pb) return 0;
  if (pa.neg !== pb.neg) return pa.neg ? -1 : 1;
  const sign = pa.neg ? -1 : 1;
  if (pa.intP.length !== pb.intP.length) {
    return (pa.intP.length - pb.intP.length) * sign;
  }
  if (pa.intP !== pb.intP) {
    return (pa.intP < pb.intP ? -1 : 1) * sign;
  }
  if (pa.frac !== pb.frac) {
    return (pa.frac < pb.frac ? -1 : 1) * sign;
  }
  return 0;
}
