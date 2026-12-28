import { formatMonth } from '../lib/dates';
import { useMonth } from './MonthContext';
import styles from './MonthPicker.module.css';

export function MonthPicker() {
  const { month, previous, next } = useMonth();
  return (
    <div className={styles.picker} role="group" aria-label="Mês">
      <button type="button" className={styles.arrow} aria-label="Mês anterior" onClick={previous}>
        ‹
      </button>
      <span className={styles.month} aria-live="polite">
        {formatMonth(month)}
      </span>
      <button type="button" className={styles.arrow} aria-label="Próximo mês" onClick={next}>
        ›
      </button>
    </div>
  );
}
