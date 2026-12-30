import { useEffect, useRef } from 'react';
import styles from './ConfirmDialog.module.css';

interface Props {
  title: string;
  message: string;
  confirmLabel: string;
  /** Pinta o botão de confirmar com a cor de despesa (ação destrutiva). */
  danger?: boolean;
  busy?: boolean;
  error?: string | null;
  onConfirm(): void;
  onClose(): void;
}

/**
 * Confirmação curta (frontend-design.md §7). O <dialog> modal prende o foco e fecha com Esc;
 * o foco inicial fica em Cancelar para Enter não confirmar por engano.
 */
export function ConfirmDialog({ title, message, confirmLabel, danger, busy, error, onConfirm, onClose }: Props) {
  const dialog = useRef<HTMLDialogElement>(null);
  const cancel = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    const element = dialog.current;
    element?.showModal();
    cancel.current?.focus();
    return () => element?.close();
  }, []);

  // O evento chega depois do close(): no StrictMode, o diálogo já foi reaberto e deve continuar assim.
  const handleClose = () => {
    if (!dialog.current?.open) {
      onClose();
    }
  };

  return (
    <dialog ref={dialog} className={styles.dialog} aria-labelledby="confirm-title" onClose={handleClose}>
      <h1 id="confirm-title">{title}</h1>
      <p className={styles.message}>{message}</p>
      {error && (
        <p className={styles.error} role="alert">
          {error}
        </p>
      )}
      <div className={styles.actions}>
        <button type="button" className={danger ? styles.danger : 'primary'} disabled={busy} onClick={onConfirm}>
          {confirmLabel}
        </button>
        <button ref={cancel} type="button" onClick={() => dialog.current?.close()}>
          Cancelar
        </button>
      </div>
    </dialog>
  );
}
