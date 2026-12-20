import type { SearchAuditLogsParams } from '../../api/generated/models';
import { endOfDayIso, startOfDayIso } from '../../shared/util/dates';
import type { PageParams } from '../../shared/util/paged-query';

/** Values of the audit filter form (dates are `yyyy-MM-dd` strings from native date inputs). */
export interface AuditFilters {
  action: string;
  entityType: string;
  entityId: string;
  actorId: number | null;
  from: string;
  to: string;
}

export const EMPTY_AUDIT_FILTERS: AuditFilters = {
  action: '',
  entityType: '',
  entityId: '',
  actorId: null,
  from: '',
  to: '',
};

export function toAuditParams(
  filters: AuditFilters,
  paging: Pick<PageParams, 'page' | 'size'>,
): SearchAuditLogsParams {
  const entityId = filters.entityId.trim();
  const from = startOfDayIso(filters.from);
  const to = endOfDayIso(filters.to);
  return {
    ...(filters.action ? { action: filters.action } : {}),
    ...(filters.entityType ? { entityType: filters.entityType } : {}),
    ...(entityId ? { entityId } : {}),
    ...(filters.actorId !== null ? { actorId: filters.actorId } : {}),
    ...(from ? { from } : {}),
    ...(to ? { to } : {}),
    page: paging.page,
    size: paging.size,
  };
}
