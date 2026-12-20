import type { ListOrdersParams } from '../../api/generated/models';
import { endOfDayIso, startOfDayIso } from '../../shared/util/dates';
import type { PageParams } from '../../shared/util/paged-query';

/** Values of the order filter form (dates are `yyyy-MM-dd` strings from native date inputs). */
export interface OrderFilters {
  status: 'PLACED' | 'CANCELLED' | null;
  from: string;
  to: string;
  customerId: number | null;
}

export const EMPTY_ORDER_FILTERS: OrderFilters = {
  status: null,
  from: '',
  to: '',
  customerId: null,
};

/** Filter form + paging -> query parameters. `to` is inclusive: it becomes the start of the following day. */
export function toListOrdersParams(filters: OrderFilters, paging: PageParams): ListOrdersParams {
  const from = startOfDayIso(filters.from);
  const to = endOfDayIso(filters.to);
  return {
    ...(filters.status ? { status: filters.status } : {}),
    ...(from ? { from } : {}),
    ...(to ? { to } : {}),
    ...(filters.customerId !== null ? { customerId: filters.customerId } : {}),
    page: paging.page,
    size: paging.size,
    ...(paging.sort ? { sort: paging.sort } : {}),
  };
}
