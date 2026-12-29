import { cx } from '../../lib/cx';

/**
 * Documento PDF con la riga di scansione che scende lungo il foglio: è il caricamento della
 * vista di attesa di `/intake`. Il movimento è in `index.css` (`.pdf-scan-line`) e resta fermo
 * con `prefers-reduced-motion`.
 */
export function PdfScanLoader({ className }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.6}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      className={cx('text-[#e8895c]', className)}
    >
      <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
      <path d="M14 2v6h6" />
      <path d="M8 12h8M8 16h5" opacity="0.45" />
      <path className="pdf-scan-line" d="M2 6h20" strokeWidth={2} />
    </svg>
  );
}
