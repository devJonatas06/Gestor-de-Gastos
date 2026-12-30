import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useCategories } from '../api/categories';
import { ApiError } from '../api/client';
import {
  PAYMENT_METHODS,
  downloadAttachment,
  useCreateEntry,
  useDeleteEntry,
  useEntries,
  useRemoveAttachment,
  useUpdateEntry,
  useUploadAttachment,
  type Entry,
  type EntryInput,
} from '../api/entries';
import type { AttachmentChange } from '../components/AttachmentField';
import { ClipIcon } from '../components/ClipIcon';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { EntryForm } from '../components/EntryForm';
import { useMonth } from '../components/MonthContext';
import { currentMonth, formatDate, monthName, today } from '../lib/dates';
import { formatBRL, formatSigned } from '../lib/money';
import { useShortcuts } from '../lib/shortcuts';
import { useDelayedFlag } from '../lib/useDelayedFlag';
import styles from './EntriesPage.module.css';

type Panel = { mode: 'new' } | { mode: 'edit'; entry: Entry };

const PAYMENT_LABEL = new Map(PAYMENT_METHODS);

/** Qualquer falha vira ApiError, para a interface ter sempre um texto em pt-BR. */
function asApiError(error: unknown): ApiError | null {
  if (!error) {
    return null;
  }
  return error instanceof ApiError ? error : new ApiError(0, 'UNEXPECTED_ERROR', 'Erro inesperado.');
}

