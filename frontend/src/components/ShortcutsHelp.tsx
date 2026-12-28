import { useEffect, useRef } from 'react';
import styles from './ShortcutsHelp.module.css';

const SHORTCUTS: [keys: string, action: string, where: string][] = [
  ['N', 'Novo lançamento', 'Qualquer tela'],
  ['Esc', 'Fechar painel, diálogo ou edição', 'Qualquer tela'],
  ['Enter', 'Salvar', 'Dentro de campos'],
  ['Alt+←', 'Mês anterior', 'Qualquer tela'],
  ['Alt+→', 'Próximo mês', 'Qualquer tela'],
  ['/', 'Filtrar por categoria', 'Lançamentos'],
  ['?', 'Mostrar esta ajuda', 'Qualquer tela'],
];

/** O <dialog> modal já prende o foco, fecha com Esc e devolve o foco a quem o abriu. */
export function ShortcutsHelp({ onClose }: { onClose(): void }) {
  const dialog = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const element = dialog.current;
    element?.showModal();
    return () => element?.close();
  }, []);

  // O evento chega depois do close(): no StrictMode, o diálogo já foi reaberto e deve continuar assim.
  const handleClose = () => {
    if (!dialog.current?.open) {
      onClose();
    }
  };

  return (
    <dialog ref={dialog} className={styles.dialog} aria-labelledby="shortcuts-title" onClose={handleClose}>
      <h1 id="shortcuts-title">Atalhos</h1>
      <table className={styles.table}>
        <thead>
          <tr>
            <th scope="col">Tecla</th>
            <th scope="col">Ação</th>
            <th scope="col">Onde</th>
          </tr>
        </thead>
        <tbody>
          {SHORTCUTS.map(([keys, action, where]) => (
            <tr key={keys}>
              <td>
                <kbd>{keys}</kbd>
              </td>
              <td>{action}</td>
              <td>{where}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <button type="button" onClick={() => dialog.current?.close()}>
        Fechar
      </button>
    </dialog>
  );
}
