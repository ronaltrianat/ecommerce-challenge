import { EMPTY_PRODUCT_FILTERS, toSearchParams } from './product-query';

describe('toSearchParams', () => {
  it('sends only the filters that have a value', () => {
    expect(
      toSearchParams(
        { ...EMPTY_PRODUCT_FILTERS, q: '  lámpara ', minPrice: 0, active: false },
        { page: 1, size: 10 },
      ),
    ).toEqual({
      q: 'lámpara',
      minPrice: 0,
      active: false,
      page: 1,
      size: 10,
    });
  });

  it('ignores blank search text and adds sorting', () => {
    expect(
      toSearchParams(
        { ...EMPTY_PRODUCT_FILTERS, q: '   ', categoryId: 3 },
        { page: 0, size: 20, sort: ['price,asc'] },
      ),
    ).toEqual({
      categoryId: 3,
      page: 0,
      size: 20,
      sort: ['price,asc'],
    });
  });
});
