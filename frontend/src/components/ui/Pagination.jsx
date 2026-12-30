import { ChevronLeft, ChevronRight } from 'lucide-react';

export function Pagination({ page, size, totalElements, totalPages, first, last, onPageChange }) {
  if (totalElements === 0) {
    return null;
  }
  const start = page * size + 1;
  const end = Math.min(totalElements, (page + 1) * size);

  return (
    <nav className="pagination" aria-label="Pagination">
      <span>
        Showing <strong>{start}–{end}</strong> of <strong>{totalElements}</strong>
      </span>
      <div className="pagination-controls">
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={first}
          onClick={() => onPageChange(page - 1)}
          aria-label="Previous page"
        >
          <ChevronLeft size={16} aria-hidden="true" />
          <span>Prev</span>
        </button>
        <span aria-current="page" className="tabular-nums">
          Page {page + 1} of {Math.max(1, totalPages)}
        </span>
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={last}
          onClick={() => onPageChange(page + 1)}
          aria-label="Next page"
        >
          <span>Next</span>
          <ChevronRight size={16} aria-hidden="true" />
        </button>
      </div>
    </nav>
  );
}

export default Pagination;
