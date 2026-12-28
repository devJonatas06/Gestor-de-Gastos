/** Dinheiro é sempre centavos inteiros; o texto é convertido dígito a dígito, sem ponto flutuante. */

export type EntryType = 'EXPENSE' | 'INCOME';

const BRL = /^(\d{1,3}(?:\.\d{3})+|\d+)(?:,(\d{1,2}))?$/;
const MINUS = '−';

/** Lê "45", "45,9", "1.234,56" ou "1234,56"; devolve null se o texto não for um valor. */
export function parseBRL(text: string): number | null {
  const match = BRL.exec(text.trim().replace(/^R\$\s*/, ''));
  if (!match) {
    return null;
  }
  const reais = (match[1] ?? '').replaceAll('.', '');
  const cents = Number(reais + (match[2] ?? '').padEnd(2, '0'));
  return Number.isSafeInteger(cents) ? cents : null;
}

function digits(cents: number): string {
  const padded = String(Math.abs(cents)).padStart(3, '0');
  const reais = padded.slice(0, -2).replace(/\B(?=(\d{3})+$)/g, '.');
  return `${reais},${padded.slice(-2)}`;
}

/** Para colunas e campos: "1.234,56" ou "− 14,00". */
export function formatAmount(cents: number): string {
  return cents < 0 ? `${MINUS} ${digits(cents)}` : digits(cents);
}

/** Para textos corridos: "R$ 1.234,56". */
export function formatBRL(cents: number): string {
  return `${cents < 0 ? `${MINUS} ` : ''}R$ ${digits(cents)}`;
}

/** Valor de lançamento, sempre com sinal: "+ 5.000,00" ou "− 45,90". */
export function formatSigned(cents: number, type: EntryType): string {
  return `${type === 'INCOME' ? '+' : MINUS} ${digits(cents)}`;
}
