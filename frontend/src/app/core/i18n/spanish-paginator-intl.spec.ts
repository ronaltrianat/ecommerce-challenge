import { spanishRangeLabel } from './spanish-paginator-intl';

describe('spanishRangeLabel', () => {
  it('describes the visible range', () => {
    expect(spanishRangeLabel(0, 10, 42)).toBe('1 – 10 de 42');
    expect(spanishRangeLabel(4, 10, 42)).toBe('41 – 42 de 42');
  });

  it('handles an empty list', () => {
    expect(spanishRangeLabel(0, 10, 0)).toBe('0 de 0');
  });
});
