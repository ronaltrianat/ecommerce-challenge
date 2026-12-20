import type { SearchUsersParams } from '../../api/generated/models';
import type { PageParams } from '../../shared/util/paged-query';

export interface UserFilters {
  q: string;
  role: 'ADMIN' | 'CUSTOMER' | null;
  status: 'ACTIVE' | 'DISABLED' | null;
}

export const EMPTY_USER_FILTERS: UserFilters = { q: '', role: null, status: null };

export function toSearchUsersParams(filters: UserFilters, paging: PageParams): SearchUsersParams {
  const q = filters.q.trim();
  return {
    ...(q ? { q } : {}),
    ...(filters.role ? { role: filters.role } : {}),
    ...(filters.status ? { status: filters.status } : {}),
    page: paging.page,
    size: paging.size,
    ...(paging.sort ? { sort: paging.sort } : {}),
  };
}
