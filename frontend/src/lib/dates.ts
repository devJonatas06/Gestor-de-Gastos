/** Datas trafegam como texto (YYYY-MM-DD e YYYY-MM). new Date(texto) leria UTC e mudaria o dia. */

const MONTHS = [
  'janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho',
  'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro',
];

const pad = (value: number, size = 2) => String(value).padStart(size, '0');

export function formatDate(iso: string): string {
  const [year, month, day] = iso.split('-');
  return `${day}/${month}/${year}`;
}

/** Lê "dd/mm/aaaa"; devolve null se a data não existir. */
export function parseDate(text: string): string | null {
  const match = /^(\d{1,2})\/(\d{1,2})\/(\d{4})$/.exec(text.trim());
  if (!match) {
    return null;
  }
  const [day, month, year] = [Number(match[1]), Number(match[2]), Number(match[3])];
  const date = new Date(Date.UTC(year, month - 1, day));
  const exists = date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
  return exists ? `${pad(year, 4)}-${pad(month)}-${pad(day)}` : null;
}

export function today(now = new Date()): string {
  return `${currentMonth(now)}-${pad(now.getDate())}`;
}

export function currentMonth(now = new Date()): string {
  return `${pad(now.getFullYear(), 4)}-${pad(now.getMonth() + 1)}`;
}

export function addMonths(yearMonth: string, delta: number): string {
  const total = Number(yearMonth.slice(0, 4)) * 12 + Number(yearMonth.slice(5, 7)) - 1 + delta;
  return `${pad(Math.floor(total / 12), 4)}-${pad((total % 12) + 1)}`;
}

/** "dezembro", para mensagens. */
export function monthName(yearMonth: string): string {
  return MONTHS[Number(yearMonth.slice(5, 7)) - 1] ?? '';
}

/** "Dezembro 2026", para o seletor de mês. */
export function formatMonth(yearMonth: string): string {
  const name = monthName(yearMonth);
  return `${name.charAt(0).toUpperCase()}${name.slice(1)} ${yearMonth.slice(0, 4)}`;
}
