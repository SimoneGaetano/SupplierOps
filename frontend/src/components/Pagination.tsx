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
      className="flex flex-wrap items-center justify-between gap-3 pt-4 text-sm text-slate-600"
    >
      <span>
        Pagina {shownPage} di {totalPages} · {totalElements} elementi
      </span>
      <div className="flex gap-2">
        <button
          type="button"
          onClick={() => onChange(page - 1)}
          disabled={page <= 0}
          className="rounded-md border border-slate-300 bg-white px-3 py-1.5 font-medium text-slate-700 disabled:cursor-not-allowed disabled:opacity-50"
        >
          Precedente
        </button>
        <button
          type="button"
          onClick={() => onChange(page + 1)}
          disabled={page + 1 >= totalPages}
          className="rounded-md border border-slate-300 bg-white px-3 py-1.5 font-medium text-slate-700 disabled:cursor-not-allowed disabled:opacity-50"
        >
          Successiva
        </button>
      </div>
    </nav>
  );
}
