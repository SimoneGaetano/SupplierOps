import { ApiError } from '../api/client';

/**
 * Mostra un errore dell'API nel formato `ProblemDetail`: messaggio leggibile e codice stabile.
 *
 * Senza questo componente un errore diventerebbe testo generico o una pagina bianca: il codice
 * (`invalid_credentials`, `not_found`, ...) è ciò che dice al client che cosa è successo.
 */
export function ProblemAlert({ error }: { error: unknown }) {
  const apiError = error instanceof ApiError ? error : null;
  const detail = apiError?.detail ?? 'Si è verificato un errore imprevisto.';

  return (
    <div
      role="alert"
      className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-900"
    >
      <p className="font-medium">{detail}</p>
      {apiError?.code && (
        <p className="mt-1 text-red-700">
          Codice: <code className="rounded bg-red-100 px-1 py-0.5">{apiError.code}</code>
        </p>
      )}
      {apiError?.errors && apiError.errors.length > 0 && (
        <ul className="mt-2 list-disc pl-5">
          {apiError.errors.map((fieldError) => (
            <li key={`${fieldError.field}-${fieldError.message}`}>
              <span className="font-medium">{fieldError.field}</span>: {fieldError.message}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
