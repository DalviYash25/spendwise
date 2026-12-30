import { useCallback, useEffect, useState } from 'react';
import {
  Download,
  Eye,
  Pencil,
  Plus,
  RotateCcw,
  Trash2,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebounce } from '../hooks/useDebounce';
import { listTransactions, deleteTransaction } from '../services/transactionService';
import { listCategories } from '../services/categoryService';
import { exportTransactionsCsv, triggerCsvDownload } from '../services/reportService';
import { CategoryIcon } from '../components/ui/CategoryIcon';
import { StatusBadge } from '../components/ui/StatusBadge';
import { Pagination } from '../components/ui/Pagination';
import { Modal } from '../components/ui/Modal';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { LoadingSkeleton } from '../components/feedback/LoadingSkeleton';
import { EmptyState } from '../components/feedback/EmptyState';
import { ErrorState } from '../components/feedback/ErrorState';
import { TransactionModal } from '../components/forms/TransactionModal';
import { PAYMENT_METHOD_LABELS, PAYMENT_METHODS, SORT_OPTIONS, TRANSACTION_TYPES } from '../utils/constants';
import { formatDate, formatDateTime, formatMoney } from '../utils/format';
import { validateDateRange } from '../utils/validation';
import { extractApiError, isCanceledError } from '../utils/errorUtils';

const DEFAULT_FILTERS = {
  search: '',
  type: '',
  categoryId: '',
  paymentMethod: '',
  startDate: '',
  endDate: '',
  minAmount: '',
  maxAmount: '',
  sort: 'transactionDate,desc',
};

