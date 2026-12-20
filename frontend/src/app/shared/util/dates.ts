/** Value of an `<input type="date">` (yyyy-MM-dd) to the start of that local day as an ISO instant. */
export function startOfDayIso(date: string | null | undefined): string | undefined {
  return date ? new Date(`${date}T00:00:00`).toISOString() : undefined;
}

/** Value of an `<input type="date">` to the start of the NEXT local day: an inclusive "until" bound. */
export function endOfDayIso(date: string | null | undefined): string | undefined {
  if (!date) {
    return undefined;
  }
  const next = new Date(`${date}T00:00:00`);
  next.setDate(next.getDate() + 1);
  return next.toISOString();
}

/** `<input type="datetime-local">` value (yyyy-MM-ddTHH:mm, local time) to an ISO instant. */
export function localDateTimeToIso(value: string): string {
  return new Date(value).toISOString();
}

/** ISO instant to the value format of `<input type="datetime-local">` in the local time zone. */
export function isoToLocalDateTime(iso: string): string {
  const date = new Date(iso);
  const pad = (n: number): string => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}
