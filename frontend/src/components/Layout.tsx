import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useShortcuts } from '../lib/shortcuts';
import { useMonth } from './MonthContext';
import { MonthPicker } from './MonthPicker';
import { ShortcutsHelp } from './ShortcutsHelp';
import styles from './Layout.module.css';

const SCREENS: [path: string, label: string][] = [
  ['/', 'Resumo'],
  ['/lancamentos', 'Lançamentos'],
  ['/orcamento', 'Orçamento'],
  ['/categorias', 'Categorias'],
  ['/recorrencias', 'Recorrências'],
];

export function Layout() {
  const { previous, next } = useMonth();
  const navigate = useNavigate();
  const [helpOpen, setHelpOpen] = useState(false);

  // A tela de lançamentos (US1) lê este estado para abrir o painel de novo lançamento.
  const newEntry = () => void navigate('/lancamentos', { state: { newEntry: true } });

  useShortcuts({
    n: newEntry,
    '?': () => setHelpOpen(true),
    'Alt+ArrowLeft': previous,
    'Alt+ArrowRight': next,
  });

  return (
    <div className={styles.window}>
      <nav className={styles.sidebar} aria-label="Telas">
        <p className={styles.brand}>Gastos</p>
        {SCREENS.map(([path, label]) => (
          <NavLink key={path} to={path} end className={styles.link}>
            {label}
          </NavLink>
        ))}
      </nav>
      <header className={styles.header}>
        <MonthPicker />
        <button type="button" className="primary" onClick={newEntry}>
          Novo lançamento
        </button>
      </header>
      <main className={styles.content}>
        <Outlet />
      </main>
      <footer className={styles.hints}>N novo · Esc fechar · Alt+←/→ mês · ? ajuda</footer>
      {helpOpen && <ShortcutsHelp onClose={() => setHelpOpen(false)} />}
    </div>
  );
}
