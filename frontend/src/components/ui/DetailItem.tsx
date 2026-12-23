import { cx } from '../../lib/cx';

interface DetailItemProps {
  label: string;
  value: string;
  className?: string;
}

/** Voce di una scheda di dettaglio: etichetta piccola sopra, valore leggibile sotto. */
export function DetailItem({ label, value, className }: DetailItemProps) {
  return (
    <div className={cx('min-w-0', className)}>
      <dt className="text-xs tracking-wide text-text-muted uppercase">{label}</dt>
      <dd className="mt-0.5 break-words text-text">{value}</dd>
    </div>
  );
}
