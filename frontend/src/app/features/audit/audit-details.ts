/** One row of the readable version of an audit entry's `details`. */
export interface DetailRow {
  readonly field: string;
  readonly before?: string;
  readonly after?: string;
  readonly value?: string;
  readonly changed: boolean;
}

export type DetailsView =
  | { readonly kind: 'empty' }
  | { readonly kind: 'diff'; readonly rows: readonly DetailRow[] }
  | { readonly kind: 'fields'; readonly rows: readonly DetailRow[] };

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

/** Text for any JSON value: null -> "—", booleans in Spanish, nested structures as compact JSON. */
export function formatDetailValue(value: unknown): string {
  if (value === null || value === undefined || value === '') return '—';
  if (typeof value === 'boolean') return value ? 'Sí' : 'No';
  if (typeof value === 'object') return JSON.stringify(value);
  return String(value);
}

/**
 * Interprets `details`: `{before, after}` becomes a field-by-field comparison (changed fields flagged),
 * any other object becomes a list of fields, and nothing/empty becomes "empty".
 */
export function buildDetailsView(details: unknown): DetailsView {
  if (!isRecord(details) || Object.keys(details).length === 0) {
    return { kind: 'empty' };
  }
  const { before, after } = details;
  if (isRecord(before) && isRecord(after)) {
    const fields = [...new Set([...Object.keys(before), ...Object.keys(after)])];
    const rows = fields.map((field) => ({
      field,
      before: formatDetailValue(before[field]),
      after: formatDetailValue(after[field]),
      changed: JSON.stringify(before[field]) !== JSON.stringify(after[field]),
    }));
    return { kind: 'diff', rows };
  }
  return {
    kind: 'fields',
    rows: Object.entries(details).map(([field, value]) => ({
      field,
      value: formatDetailValue(value),
      changed: false,
    })),
  };
}
