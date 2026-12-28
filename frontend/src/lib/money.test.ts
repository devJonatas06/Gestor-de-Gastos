import { formatAmount, formatBRL, formatSigned, parseBRL } from './money';

describe('parseBRL', () => {
  it.each([
    ['45', 4500],
    ['45,9', 4590],
    ['45,90', 4590],
    ['1.234,56', 123456],
    ['1234,56', 123456],
    ['9.999.999,99', 999999999],
    ['0,01', 1],
    ['0', 0],
    [' R$ 1.234,56 ', 123456],
    // 0.29 * 100 e 1.005 * 100 erram em ponto flutuante
    ['0,29', 29],
    ['4,35', 435],
  ])('%s vira %i centavos', (text, cents) => {
    expect(parseBRL(text)).toBe(cents);
  });

  it.each(['', '   ', '-10', '−10', 'abc', '10,555', '12.50', '1.23', '1,2,3', '1.234.56', ',50', '10,', '1e3', '99999999999999999999'])(
    'recusa %j',
    (text) => {
      expect(parseBRL(text)).toBeNull();
    },
  );
});

describe('formatação', () => {
  it.each([
    [123456, '1.234,56'],
    [0, '0,00'],
    [5, '0,05'],
    [100000000, '1.000.000,00'],
    [-1400, '− 14,00'],
  ])('%i centavos vira %s', (cents, text) => {
    expect(formatAmount(cents)).toBe(text);
  });

  it('usa R$ em textos corridos', () => {
    expect(formatBRL(123456)).toBe('R$ 1.234,56');
    expect(formatBRL(-1400)).toBe('− R$ 14,00');
  });

  it('mostra o sinal conforme o tipo', () => {
    expect(formatSigned(500000, 'INCOME')).toBe('+ 5.000,00');
    expect(formatSigned(4590, 'EXPENSE')).toBe('− 45,90');
  });

  it('parse e format são inversos', () => {
    for (let cents = 0; cents < 20000; cents += 7) {
      expect(parseBRL(formatAmount(cents))).toBe(cents);
    }
  });
});
