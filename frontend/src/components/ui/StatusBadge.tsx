import { Badge } from './Badge';

interface StatusBadgeProps {
  active?: boolean;
  label?: string;
}

/** Etichetta di stato per le anagrafiche (attivo/inattivo) o per gli stati dei documenti. */
export function StatusBadge({ active, label }: StatusBadgeProps) {
  const isActive = active ?? false;
  const text = label ?? (isActive ? 'Attivo' : 'Inattivo');
  const tone = active === undefined ? 'neutral' : isActive ? 'success' : 'neutral';

  return <Badge tone={tone}>{text}</Badge>;
}
