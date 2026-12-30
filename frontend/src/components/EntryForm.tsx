import { useId, useRef, useState, type FormEvent } from 'react';
import { categoryOptions, type Category } from '../api/categories';
import type { ApiError } from '../api/client';
import { PAYMENT_METHODS, type Entry, type EntryInput, type EntryType, type PaymentMethod } from '../api/entries';
import { formatDate, parseDate } from '../lib/dates';
import { formatAmount, parseBRL } from '../lib/money';
import { AttachmentField, type AttachmentChange } from './AttachmentField';
import styles from './EntryForm.module.css';

const MAX_CENTS = 999_999_999;

/** Campos na ordem de foco de frontend-design.md §5.3; os erros aparecem nessa mesma ordem. */
type Field = 'amountCents' | 'description' | 'categoryId' | 'paymentMethod' | 'date' | 'note';

/** Códigos do backend que dizem respeito à categoria escolhida. */
const CATEGORY_CODES = new Set(['CATEGORY_TYPE_MISMATCH', 'ARCHIVED_CATEGORY', 'CATEGORY_NOT_FOUND']);

interface Props {
  /** Lançamento em edição; ausente em um novo. */
  entry?: Entry;
  categories: Category[];
  /** Data inicial de um novo lançamento (ISO), conforme D12. */
  defaultDate: string;
  saving?: boolean;
  /** Erro do último envio; os de campo aparecem junto ao campo. */
  serverError?: ApiError | null;
  attachmentError?: string | null;
  onSubmit(input: EntryInput, attachment: AttachmentChange): void;
  onCancel(): void;
  onDelete?(): void;
  onDownload?(): void;
}

interface Problem {
  field: Field | null;
  message: string;
}

