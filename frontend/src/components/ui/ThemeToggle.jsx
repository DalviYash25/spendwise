import { Monitor, Moon, Sun } from 'lucide-react';
import { useTheme } from '../../context/ThemeContext';

const OPTIONS = [
  { value: 'LIGHT', label: 'Light', Icon: Sun },
  { value: 'DARK', label: 'Dark', Icon: Moon },
  { value: 'SYSTEM', label: 'System', Icon: Monitor },
];

export function ThemeToggle({ onSelect, showLabels = false }) {
  const { preference, setThemePreference } = useTheme();

  const handleChange = (val) => {
    setThemePreference(val);
    if (typeof onSelect === 'function') {
      onSelect(val);
    }
  };

  return (
    <div className="theme-toggle" role="group" aria-label="Theme selection">
      {OPTIONS.map(({ value, label, Icon }) => (
        <button
          key={value}
          type="button"
          className="theme-toggle-btn"
          aria-pressed={preference === value}
          aria-label={`Use ${label.toLowerCase()} theme`}
          title={`${label} theme`}
          onClick={() => handleChange(value)}
        >
          <Icon size={15} aria-hidden="true" />
          {showLabels && <span className="theme-toggle-label">{label}</span>}
        </button>
      ))}
    </div>
  );
}

export default ThemeToggle;
