import { describePromotion } from './promotion-text';

const terms = {
  id: 1,
  startsAt: '2026-12-01T00:00:00Z',
  endsAt: '2026-12-31T23:59:00Z',
  basePct: 10,
  randomPct: 50,
  frequentBonusPct: 5,
  frequentMinOrders: 3,
  frequentWindowDays: 90,
};

describe('describePromotion', () => {
  it('says there is no promotion', () => {
    expect(describePromotion(null)).toBe('Sin promoción vigente');
    expect(describePromotion(undefined)).toBe('Sin promoción vigente');
  });

  it('lists base, random and frequent customer terms with the end date', () => {
    const text = describePromotion(terms);
    expect(text).toMatch(
      /^Promoción vigente: 10% \(50% en pedido aleatorio, \+5% clientes frecuentes\) hasta /,
    );
    expect(text.length).toBeGreaterThan(70);
  });

  it('omits the bonus when there is none', () => {
    expect(describePromotion({ ...terms, frequentBonusPct: 0 })).not.toContain('frecuentes');
  });
});
