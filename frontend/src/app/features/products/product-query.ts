import type { SearchProductsParams } from '../../api/generated/models';
import type { PageParams } from '../../shared/util/paged-query';

/** Values of the search form. Null / empty means "no filter". */
export interface ProductFilters {
  q: string;
  categoryId: number | null;
  minPrice: number | null;
  maxPrice: number | null;
  /** Only meaningful for admins; customers always get active products. */
  active: boolean | null;
}

export const EMPTY_PRODUCT_FILTERS: ProductFilters = {
  q: '',
  categoryId: null,
  minPrice: null,
  maxPrice: null,
  active: null,
};

/** Search form + paging -> query string parameters; unset filters are left out. */
export function toSearchParams(filters: ProductFilters, paging: PageParams): SearchProductsParams {
  const q = filters.q.trim();
  return {
    ...(q ? { q } : {}),
    ...(filters.categoryId !== null ? { categoryId: filters.categoryId } : {}),
    ...(filters.minPrice !== null ? { minPrice: filters.minPrice } : {}),
    ...(filters.maxPrice !== null ? { maxPrice: filters.maxPrice } : {}),
    ...(filters.active !== null ? { active: filters.active } : {}),
    page: paging.page,
    size: paging.size,
    ...(paging.sort ? { sort: paging.sort } : {}),
  };
}
