interface StatusBadgeProps {
  active?: boolean;
  label?: string;
}

/** Etichetta di stato per le anagrafiche (attivo/inattivo) o per gli stati dei documenti. */
export function StatusBadge({ active, label }: StatusBadgeProps) {
  const isActive = active ?? false;
  const text = label ?? (isActive ? 'Attivo' : 'Inattivo');
  const tone =
    active === undefined
      ? 'border-slate-200 bg-slate-100 text-slate-700'
      : isActive
        ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
        : 'border-slate-200 bg-slate-100 text-slate-600';

  return (
    <span
      className={`inline-flex items-center rounded-full border px-2 py-0.5 text-xs font-medium ${tone}`}
    >
      {text}
    </span>
  );
}
