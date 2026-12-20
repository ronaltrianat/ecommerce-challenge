const LOCALE = 'es-CO';

const MONEY = new Intl.NumberFormat(LOCALE, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const PERCENT = new Intl.NumberFormat(LOCALE, {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
});
const DATE_TIME = new Intl.DateTimeFormat(LOCALE, { dateStyle: 'medium', timeStyle: 'short' });
const DATE = new Intl.DateTimeFormat(LOCALE, { dateStyle: 'medium' });

/** Neutral currency format: "$ 1.234,56". The API does not specify a currency. */
export function formatMoney(value: number | null | undefined): string {
  return value == null ? '—' : `$ ${MONEY.format(value)}`;
}

/** 10 -> "10%", 7.5 -> "7,5%". The API sends percentages as 0..100. */
export function formatPercent(value: number | null | undefined): string {
  return value == null ? '—' : `${PERCENT.format(value)}%`;
}

export function formatDateTime(value: string | Date | null | undefined): string {
  const date = toDate(value);
  return date ? DATE_TIME.format(date) : '—';
}

export function formatDate(value: string | Date | null | undefined): string {
  const date = toDate(value);
  return date ? DATE.format(date) : '—';
}

function toDate(value: string | Date | null | undefined): Date | null {
  if (value == null) {
    return null;
  }
  const date = value instanceof Date ? value : new Date(value);
  return Number.isNaN(date.getTime()) ? null : date;
}
