import { cx } from '../../lib/cx';

/** Barra o blocco di attesa: `animate-pulse` su un grigio tenue del tema. */
export function Skeleton({ className }: { className?: string }) {
  return (
    <div
      aria-hidden="true"
      className={cx('animate-pulse rounded-md bg-surface-muted', className)}
    />
  );
}

/**
 * Skeleton di un elenco o di una tabella: righe finte al posto dei dati.
 *
 * Il blocco è `aria-busy` e annuncia «Caricamento…» con `role="status"`: chi usa un lettore di
 * schermo sa che sta arrivando qualcosa, e non sente leggere barre grigie.
 */
export function TableSkeleton({ rows = 6 }: { rows?: number }) {
  return (
    <div role="status" aria-busy="true">
      <span className="sr-only">Caricamento…</span>
      <div
        aria-hidden="true"
        className="divide-y divide-border rounded-xl border border-border bg-surface"
      >
        {Array.from({ length: rows }).map((_, row) => (
          <div key={row} className="flex items-center gap-4 px-4 py-3.5">
            <Skeleton className="h-3.5 w-1/3" />
            <Skeleton className="hidden h-3 w-1/5 sm:block" />
            <Skeleton className="hidden h-3 w-1/6 lg:block" />
            <Skeleton className="ml-auto h-5 w-16 rounded-full" />
          </div>
        ))}
      </div>
    </div>
  );
}

/** Skeleton di una schermata di dettaglio: intestazione, scheda dati e una sezione. */
export function DetailSkeleton() {
  return (
    <div role="status" aria-busy="true" className="space-y-6">
      <span className="sr-only">Caricamento…</span>
      <div aria-hidden="true" className="space-y-3">
        <Skeleton className="h-3 w-24" />
        <Skeleton className="h-7 w-2/3 max-w-md" />
        <Skeleton className="h-3 w-1/2 max-w-sm" />
      </div>
      <div
        aria-hidden="true"
        className="grid gap-4 rounded-xl border border-border bg-surface p-5 sm:grid-cols-2"
      >
        {Array.from({ length: 6 }).map((_, index) => (
          <div key={index} className="space-y-2">
            <Skeleton className="h-2.5 w-20" />
            <Skeleton className="h-3.5 w-2/3" />
          </div>
        ))}
      </div>
      <div aria-hidden="true" className="space-y-3 rounded-xl border border-border bg-surface p-5">
        <Skeleton className="h-4 w-32" />
        <Skeleton className="h-3 w-full" />
        <Skeleton className="h-3 w-5/6" />
        <Skeleton className="h-3 w-4/6" />
      </div>
    </div>
  );
}
