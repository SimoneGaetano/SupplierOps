/** Indicatore di caricamento a tutta pagina, usato mentre si ricostruisce la sessione. */
export function FullPageLoading() {
  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-50 text-slate-600">
      <p role="status">Caricamento…</p>
    </div>
  );
}