export function EntryForm(props: Props) {
  const { entry, categories, defaultDate, saving = false, serverError, attachmentError } = props;
  const id = useId();
  const [type, setType] = useState<EntryType>(entry?.type ?? 'EXPENSE');
  const [amount, setAmount] = useState(entry ? formatAmount(entry.amountCents) : '');
  const [description, setDescription] = useState(entry?.description ?? '');
  const [categoryId, setCategoryId] = useState(entry ? String(entry.categoryId) : '');
  const [payment, setPayment] = useState<PaymentMethod | ''>(entry?.paymentMethod ?? '');
  const [date, setDate] = useState(formatDate(entry?.date ?? defaultDate));
  const [note, setNote] = useState(entry?.note ?? '');
  const [attachment, setAttachment] = useState<AttachmentChange>({ kind: 'keep' });
  const [problem, setProblem] = useState<Problem | null>(null);
  const [submitted, setSubmitted] = useState<ApiError | null | undefined>(serverError);
  const fields = useRef<Partial<Record<Field, HTMLElement | null>>>({});

  // Um erro novo do backend substitui o erro local; editar qualquer campo limpa os dois.
  if (serverError !== submitted) {
    setSubmitted(serverError);
    setProblem(serverError ? fromServer(serverError) : null);
  }

  const inSeries = Boolean(entry?.series);
  const options = categoryOptions(categories, type, entry?.categoryId);
  const editing = (setter: (value: string) => void) => (value: string) => {
    setter(value);
    setProblem(null);
  };

  function chooseType(next: EntryType) {
    if (next !== type) {
      setType(next);
      setCategoryId(''); // a categoria de um tipo não serve para o outro (FR-004)
      setProblem(null);
    }
  }

  function validate(): { input: EntryInput } | { problem: Problem } {
    const cents = parseBRL(amount);
    if (cents === null || cents <= 0) {
      return { problem: { field: 'amountCents', message: 'Valor deve ser maior que zero.' } };
    }
    if (cents > MAX_CENTS) {
      return { problem: { field: 'amountCents', message: 'Valor máximo: 9.999.999,99.' } };
    }
    if (!description.trim()) {
      return { problem: { field: 'description', message: 'Descrição obrigatória.' } };
    }
    if (!categoryId) {
      return { problem: { field: 'categoryId', message: 'Escolha uma categoria.' } };
    }
    if (!payment) {
      return { problem: { field: 'paymentMethod', message: 'Escolha a forma de pagamento.' } };
    }
    const iso = parseDate(date);
    if (!iso) {
      return { problem: { field: 'date', message: 'Use uma data válida, como 28/12/2026.' } };
    }
    return {
      input: {
        date: iso,
        amountCents: cents,
        type,
        description: description.trim(),
        categoryId: Number(categoryId),
        paymentMethod: payment,
        note: note.trim() ? note.trim() : null,
      },
    };
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    const result = validate();
    if ('problem' in result) {
      setProblem(result.problem);
      if (result.problem.field) {
        fields.current[result.problem.field]?.focus();
      }
      return;
    }
    props.onSubmit(result.input, attachment);
  }

  const register = (field: Field) => (element: HTMLElement | null) => {
    fields.current[field] = element;
  };
  const errorFor = (field: Field) =>
    problem?.field === field ? (
      <p id={`${id}-${field}-error`} className={styles.error} role="alert">
        {problem.message}
      </p>
    ) : null;
  const describedBy = (field: Field) => (problem?.field === field ? `${id}-${field}-error` : undefined);

  return (
    <form className={styles.form} onSubmit={submit} noValidate aria-labelledby={`${id}-title`}>
      <div className={styles.head}>
        <h2 id={`${id}-title`}>{entry ? 'Editar lançamento' : 'Novo lançamento'}</h2>
        <button type="button" className={styles.link} onClick={props.onCancel}>
          Fechar
        </button>
      </div>

      <div className={styles.segmented} role="group" aria-label="Tipo">
        {(['EXPENSE', 'INCOME'] as const).map((value) => (
          <button
            key={value}
            type="button"
            aria-pressed={type === value}
            disabled={inSeries}
            onClick={() => chooseType(value)}
          >
            {value === 'EXPENSE' ? 'Despesa' : 'Receita'}
          </button>
        ))}
      </div>

      <label htmlFor={`${id}-amount`}>Valor</label>
      <input
        id={`${id}-amount`}
        ref={register('amountCents')}
        className={styles.amount}
        inputMode="decimal"
        autoComplete="off"
        autoFocus
        value={amount}
        aria-invalid={problem?.field === 'amountCents'}
        aria-describedby={describedBy('amountCents')}
        onChange={(event) => editing(setAmount)(event.target.value)}
        onBlur={() => {
          const cents = parseBRL(amount);
          if (cents !== null) {
            setAmount(formatAmount(cents));
          }
        }}
      />
      {errorFor('amountCents')}

      <label htmlFor={`${id}-description`}>Descrição</label>
      <input
        id={`${id}-description`}
        ref={register('description')}
        maxLength={120}
        autoComplete="off"
        value={description}
        aria-invalid={problem?.field === 'description'}
        aria-describedby={describedBy('description')}
        onChange={(event) => editing(setDescription)(event.target.value)}
      />
      {errorFor('description')}

      <label htmlFor={`${id}-category`}>Categoria</label>
      <select
        id={`${id}-category`}
        ref={register('categoryId')}
        value={categoryId}
        aria-invalid={problem?.field === 'categoryId'}
        aria-describedby={describedBy('categoryId')}
        onChange={(event) => editing(setCategoryId)(event.target.value)}
      >
        <option value="">Escolha</option>
        {options.map((category) => (
          <option key={category.id} value={category.id}>
            {category.archived ? `${category.name} (arquivada)` : category.name}
          </option>
        ))}
      </select>
      {errorFor('categoryId')}

      <label htmlFor={`${id}-payment`}>Pagamento</label>
      <select
        id={`${id}-payment`}
        ref={register('paymentMethod')}
        value={payment}
        aria-invalid={problem?.field === 'paymentMethod'}
        aria-describedby={describedBy('paymentMethod')}
        onChange={(event) => editing((v) => setPayment(v as PaymentMethod | ''))(event.target.value)}
      >
        <option value="">Escolha</option>
        {PAYMENT_METHODS.map(([value, label]) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </select>
      {errorFor('paymentMethod')}

      <label htmlFor={`${id}-date`}>Data</label>
      <input
        id={`${id}-date`}
        ref={register('date')}
        placeholder="dd/mm/aaaa"
        autoComplete="off"
        value={date}
        aria-invalid={problem?.field === 'date'}
        aria-describedby={describedBy('date')}
        onChange={(event) => editing(setDate)(event.target.value)}
      />
      {errorFor('date')}

      <label htmlFor={`${id}-note`}>Observação</label>
      <textarea
        id={`${id}-note`}
        ref={register('note')}
        rows={2}
        maxLength={500}
        value={note}
        aria-invalid={problem?.field === 'note'}
        aria-describedby={describedBy('note')}
        onChange={(event) => editing(setNote)(event.target.value)}
      />
      {errorFor('note')}

      <AttachmentField
        current={entry?.attachment}
        change={attachment}
        onChange={setAttachment}
        error={attachmentError}
        onDownload={props.onDownload}
      />

      {problem && !problem.field && (
        <p className={styles.error} role="alert">
          {problem.message}
        </p>
      )}

      <div className={styles.actions}>
        <button type="submit" className="primary" disabled={saving}>
          Salvar
        </button>
        <button type="button" className={styles.link} onClick={props.onCancel}>
          Cancelar
        </button>
        {entry && props.onDelete && (
          <button type="button" className={styles.danger} onClick={props.onDelete}>
            Excluir
          </button>
        )}
      </div>
    </form>
  );
}

function fromServer(error: ApiError): Problem {
  const [field, message] = Object.entries(error.fieldErrors)[0] ?? [];
  if (field && message && isField(field)) {
    return { field, message };
  }
  if (CATEGORY_CODES.has(error.code)) {
    return { field: 'categoryId', message: error.message };
  }
  return { field: null, message: error.message };
}

function isField(name: string): name is Field {
  return ['amountCents', 'description', 'categoryId', 'paymentMethod', 'date', 'note'].includes(name);
}
