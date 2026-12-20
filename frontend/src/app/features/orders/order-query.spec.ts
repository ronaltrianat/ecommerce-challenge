import { EMPTY_ORDER_FILTERS, toListOrdersParams } from './order-query';

describe('toListOrdersParams', () => {
  it('leaves unset filters out', () => {
    expect(toListOrdersParams(EMPTY_ORDER_FILTERS, { page: 0, size: 10 })).toEqual({
      page: 0,
      size: 10,
    });
  });

  it('maps filters, date bounds and sorting', () => {
    const params = toListOrdersParams(
      { status: 'CANCELLED', from: '2026-01-01', to: '2026-01-31', customerId: 4 },
      { page: 2, size: 20, sort: ['total,desc'] },
    );
    expect(params).toMatchObject({
      status: 'CANCELLED',
      customerId: 4,
      page: 2,
      size: 20,
      sort: ['total,desc'],
    });
    expect(params.from).toBe(new Date(2026, 0, 1).toISOString());
    // "to" is inclusive in the UI, exclusive in the API.
    expect(params.to).toBe(new Date(2026, 1, 1).toISOString());
  });
});
