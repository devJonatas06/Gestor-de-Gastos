import { useEffect, useState } from 'react';

/** Só vira true se `active` durar mais que `delay` ms (frontend-design.md D23). */
export function useDelayedFlag(active: boolean, delay = 300): boolean {
  const [shown, setShown] = useState(false);
  useEffect(() => {
    if (!active) {
      setShown(false);
      return;
    }
    const timer = setTimeout(() => setShown(true), delay);
    return () => clearTimeout(timer);
  }, [active, delay]);
  return active && shown;
}
