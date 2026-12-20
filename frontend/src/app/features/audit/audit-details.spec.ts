import { buildDetailsView, formatDetailValue } from './audit-details';

describe('buildDetailsView', () => {
  it('is empty for null, non-objects and empty objects', () => {
    for (const value of [null, undefined, 'x', 3, [], {}]) {
      expect(buildDetailsView(value)).toEqual({ kind: 'empty' });
    }
  });

  it('compares before and after and flags the changed fields', () => {
    const view = buildDetailsView({
      before: { name: 'A', price: 10, active: true },
      after: { name: 'A', price: 12, active: false },
    });
    expect(view.kind).toBe('diff');
    if (view.kind === 'diff') {
      expect(view.rows).toEqual([
        { field: 'name', before: 'A', after: 'A', changed: false },
        { field: 'price', before: '10', after: '12', changed: true },
        { field: 'active', before: 'Sí', after: 'No', changed: true },
      ]);
    }
  });

  it('includes fields present on only one side', () => {
    const view = buildDetailsView({ before: { a: 1 }, after: { a: 1, b: 2 } });
    expect(view.kind === 'diff' && view.rows.find((r) => r.field === 'b')).toMatchObject({
      before: '—',
      after: '2',
      changed: true,
    });
  });

  it('lists plain details as fields', () => {
    expect(buildDetailsView({ delta: -3, note: '' })).toEqual({
      kind: 'fields',
      rows: [
        { field: 'delta', value: '-3', changed: false },
        { field: 'note', value: '—', changed: false },
      ],
    });
  });
});

describe('formatDetailValue', () => {
  it('formats scalars and nested values', () => {
    expect(formatDetailValue(null)).toBe('—');
    expect(formatDetailValue(true)).toBe('Sí');
    expect(formatDetailValue({ a: 1 })).toBe('{"a":1}');
    expect(formatDetailValue(0)).toBe('0');
  });
});
