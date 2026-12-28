import { addMonths, currentMonth, formatDate, formatMonth, monthName, parseDate, today } from './dates';

describe('datas', () => {
  it('formata sem passar por fuso', () => {
    expect(formatDate('2026-12-28')).toBe('28/12/2026');
    expect(formatDate('2026-01-01')).toBe('01/01/2026');
  });

  it.each([
    ['28/12/2026', '2026-12-28'],
    ['5/1/2026', '2026-01-05'],
    ['29/02/2028', '2028-02-29'],
  ])('lê %s', (text, iso) => {
    expect(parseDate(text)).toBe(iso);
  });

  it.each(['', '29/02/2026', '31/04/2026', '00/01/2026', '10/13/2026', '2026-12-28', '1/1/26'])('recusa %j', (text) => {
    expect(parseDate(text)).toBeNull();
  });

  it('usa o dia local, mesmo à noite', () => {
    const night = new Date(2026, 11, 31, 23, 59);
    expect(today(night)).toBe('2026-12-31');
    expect(currentMonth(night)).toBe('2026-12');
  });
});

describe('meses', () => {
  it.each([
    ['2026-12', 1, '2027-01'],
    ['2026-01', -1, '2025-12'],
    ['2026-03', -15, '2024-12'],
    ['2026-06', 0, '2026-06'],
  ])('%s somado a %i vira %s', (month, delta, expected) => {
    expect(addMonths(month, delta)).toBe(expected);
  });

  it('escreve o mês em português', () => {
    expect(formatMonth('2026-12')).toBe('Dezembro 2026');
    expect(monthName('2026-03')).toBe('março');
  });
});
