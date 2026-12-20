/** Application-wide constants. */
export const TOKEN_STORAGE_KEY = 'ecommerce.access-token';

/** Page sizes offered by every table paginator (the API caps `size` at 100). */
export const PAGE_SIZE_OPTIONS: readonly number[] = [10, 20, 50];

/** Debounce for search inputs and the live quote, in milliseconds. */
export const SEARCH_DEBOUNCE_MS = 300;

/** Products the "pedido aleatorio" can contain (server limit: 1..5). */
export const RANDOM_ORDER_MIN_ITEMS = 1;
export const RANDOM_ORDER_MAX_ITEMS = 5;

/** Per-line quantity limits of an order line (server limit: 1..1000). */
export const MIN_QUANTITY = 1;
export const MAX_QUANTITY = 1000;
