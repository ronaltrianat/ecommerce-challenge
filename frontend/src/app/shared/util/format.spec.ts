import { formatDateTime, formatMoney, formatPercent } from './format';

describe('format', () => {
  it('formats money with es-CO separators and two decimals', () => {
    expect(formatMoney(1234.5)).toBe('$ 1.234,50');
    expect(formatMoney(0)).toBe('$ 0,00');
    expect(formatMoney(null)).toBe('—');
  });

  it('formats percentages without trailing zeros', () => {
    expect(formatPercent(10)).toBe('10%');
    expect(formatPercent(7.5)).toBe('7,5%');
    expect(formatPercent(undefined)).toBe('—');
  });

  it('formats dates and tolerates invalid input', () => {
    expect(formatDateTime('2026-12-20T15:30:00Z')).not.toBe('—');
    expect(formatDateTime('not a date')).toBe('—');
    expect(formatDateTime(null)).toBe('—');
  });
});
