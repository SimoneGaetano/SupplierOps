import { cx } from '../../lib/cx';
import { useTheme } from '../../theme/ThemeContext';
import type { ThemePreference } from '../../theme/theme';
import { IconMonitor, IconMoon, IconSun } from './icons';

/** Ordine del giro: un clic porta alla preferenza successiva e dall'ultima si torna alla prima. */
const ORDER: ThemePreference[] = ['light', 'dark', 'system'];

const ICONS: Record<ThemePreference, typeof IconSun> = {
  light: IconSun,
  dark: IconMoon,
  system: IconMonitor,
};

const LABELS: Record<ThemePreference, string> = {
  light: 'Chiaro',
  dark: 'Scuro',
  system: 'Sistema',
};

interface ThemeSwitcherProps {
  className?: string;
}

/**
 * Selettore del tema: **un solo tasto** che gira su tre stati — chiaro (sole), scuro (luna),
 * sistema (schermo) — nell'ordine chiaro → scuro → sistema → chiaro.
 *
 * Sta nella barra in alto a destra e mostra solo l'icona dello stato attivo: il nome resta in
 * `aria-label` (per i lettori di schermo) e nel suggerimento al passaggio del puntatore (`title`,
 * che dice anche quale sarà lo stato dopo il clic). Con «Sistema» decide `prefers-color-scheme` e
 * l'app resta in ascolto dei cambi del sistema operativo.
 */
export function ThemeSwitcher({ className }: ThemeSwitcherProps) {
  const { preference, setPreference } = useTheme();
  const CurrentIcon = ICONS[preference];
  const label = LABELS[preference];
  const next = ORDER[(ORDER.indexOf(preference) + 1) % ORDER.length];

  return (
    <button
      type="button"
      onClick={() => setPreference(next)}
      aria-label={`Tema: ${label}`}
      title={`Tema: ${label} — clic per ${LABELS[next].toLowerCase()}`}
      className={cx(
        'inline-flex shrink-0 items-center justify-center rounded-lg border border-border bg-surface p-2 text-text-muted transition-colors hover:bg-surface-muted hover:text-text',
        className,
      )}
    >
      <CurrentIcon className="size-4" />
    </button>
  );
}