/** Lançamentos do mês (frontend-design.md §5.2), com o painel de §5.3 e a exclusão de §7.2. */
export function EntriesPage() {
  const { month } = useMonth();
  const location = useLocation();
  const navigate = useNavigate();
  const [filter, setFilter] = useState('');
  const categoryId = filter ? Number(filter) : undefined;
  const entries = useEntries(month, categoryId);
  const categories = useCategories();
  const create = useCreateEntry();
  const update = useUpdateEntry();
  const remove = useDeleteEntry();
  const upload = useUploadAttachment();
  const removeAttachment = useRemoveAttachment();

  const [panel, setPanel] = useState<Panel | null>(null);
  const [attachmentError, setAttachmentError] = useState<string | null>(null);
  const [confirming, setConfirming] = useState(false);
  const opener = useRef<HTMLElement | null>(null);
  const filterRef = useRef<HTMLSelectElement>(null);
  const loading = useDelayedFlag(entries.isPending);

  function open(next: Panel) {
    opener.current = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    create.reset();
    update.reset();
    setAttachmentError(null);
    setPanel(next);
  }

  function close() {
    setPanel(null);
    setConfirming(false);
    opener.current?.focus(); // o foco volta a quem abriu o painel (§6)
  }

  // "Novo lançamento" e a tecla N chegam pela navegação do Layout.
  const newEntryRequested = (location.state as { newEntry?: boolean } | null)?.newEntry === true;
  useEffect(() => {
    if (newEntryRequested) {
      open({ mode: 'new' });
      void navigate('.', { replace: true, state: null });
    }
    // Reage a cada pedido novo (location.key), não às funções recriadas a cada render.
  }, [location.key]);

  useShortcuts({ '/': () => filterRef.current?.focus() });

  async function save(input: EntryInput, attachment: AttachmentChange) {
    if (!panel) {
      return;
    }
    setAttachmentError(null);
    let saved: Entry;
    try {
      saved =
        panel.mode === 'new'
          ? await create.mutateAsync(input)
          : ((await update.mutateAsync({ id: panel.entry.id, input }))[0] ?? panel.entry);
    } catch {
      return; // o erro aparece no formulário (serverError)
    }
    try {
      if (attachment.kind === 'replace') {
        await upload.mutateAsync({ id: saved.id, file: attachment.file });
      } else if (attachment.kind === 'remove' && saved.attachment) {
        await removeAttachment.mutateAsync(saved.id);
      }
    } catch (error) {
      // O lançamento já foi salvo; o painel continua aberto nele, com o erro do anexo.
      setPanel({ mode: 'edit', entry: saved });
      setAttachmentError(asApiError(error)?.message ?? null);
      return;
    }
    close();
  }

  async function confirmDelete() {
    if (panel?.mode !== 'edit') {
      return;
    }
    try {
      await remove.mutateAsync(panel.entry.id);
      close();
    } catch {
      // A mensagem aparece no diálogo.
    }
  }

  function onPanelKeyDown(event: KeyboardEvent) {
    if (event.key === 'Escape' && !confirming) {
      event.stopPropagation();
      close();
    }
  }

  function onRowKeyDown(event: KeyboardEvent, entry: Entry) {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      open({ mode: 'edit', entry });
    }
  }

  const allCategories = categories.data ?? [];
  const active = allCategories.filter((c) => !c.archived);
  const archived = allCategories.filter((c) => c.archived);
  const filterName = allCategories.find((c) => c.id === categoryId)?.name;
  const list = entries.data ?? [];
  const editing = panel?.mode === 'edit' ? panel.entry : undefined;
  const saving = create.isPending || update.isPending || upload.isPending || removeAttachment.isPending;
  const serverError = asApiError(panel?.mode === 'new' ? create.error : update.error);

  return (
    <div className={styles.page}>
      <section className={styles.list} aria-label="Lançamentos">
        <div className={styles.toolbar}>
          <label htmlFor="entries-filter">Categoria</label>
          <select
            id="entries-filter"
            ref={filterRef}
            value={filter}
            onChange={(event) => setFilter(event.target.value)}
          >
            <option value="">Todas</option>
            <optgroup label="Ativas">
              {active.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </optgroup>
            {archived.length > 0 && (
              <optgroup label="Arquivadas">
                {archived.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </optgroup>
            )}
          </select>
          {entries.isSuccess && (
            <span className={styles.count}>
              {list.length} {list.length === 1 ? 'lançamento' : 'lançamentos'}
            </span>
          )}
        </div>

        {loading && <p className={styles.status}>Carregando…</p>}
        {entries.isError && (
          <p className={styles.status} role="alert">
            {asApiError(entries.error)?.message}
          </p>
        )}
        {entries.isSuccess && list.length === 0 && (
          <p className={styles.status}>
            {filterName
              ? `Nenhum lançamento de ${filterName} em ${monthName(month)}.`
              : `Nenhum lançamento em ${monthName(month)}.`}
          </p>
        )}
        {list.length > 0 && (
          <table className={styles.table}>
            <thead>
              <tr>
                <th scope="col">Data</th>
                <th scope="col">Descrição</th>
                <th scope="col">Categoria</th>
                <th scope="col">Pagamento</th>
                <th scope="col" className={styles.number}>
                  Valor
                </th>
              </tr>
            </thead>
            <tbody>
              {list.map((entry) => (
                <tr
                  key={entry.id}
                  tabIndex={0}
                  aria-selected={editing?.id === entry.id}
                  className={styles.row}
                  onClick={() => open({ mode: 'edit', entry })}
                  onKeyDown={(event) => onRowKeyDown(event, entry)}
                >
                  <td>{formatDate(entry.date).slice(0, 5)}</td>
                  <td>
                    {entry.description}
                    <Markers entry={entry} />
                  </td>
                  <td>
                    {entry.categoryName}
                    {entry.categoryArchived && <span className={styles.marker}>arquivada</span>}
                  </td>
                  <td>{PAYMENT_LABEL.get(entry.paymentMethod)}</td>
                  <td className={`${styles.number} ${entry.type === 'INCOME' ? styles.income : styles.expense}`}>
                    {formatSigned(entry.amountCents, entry.type)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      {panel && (
        <aside className={styles.panel} aria-label="Painel de lançamento" onKeyDown={onPanelKeyDown}>
          <EntryForm
            key={editing ? editing.id : 'new'}
            entry={editing}
            categories={allCategories}
            defaultDate={month === currentMonth() ? today() : `${month}-01`}
            saving={saving}
            serverError={serverError}
            attachmentError={attachmentError}
            onSubmit={(input, attachment) => void save(input, attachment)}
            onCancel={close}
            onDelete={() => {
              remove.reset();
              setConfirming(true);
            }}
            onDownload={
              editing
                ? () =>
                    void downloadAttachment(editing).catch((error: unknown) =>
                      setAttachmentError(asApiError(error)?.message ?? null),
                    )
                : undefined
            }
          />
        </aside>
      )}

      {confirming && editing && (
        <ConfirmDialog
          title="Excluir lançamento"
          message={`Excluir "${editing.description}" (${formatBRL(editing.amountCents)})? Esta ação não pode ser desfeita.`}
          confirmLabel="Excluir"
          danger
          busy={remove.isPending}
          error={asApiError(remove.error)?.message}
          onConfirm={() => void confirmDelete()}
          onClose={() => setConfirming(false)}
        />
      )}
    </div>
  );
}

/** `3/10`, ↻ e o clipe logo após a descrição (§5.2). */
function Markers({ entry }: { entry: Entry }) {
  const series = entry.series;
  return (
    <>
      {series?.kind === 'INSTALLMENT' && (
        <span className={styles.marker}>
          {series.installmentNumber}/{series.totalInstallments}
        </span>
      )}
      {series?.kind === 'RECURRING' && (
        <span className={styles.marker} role="img" aria-label="recorrente">
          ↻
        </span>
      )}
      {entry.attachment && (
        <span className={styles.marker}>
          <ClipIcon label={entry.attachment.missing ? 'anexo ausente' : 'com anexo'} />
        </span>
      )}
    </>
  );
}
