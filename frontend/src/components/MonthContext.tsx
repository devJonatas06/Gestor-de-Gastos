import { createContext, useContext, useMemo, useState, type ReactNode } from 'react';
import { addMonths, currentMonth } from '../lib/dates';

interface MonthValue {
  /** Mês selecionado (YYYY-MM), o mesmo em todas as telas. */
  month: string;
  previous(): void;
  next(): void;
}

const MonthContext = createContext<MonthValue | null>(null);

export function MonthProvider({ children }: { children: ReactNode }) {
  const [month, setMonth] = useState(() => currentMonth());
  const value = useMemo<MonthValue>(
    () => ({
      month,
      previous: () => setMonth((m) => addMonths(m, -1)),
      next: () => setMonth((m) => addMonths(m, 1)),
    }),
    [month],
  );
  return <MonthContext value={value}>{children}</MonthContext>;
}

export function useMonth(): MonthValue {
  const value = useContext(MonthContext);
  if (!value) {
    throw new Error('useMonth fora do MonthProvider');
  }
  return value;
}
