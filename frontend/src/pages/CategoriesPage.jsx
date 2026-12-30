import { useCallback, useEffect, useState } from 'react';
import { Archive, ArchiveRestore, Pencil, Plus, Trash2 } from 'lucide-react';
import { useToast } from '../context/ToastContext';
import { archiveCategory, deleteCategory, listCategories } from '../services/categoryService';
import { CategoryIcon } from '../components/ui/CategoryIcon';
import { StatusBadge } from '../components/ui/StatusBadge';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { LoadingSkeleton } from '../components/feedback/LoadingSkeleton';
import { EmptyState } from '../components/feedback/EmptyState';
import { ErrorState } from '../components/feedback/ErrorState';
import { CategoryModal } from '../components/forms/CategoryModal';
import { extractApiError, isCanceledError } from '../utils/errorUtils';

export function CategoriesPage() {
  const toast = useToast();

  const [categories, setCategories] = useState([]);
  const [typeFilter, setTypeFilter] = useState('EXPENSE');
  const [includeArchived, setIncludeArchived] = useState(true);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refreshTick, setRefreshTick] = useState(0);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingCat, setEditingCat] = useState(null);
  const [deletingCat, setDeletingCat] = useState(null);
  const [busyId, setBusyId] = useState(null);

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
    listCategories({ includeArchived }, controller.signal)
      .then((res) => {
        if (active) {
          setCategories(Array.isArray(res) ? res : []);
          setError('');
        }
      })
      .catch((err) => {
        if (!active || isCanceledError(err)) return;
        setError(extractApiError(err, 'Could not load categories.').message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [includeArchived, refreshTick]);

  const handleSaved = (_, isEdit) => {
    setModalOpen(false);
    setEditingCat(null);
    toast.success(isEdit ? 'Category updated.' : 'Category created.');
    reload();
  };

  const handleToggleArchive = async (cat) => {
    setBusyId(cat.id);
    try {
      await archiveCategory(cat.id, !cat.isArchived);
      toast.success(cat.isArchived ? `"${cat.name}" restored.` : `"${cat.name}" archived.`);
      reload();
    } catch (err) {
      toast.error(extractApiError(err, 'Could not update category status.').message);
    } finally {
      setBusyId(null);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deletingCat) return;
    setBusyId(deletingCat.id);
    try {
      await deleteCategory(deletingCat.id);
      toast.success(`"${deletingCat.name}" deleted.`);
      setDeletingCat(null);
      reload();
    } catch (err) {
      toast.error(
        extractApiError(
          err,
          'This category cannot be deleted. Default or referenced categories can be archived instead.'
        ).message
      );
      setDeletingCat(null);
    } finally {
      setBusyId(null);
    }
  };

  const visible = categories.filter((cat) => cat.type === typeFilter);
  const expenseCount = categories.filter((c) => c.type === 'EXPENSE').length;
  const incomeCount = categories.filter((c) => c.type === 'INCOME').length;

  return (
    <>
      <div className="page-header">
        <div>
          <h1 className="page-heading">Categories</h1>
          <p className="page-subtitle">
            Organize custom and default categories. Default or referenced categories can be archived to protect historical records.
          </p>
        </div>
        <div className="page-actions">
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => {
              setEditingCat(null);
              setModalOpen(true);
            }}
          >
            <Plus size={16} aria-hidden="true" />
            <span>New Category</span>
          </button>
        </div>
      </div>

      <div className="card" style={{ padding: 'var(--space-3) var(--space-4)' }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 'var(--space-3)' }}>
          <div role="tablist" aria-label="Category type" style={{ display: 'flex', gap: 'var(--space-2)' }}>
            <button
              type="button"
              role="tab"
              aria-selected={typeFilter === 'EXPENSE'}
              className={`btn btn-sm ${typeFilter === 'EXPENSE' ? 'btn-primary' : 'btn-secondary'}`}
              onClick={() => setTypeFilter('EXPENSE')}
            >
              Expense ({expenseCount})
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={typeFilter === 'INCOME'}
              className={`btn btn-sm ${typeFilter === 'INCOME' ? 'btn-primary' : 'btn-secondary'}`}
              onClick={() => setTypeFilter('INCOME')}
            >
              Income ({incomeCount})
            </button>
          </div>
          <label style={{ display: 'inline-flex', alignItems: 'center', gap: 'var(--space-2)', fontSize: 'var(--text-sm)', cursor: 'pointer' }}>
            <input
              type="checkbox"
              checked={includeArchived}
              onChange={(e) => {
                setLoading(true);
                setIncludeArchived(e.target.checked);
              }}
            />
            <span>Show archived categories</span>
          </label>
        </div>
      </div>

      {loading ? (
        <LoadingSkeleton rows={4} height={74} />
      ) : error ? (
        <ErrorState message={error} onRetry={reload} />
      ) : visible.length === 0 ? (
        <EmptyState
          title={`No ${typeFilter.toLowerCase()} categories found`}
          message="Create a custom category to organize your transactions."
          action={
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => {
                setEditingCat(null);
                setModalOpen(true);
              }}
            >
              <Plus size={14} aria-hidden="true" />
              <span>Create Category</span>
            </button>
          }
        />
      ) : (
        <div className="category-grid">
          {visible.map((cat) => {
            const busy = busyId === cat.id;
            return (
              <article
                key={cat.id}
                className={`category-card ${cat.isArchived ? 'category-card--archived' : ''}`}
              >
                <div className="category-card-top">
                  <span
                    className="cat-dot"
                    style={{ backgroundColor: cat.colorHex || '#64748B', width: 40, height: 40 }}
                  >
                    <CategoryIcon name={cat.icon} size={18} />
                  </span>
                  <div style={{ minWidth: 0, flex: 1 }}>
                    <h2 style={{ fontSize: 'var(--text-base)', fontWeight: 700, overflowWrap: 'anywhere' }}>
                      {cat.name}
                    </h2>
                    <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginTop: 4 }}>
                      {cat.isDefault && <StatusBadge variant="info" icon={false}>Default</StatusBadge>}
                      {cat.isArchived ? (
                        <StatusBadge variant="neutral" icon={false}>Archived</StatusBadge>
                      ) : (
                        <StatusBadge variant={cat.type === 'INCOME' ? 'income' : 'expense'} icon={false}>
                          {cat.type === 'INCOME' ? 'Income' : 'Expense'}
                        </StatusBadge>
                      )}
                    </div>
                  </div>
                </div>
                <div className="category-card-actions">
                  <button
                    type="button"
                    className="btn btn-ghost btn-sm"
                    disabled={busy}
                    onClick={() => {
                      setEditingCat(cat);
                      setModalOpen(true);
                    }}
                  >
                    <Pencil size={14} aria-hidden="true" />
                    <span>Edit</span>
                  </button>
                  <button
                    type="button"
                    className="btn btn-ghost btn-sm"
                    disabled={busy}
                    onClick={() => handleToggleArchive(cat)}
                  >
                    {cat.isArchived ? (
                      <>
                        <ArchiveRestore size={14} aria-hidden="true" />
                        <span>Unarchive</span>
                      </>
                    ) : (
                      <>
                        <Archive size={14} aria-hidden="true" />
                        <span>Archive</span>
                      </>
                    )}
                  </button>
                  {!cat.isDefault && (
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm"
                      disabled={busy}
                      onClick={() => setDeletingCat(cat)}
                    >
                      <Trash2 size={14} aria-hidden="true" />
                      <span>Delete</span>
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      <CategoryModal
        open={modalOpen}
        onClose={() => {
          setModalOpen(false);
          setEditingCat(null);
        }}
        initialValues={editingCat}
        defaultType={typeFilter}
        onSuccess={handleSaved}
      />

      <ConfirmDialog
        open={Boolean(deletingCat)}
        title="Delete Category?"
        message={
          deletingCat
            ? `Delete "${deletingCat.name}"? If any transactions or budgets reference this category, deletion will be blocked and you can archive it instead.`
            : ''
        }
        confirmLabel="Delete"
        danger
        loading={Boolean(deletingCat && busyId === deletingCat.id)}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeletingCat(null)}
      />
    </>
  );
}

export default CategoriesPage;
