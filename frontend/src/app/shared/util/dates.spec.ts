import { endOfDayIso, isoToLocalDateTime, localDateTimeToIso, startOfDayIso } from './dates';

describe('dates', () => {
  it('turns a date input into the start of that local day', () => {
    expect(startOfDayIso('2026-03-05')).toBe(new Date(2026, 2, 5, 0, 0, 0).toISOString());
    expect(startOfDayIso('')).toBeUndefined();
  });

  it('turns an inclusive end date into the start of the next local day', () => {
    expect(endOfDayIso('2026-03-31')).toBe(new Date(2026, 3, 1, 0, 0, 0).toISOString());
    expect(endOfDayIso(undefined)).toBeUndefined();
  });

  it('round-trips datetime-local values', () => {
    const local = '2026-12-20T09:05';
    expect(isoToLocalDateTime(localDateTimeToIso(local))).toBe(local);
  });
});