export function TransactionsPage() {
  const { currency } = useAuth();
  const toast = useToast();

  const [filters, setFilters] = useState(DEFAULT_FILTERS);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [data, setData] = useState(null);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refreshTick, setRefreshTick] = useState(0);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingTxn, setEditingTxn] = useState(null);
  const [viewingTxn, setViewingTxn] = useState(null);
  const [deletingTxn, setDeletingTxn] = useState(null);
  const [deleteBusy, setDeleteBusy] = useState(false);
  const [exporting, setExporting] = useState(false);

  const debouncedSearch = useDebounce(filters.search, 350);
  const dateRangeError = validateDateRange(filters.startDate, filters.endDate);

  const reload = useCallback(() => {
    setLoading(true);
    setError('');
    setRefreshTick((t) => t + 1);
  }, []);

  useEffect(() => {
    const onRefresh = () => reload();
    window.addEventListener('spendwise:data-refresh', onRefresh);
    return () => window.removeEventListener('spendwise:data-refresh', onRefresh);
  }, [reload]);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;
    listCategories({ includeArchived: true }, controller.signal)
      .then((res) => {
        if (active) setCategories(Array.isArray(res) ? res : []);
      })
      .catch((err) => {
        if (!active || isCanceledError(err)) return;
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [refreshTick]);

  useEffect(() => {
    if (dateRangeError) return undefined;

    const controller = new AbortController();
    let active = true;

    listTransactions(
      {
        page,
        size,
        sort: filters.sort,
        search: debouncedSearch.trim(),
        type: filters.type,
        categoryId: filters.categoryId,
        paymentMethod: filters.paymentMethod,
        startDate: filters.startDate,
        endDate: filters.endDate,
        minAmount: filters.minAmount.trim(),
        maxAmount: filters.maxAmount.trim(),
      },
      controller.signal
    )
      .then((res) => {
        if (!active) return;
        setData(res);
        setError('');
      })
      .catch((err) => {
        if (!active || isCanceledError(err)) return;
        setError(extractApiError(err, 'Could not load transactions.').message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [
    page,
    size,
    filters.sort,
    filters.type,
    filters.categoryId,
    filters.paymentMethod,
    filters.startDate,
    filters.endDate,
    filters.minAmount,
    filters.maxAmount,
    debouncedSearch,
    dateRangeError,
    refreshTick,
  ]);

  const updateFilter = (key, value) => {
    const nextFilters = { ...filters, [key]: value };
    setFilters(nextFilters);
    setPage(0);
    // Avoid stranding the page in a loading skeleton when the search input
    // hasn't debounced yet or when the resulting date range is invalid.
    if (key === 'search') {
      return;
    }
    const nextDateError = validateDateRange(nextFilters.startDate, nextFilters.endDate);
    if (nextDateError) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
  };

  const clearFilters = () => {
    setFilters(DEFAULT_FILTERS);
    setPage(0);
    setLoading(true);
    setError('');
  };

  const handleSaved = (_, isEdit) => {
    setModalOpen(false);
    setEditingTxn(null);
    toast.success(isEdit ? 'Transaction updated.' : 'Transaction added.');
    reload();
  };

  const handleConfirmDelete = async () => {
    if (!deletingTxn) return;
    setDeleteBusy(true);
    try {
      await deleteTransaction(deletingTxn.id);
      toast.success('Transaction deleted.');
      setDeletingTxn(null);
      reload();
    } catch (err) {
      toast.error(extractApiError(err, 'Could not delete transaction.').message);
    } finally {
      setDeleteBusy(false);
    }
  };

  const handleExportCsv = async () => {
    if (dateRangeError) {
      toast.error(dateRangeError);
      return;
    }
    setExporting(true);
    try {
      const { blob, filename } = await exportTransactionsCsv({
        search: debouncedSearch.trim(),
        type: filters.type,
        categoryId: filters.categoryId,
        paymentMethod: filters.paymentMethod,
        startDate: filters.startDate,
        endDate: filters.endDate,
        minAmount: filters.minAmount.trim(),
        maxAmount: filters.maxAmount.trim(),
      });
      triggerCsvDownload(blob, filename);
      toast.success('CSV export downloaded.');
    } catch (err) {
      toast.error(extractApiError(err, 'CSV export failed.').message);
    } finally {
      setExporting(false);
    }
  };

  const rows = Array.isArray(data?.content) ? data.content : [];
  const hasFilters = Object.entries(filters).some(
    ([k, v]) => (k === 'sort' ? v !== DEFAULT_FILTERS.sort : Boolean(v))
  );

  return (
    <>
      <div className="page-header">
        <div>
          <h1 className="page-heading">Transactions</h1>
          <p className="page-subtitle">
            Search, filter, manage, and export your income and expense entries.
          </p>
        </div>
        <div className="page-actions">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={handleExportCsv}
            disabled={exporting}
          >
            <Download size={16} aria-hidden="true" />
            <span>{exporting ? 'Exporting...' : 'Export CSV'}</span>
          </button>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => {
              setEditingTxn(null);
              setModalOpen(true);
            }}
          >
            <Plus size={16} aria-hidden="true" />
            <span>Add Transaction</span>
          </button>
        </div>
      </div>

      <section className="card" aria-label="Transaction filters">
        <div className="filter-bar">
          <div className="field">
            <label htmlFor="flt-search" className="field-label">Search</label>
            <input
              id="flt-search"
              type="search"
              className="field-control"
              value={filters.search}
              onChange={(e) => updateFilter('search', e.target.value)}
              placeholder="Title or description..."
            />
          </div>
          <div className="field">
            <label htmlFor="flt-type" className="field-label">Type</label>
            <select
              id="flt-type"
              className="field-control"
              value={filters.type}
              onChange={(e) => updateFilter('type', e.target.value)}
            >
              <option value="">All types</option>
              {TRANSACTION_TYPES.map((opt) => (
                <option key={opt.value} value={opt.value}>{opt.label}</option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="flt-cat" className="field-label">Category</label>
            <select
              id="flt-cat"
              className="field-control"
              value={filters.categoryId}
              onChange={(e) => updateFilter('categoryId', e.target.value)}
            >
              <option value="">All categories</option>
              {categories.map((cat) => (
                <option key={cat.id} value={cat.id}>
                  {cat.name}{cat.isArchived ? ' (Archived)' : ''}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="flt-method" className="field-label">Payment Method</label>
            <select
              id="flt-method"
              className="field-control"
              value={filters.paymentMethod}
              onChange={(e) => updateFilter('paymentMethod', e.target.value)}
            >
              <option value="">All methods</option>
              {PAYMENT_METHODS.map((pm) => (
                <option key={pm.value} value={pm.value}>{pm.label}</option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="flt-start" className="field-label">Start Date</label>
            <input
              id="flt-start"
              type="date"
              className="field-control"
              value={filters.startDate}
              onChange={(e) => updateFilter('startDate', e.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="flt-end" className="field-label">End Date</label>
            <input
              id="flt-end"
              type="date"
              className="field-control"
              value={filters.endDate}
              onChange={(e) => updateFilter('endDate', e.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="flt-min" className="field-label">Min Amount</label>
            <input
              id="flt-min"
              type="text"
              inputMode="decimal"
              className="field-control tabular-nums"
              value={filters.minAmount}
              onChange={(e) => updateFilter('minAmount', e.target.value)}
              placeholder="0.00"
            />
          </div>
          <div className="field">
            <label htmlFor="flt-max" className="field-label">Max Amount</label>
            <input
              id="flt-max"
              type="text"
              inputMode="decimal"
              className="field-control tabular-nums"
              value={filters.maxAmount}
              onChange={(e) => updateFilter('maxAmount', e.target.value)}
              placeholder="50000.00"
            />
          </div>
          <div className="field">
            <label htmlFor="flt-sort" className="field-label">Sort By</label>
            <select
              id="flt-sort"
              className="field-control"
              value={filters.sort}
              onChange={(e) => updateFilter('sort', e.target.value)}
            >
              {SORT_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>{opt.label}</option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="flt-size" className="field-label">Rows</label>
            <select
              id="flt-size"
              className="field-control"
              value={size}
              onChange={(e) => {
                setSize(Number(e.target.value));
                setPage(0);
                setLoading(true);
              }}
            >
              <option value={10}>10 / page</option>
              <option value={20}>20 / page</option>
              <option value={50}>50 / page</option>
            </select>
          </div>
        </div>

        {dateRangeError && (
          <p className="field-error" role="alert" style={{ marginTop: 'var(--space-3)' }}>
            {dateRangeError}
          </p>
        )}

        {hasFilters && (
          <div style={{ marginTop: 'var(--space-3)', display: 'flex', justifyContent: 'flex-end' }}>
            <button type="button" className="btn btn-ghost btn-sm" onClick={clearFilters}>
              <RotateCcw size={14} aria-hidden="true" />
              <span>Clear Filters</span>
            </button>
          </div>
        )}
      </section>

      <section className="card" aria-label="Transactions list">
        {loading ? (
          <LoadingSkeleton rows={6} height={46} />
        ) : error ? (
          <ErrorState message={error} onRetry={reload} />
        ) : rows.length === 0 ? (
          <EmptyState
            title={hasFilters ? 'No matching transactions' : 'No transactions recorded yet'}
            message={
              hasFilters
                ? 'Try adjusting or clearing your filters to see more results.'
                : 'Add your first income or expense transaction to start tracking.'
            }
            action={
              hasFilters ? (
                <button type="button" className="btn btn-secondary btn-sm" onClick={clearFilters}>
                  Clear Filters
                </button>
              ) : (
                <button type="button" className="btn btn-primary btn-sm" onClick={() => setModalOpen(true)}>
                  <Plus size={14} aria-hidden="true" />
                  <span>Add Transaction</span>
                </button>
              )
            }
          />
        ) : (
          <>
            <div className="table-wrap desktop-table-only">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Title</th>
                    <th>Category</th>
                    <th>Method</th>
                    <th>Type</th>
                    <th className="text-right">Amount</th>
                    <th className="text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((txn) => (
                    <tr key={txn.id}>
                      <td className="tabular-nums" style={{ whiteSpace: 'nowrap' }}>
                        {formatDate(txn.transactionDate)}
                      </td>
                      <td>
                        <div style={{ fontWeight: 600 }}>{txn.title}</div>
                        {txn.description && (
                          <div className="field-hint" style={{ maxWidth: 280, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                            {txn.description}
                          </div>
                        )}
                      </td>
                      <td>
                        <div className="txn-cell-cat">
                          <span
                            className="cat-dot"
                            style={{ backgroundColor: txn.categoryColorHex || '#64748B', width: 28, height: 28 }}
                          >
                            <CategoryIcon name={txn.categoryIcon} size={14} />
                          </span>
                          <span>{txn.categoryName}</span>
                        </div>
                      </td>
                      <td>{PAYMENT_METHOD_LABELS[txn.paymentMethod] || txn.paymentMethod}</td>
                      <td>
                        <StatusBadge variant={txn.type === 'INCOME' ? 'income' : 'expense'}>
                          {txn.type === 'INCOME' ? 'Income' : 'Expense'}
                        </StatusBadge>
                      </td>
                      <td className={`text-right tabular-nums ${txn.type === 'INCOME' ? 'text-income' : 'text-expense'}`}>
                        {txn.type === 'INCOME' ? '+' : '-'}
                        {formatMoney(txn.amount, currency)}
                      </td>
                      <td className="text-right">
                        <div style={{ display: 'inline-flex', gap: 4 }}>
                          <button
                            type="button"
                            className="btn btn-ghost btn-icon"
                            aria-label={`View ${txn.title}`}
                            onClick={() => setViewingTxn(txn)}
                          >
                            <Eye size={16} aria-hidden="true" />
                          </button>
                          <button
                            type="button"
                            className="btn btn-ghost btn-icon"
                            aria-label={`Edit ${txn.title}`}
                            onClick={() => {
                              setEditingTxn(txn);
                              setModalOpen(true);
                            }}
                          >
                            <Pencil size={16} aria-hidden="true" />
                          </button>
                          <button
                            type="button"
                            className="btn btn-ghost btn-icon"
                            aria-label={`Delete ${txn.title}`}
                            onClick={() => setDeletingTxn(txn)}
                          >
                            <Trash2 size={16} aria-hidden="true" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="mobile-txn-list">
              {rows.map((txn) => (
                <article key={txn.id} className="mobile-txn-card">
                  <div className="mobile-txn-top">
                    <div className="txn-cell-cat" style={{ minWidth: 0 }}>
                      <span
                        className="cat-dot"
                        style={{ backgroundColor: txn.categoryColorHex || '#64748B' }}
                      >
                        <CategoryIcon name={txn.categoryIcon} size={15} />
                      </span>
                      <div style={{ minWidth: 0 }}>
                        <div style={{ fontWeight: 600, overflowWrap: 'anywhere' }}>{txn.title}</div>
                        <div className="field-hint">
                          {txn.categoryName} · {formatDate(txn.transactionDate)}
                        </div>
                      </div>
                    </div>
                    <span className={`tabular-nums ${txn.type === 'INCOME' ? 'text-income' : 'text-expense'}`} style={{ flexShrink: 0 }}>
                      {txn.type === 'INCOME' ? '+' : '-'}
                      {formatMoney(txn.amount, currency)}
                    </span>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--space-2)', flexWrap: 'wrap' }}>
                    <StatusBadge variant={txn.type === 'INCOME' ? 'income' : 'expense'}>
                      {txn.type === 'INCOME' ? 'Income' : 'Expense'}
                    </StatusBadge>
                    <span className="badge badge--neutral">
                      {PAYMENT_METHOD_LABELS[txn.paymentMethod] || txn.paymentMethod}
                    </span>
                  </div>
                  <div className="mobile-txn-actions">
                    <button type="button" className="btn btn-ghost btn-sm" onClick={() => setViewingTxn(txn)}>
                      <Eye size={14} aria-hidden="true" />
                      <span>View</span>
                    </button>
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm"
                      onClick={() => {
                        setEditingTxn(txn);
                        setModalOpen(true);
                      }}
                    >
                      <Pencil size={14} aria-hidden="true" />
                      <span>Edit</span>
                    </button>
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm"
                      onClick={() => setDeletingTxn(txn)}
                    >
                      <Trash2 size={14} aria-hidden="true" />
                      <span>Delete</span>
                    </button>
                  </div>
                </article>
              ))}
            </div>

            <Pagination
              page={data.page}
              size={data.size}
              totalElements={data.totalElements}
              totalPages={data.totalPages}
              first={data.first}
              last={data.last}
              onPageChange={(nextPage) => {
                setLoading(true);
                setPage(nextPage);
              }}
            />
          </>
        )}
      </section>

      <TransactionModal
        open={modalOpen}
        onClose={() => {
          setModalOpen(false);
          setEditingTxn(null);
        }}
        initialValues={editingTxn}
        categories={categories}
        onSuccess={handleSaved}
      />

      <Modal
        open={Boolean(viewingTxn)}
        onClose={() => setViewingTxn(null)}
        title="Transaction Details"
        size="sm"
        footer={
          <button type="button" className="btn btn-secondary" onClick={() => setViewingTxn(null)}>
            Close
          </button>
        }
      >
        {viewingTxn && (
          <dl className="form-stack" style={{ margin: 0, fontSize: 'var(--text-sm)' }}>
            <div>
              <dt className="field-hint">Title</dt>
              <dd style={{ margin: 0, fontWeight: 600 }}>{viewingTxn.title}</dd>
            </div>
            <div className="form-row-2">
              <div>
                <dt className="field-hint">Type</dt>
                <dd style={{ margin: 0 }}>
                  <StatusBadge variant={viewingTxn.type === 'INCOME' ? 'income' : 'expense'}>
                    {viewingTxn.type === 'INCOME' ? 'Income' : 'Expense'}
                  </StatusBadge>
                </dd>
              </div>
              <div>
                <dt className="field-hint">Amount</dt>
                <dd style={{ margin: 0 }} className={`tabular-nums ${viewingTxn.type === 'INCOME' ? 'text-income' : 'text-expense'}`}>
                  {formatMoney(viewingTxn.amount, currency)}
                </dd>
              </div>
            </div>
            <div className="form-row-2">
              <div>
                <dt className="field-hint">Category</dt>
                <dd style={{ margin: 0 }}>{viewingTxn.categoryName}</dd>
              </div>
              <div>
                <dt className="field-hint">Payment Method</dt>
                <dd style={{ margin: 0 }}>
                  {PAYMENT_METHOD_LABELS[viewingTxn.paymentMethod] || viewingTxn.paymentMethod}
                </dd>
              </div>
            </div>
            <div className="form-row-2">
              <div>
                <dt className="field-hint">Transaction Date</dt>
                <dd style={{ margin: 0 }}>{formatDate(viewingTxn.transactionDate)}</dd>
              </div>
              <div>
                <dt className="field-hint">Last Updated</dt>
                <dd style={{ margin: 0 }}>{formatDateTime(viewingTxn.updatedAt)}</dd>
              </div>
            </div>
            <div>
              <dt className="field-hint">Description</dt>
              <dd style={{ margin: 0, whiteSpace: 'pre-wrap' }}>
                {viewingTxn.description || '—'}
              </dd>
            </div>
          </dl>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(deletingTxn)}
        title="Delete Transaction?"
        message={
          deletingTxn
            ? `Are you sure you want to permanently delete "${deletingTxn.title}" (${formatMoney(deletingTxn.amount, currency)})?`
            : ''
        }
        confirmLabel="Delete"
        danger
        loading={deleteBusy}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeletingTxn(null)}
      />
    </>
  );
}

export default TransactionsPage;
