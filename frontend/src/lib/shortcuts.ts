import { useEffect, useRef } from 'react';

export type Shortcuts = Record<string, () => void>;

/**
 * Atalhos globais (frontend-design.md §6). Chaves: a tecla ("n", "?") ou "Alt+ArrowLeft".
 * Teclas sem Alt não disparam em campos de texto, e nada dispara com um diálogo aberto.
 */
export function useShortcuts(shortcuts: Shortcuts): void {
  const latest = useRef(shortcuts);
  useEffect(() => {
    latest.current = shortcuts;
  });

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      const typing = event.target instanceof Element && event.target.closest('input, select, textarea');
      if (event.ctrlKey || event.metaKey || (typing && !event.altKey) || document.querySelector('dialog[open]')) {
        return;
      }
      const action = latest.current[event.altKey ? `Alt+${event.key}` : event.key.toLowerCase()];
      if (action) {
        event.preventDefault();
        action();
      }
    }
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);
}
