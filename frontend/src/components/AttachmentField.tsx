import { useId, useRef, useState } from 'react';
import { ClipIcon } from './ClipIcon';
import styles from './AttachmentField.module.css';

export const MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024;
const ACCEPTED = /\.(pdf|jpe?g|png)$/i;

/** O que fazer com o anexo ao salvar: manter, trocar por um arquivo novo ou remover. */
export type AttachmentChange = { kind: 'keep' } | { kind: 'replace'; file: File } | { kind: 'remove' };

interface Props {
  /** Anexo já salvo no lançamento, se houver. */
  current?: { name?: string; missing?: boolean } | null;
  change: AttachmentChange;
  onChange(change: AttachmentChange): void;
  /** Erro devolvido pelo backend ao enviar o arquivo. */
  error?: string | null;
  onDownload?(): void;
}

/**
 * Anexo opcional (FR-029, FR-030). Tipo e tamanho são conferidos aqui para avisar cedo; o backend
 * confere de novo pelo conteúdo do arquivo.
 */
export function AttachmentField({ current, change, onChange, error, onDownload }: Props) {
  const input = useRef<HTMLInputElement>(null);
  const hintId = useId();
  const [localError, setLocalError] = useState<string | null>(null);

  function pick(file: File | undefined) {
    if (input.current) {
      input.current.value = '';
    }
    if (!file) {
      return;
    }
    if (!ACCEPTED.test(file.name)) {
      setLocalError('Use um arquivo PDF, JPG ou PNG.');
    } else if (file.size > MAX_ATTACHMENT_BYTES) {
      setLocalError('O arquivo passa de 10 MB.');
    } else {
      setLocalError(null);
      onChange({ kind: 'replace', file });
    }
  }

  const shown = change.kind === 'replace' ? { name: change.file.name, missing: false } : current;
  const visible = change.kind !== 'remove' && shown?.name;
  const message = localError ?? error;

  return (
    <div className={styles.field}>
      {visible ? (
        <div className={styles.current}>
          <ClipIcon />
          <span className={styles.name}>{shown.name}</span>
          {change.kind === 'keep' && !shown.missing && onDownload && (
            <button type="button" className={styles.link} onClick={onDownload}>
              Baixar
            </button>
          )}
          <button
            type="button"
            className={styles.link}
            onClick={() => onChange(change.kind === 'replace' ? { kind: 'keep' } : { kind: 'remove' })}
          >
            {change.kind === 'replace' && current?.name ? 'Desfazer' : 'Remover'}
          </button>
        </div>
      ) : (
        <button
          type="button"
          className={styles.link}
          aria-describedby={hintId}
          onClick={() => input.current?.click()}
        >
          + anexar arquivo
        </button>
      )}
      {visible && change.kind === 'keep' && shown.missing && (
        <p className={styles.error}>Arquivo não encontrado na pasta de dados.</p>
      )}
      <p id={hintId} className={styles.hint}>
        PDF, JPG ou PNG, até 10 MB
      </p>
      {message && (
        <p className={styles.error} role="alert">
          {message}
        </p>
      )}
      <input
        ref={input}
        className={styles.input}
        type="file"
        accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
        aria-label="Arquivo anexo"
        onChange={(event) => pick(event.target.files?.[0])}
      />
    </div>
  );
}
