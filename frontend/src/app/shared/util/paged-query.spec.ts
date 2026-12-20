import { createPagedQuery, toSortParam } from './paged-query';

describe('toSortParam', () => {
  it('builds field,direction and drops an empty direction', () => {
    expect(toSortParam({ active: 'price', direction: 'desc' })).toEqual(['price,desc']);
    expect(toSortParam({ active: 'price', direction: '' })).toBeUndefined();
    expect(toSortParam(null)).toBeUndefined();
  });
});

describe('createPagedQuery', () => {
  it('combines filters, paging and sorting into request params', () => {
    const query = createPagedQuery({ q: '' }, 10);
    query.setFilters({ q: 'lamp' });
    query.onPage({ pageIndex: 2, pageSize: 20, length: 100 });
    query.onSort({ active: 'name', direction: 'asc' });
    // Sorting restarts from the first page.
    expect(query.params()).toEqual({ q: 'lamp', page: 0, size: 20, sort: ['name,asc'] });
  });

  it('goes back to the first page when the filters change', () => {
    const query = createPagedQuery({ q: '' });
    query.onPage({ pageIndex: 3, pageSize: 10, length: 100 });
    query.setFilters({ q: 'x' });
    expect(query.page()).toBe(0);
  });

  it('clears the sort when the direction is removed', () => {
    const query = createPagedQuery({});
    query.onSort({ active: 'price', direction: 'desc' });
    query.onSort({ active: 'price', direction: '' });
    expect(query.params()).toEqual({ page: 0, size: 10 });
  });
});
