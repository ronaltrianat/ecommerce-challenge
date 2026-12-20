import { computed, signal, type Signal } from '@angular/core';
import type { PageEvent } from '@angular/material/paginator';
import type { Sort } from '@angular/material/sort';

/** Query parameters every paged endpoint accepts. */
export interface PageParams {
  page: number;
  size: number;
  sort?: string[];
}

export interface PagedQuery<F extends object> {
  readonly filters: Signal<F>;
  readonly page: Signal<number>;
  readonly size: Signal<number>;
  readonly sort: Signal<Sort | null>;
  /** Filters plus page/size/sort in the shape the generated client expects. */
  readonly params: Signal<F & PageParams>;
  /** Applies new filters and goes back to the first page. */
  setFilters(filters: F): void;
  onPage(event: PageEvent): void;
  onSort(sort: Sort): void;
}

/** `{active: 'price', direction: 'desc'}` -> `['price,desc']`; no direction means no sorting. */
export function toSortParam(sort: Sort | null): string[] | undefined {
  return sort && sort.direction ? [`${sort.active},${sort.direction}`] : undefined;
}

/** Signal-based pagination state shared by every table. */
export function createPagedQuery<F extends object>(initial: F, pageSize = 10): PagedQuery<F> {
  const filters = signal<F>(initial);
  const page = signal(0);
  const size = signal(pageSize);
  const sort = signal<Sort | null>(null);

  const params = computed<F & PageParams>(() => {
    const value: F & PageParams = { ...filters(), page: page(), size: size() };
    const sortParam = toSortParam(sort());
    if (sortParam) {
      value.sort = sortParam;
    }
    return value;
  });

  return {
    filters: filters.asReadonly(),
    page: page.asReadonly(),
    size: size.asReadonly(),
    sort: sort.asReadonly(),
    params,
    setFilters: (next) => {
      filters.set(next);
      page.set(0);
    },
    onPage: (event) => {
      page.set(event.pageIndex);
      size.set(event.pageSize);
    },
    onSort: (next) => {
      sort.set(next.direction ? next : null);
      page.set(0);
    },
  };
}
