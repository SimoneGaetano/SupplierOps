import { Button } from './Button';
import { IconChevronLeft, IconChevronRight } from './icons';

interface PaginationProps {
  page: number;
  totalPages: number;
  totalElements: number;
  onChange: (page: number) => void;
}

/** Paginazione semplice: precedente, indicazione della pagina, successiva. */
export function Pagination({ page, totalPages, totalElements, onChange }: PaginationProps) {
  const shownPage = totalPages === 0 ? 0 : page + 1;

  return (
    <nav
      aria-label="Paginazione"
      className="flex flex-wrap items-center justify-between gap-3 text-sm text-text-muted"
    >
      <span>
        Pagina {shownPage} di {totalPages} · {totalElements} elementi
      </span>
      <div className="flex gap-2">
        <Button size="sm" onClick={() => onChange(page - 1)} disabled={page <= 0}>
          <IconChevronLeft className="size-4" />
          Precedente
        </Button>
        <Button size="sm" onClick={() => onChange(page + 1)} disabled={page + 1 >= totalPages}>
          Successiva
          <IconChevronRight className="size-4" />
        </Button>
      </div>
    </nav>
  );
}
