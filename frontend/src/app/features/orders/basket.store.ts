import { computed, Injectable, signal } from '@angular/core';
import type { CreateOrderRequest } from '../../api/generated/models';
import { MAX_QUANTITY, MIN_QUANTITY } from '../../core/config/app.constants';
import { newUuid } from '../../shared/util/uuid';

export interface BasketLine {
  readonly productId: number;
  readonly sku: string;
  readonly name: string;
  readonly unitPrice: number;
  readonly quantity: number;
}

export interface BasketProduct {
  readonly id: number;
  readonly sku: string;
  readonly name: string;
  readonly price: number;
}

export function clampQuantity(quantity: number): number {
  const whole = Number.isFinite(quantity) ? Math.trunc(quantity) : MIN_QUANTITY;
  return Math.min(MAX_QUANTITY, Math.max(MIN_QUANTITY, whole));
}

export function toOrderRequest(lines: readonly BasketLine[]): CreateOrderRequest {
  return { items: lines.map(({ productId, quantity }) => ({ productId, quantity })) };
}

/**
 * The customer's basket plus the idempotency key of the order it will become.
 *
 * The key identifies one user intent: it is created the first time the basket is submitted and kept for
 * retries of that same submit (so a lost response never creates a second order). Any change to the basket is
 * a different intent and discards the key; placing the order discards it too.
 */
@Injectable({ providedIn: 'root' })
export class BasketStore {
  private readonly _lines = signal<readonly BasketLine[]>([]);
  private key: string | null = null;

  readonly lines = this._lines.asReadonly();
  readonly itemCount = computed(() =>
    this._lines().reduce((total, line) => total + line.quantity, 0),
  );
  readonly isEmpty = computed(() => this._lines().length === 0);
  readonly subtotal = computed(() =>
    this._lines().reduce((total, line) => total + line.unitPrice * line.quantity, 0),
  );

  add(product: BasketProduct, quantity = 1): void {
    this.update((lines) => {
      const existing = lines.find((line) => line.productId === product.id);
      if (existing) {
        return lines.map((line) =>
          line === existing ? { ...line, quantity: clampQuantity(line.quantity + quantity) } : line,
        );
      }
      return [
        ...lines,
        {
          productId: product.id,
          sku: product.sku,
          name: product.name,
          unitPrice: product.price,
          quantity: clampQuantity(quantity),
        },
      ];
    });
  }

  setQuantity(productId: number, quantity: number): void {
    this.update((lines) =>
      lines.map((line) =>
        line.productId === productId ? { ...line, quantity: clampQuantity(quantity) } : line,
      ),
    );
  }

  remove(productId: number): void {
    this.update((lines) => lines.filter((line) => line.productId !== productId));
  }

  /** Empties the basket after the order was placed. */
  complete(): void {
    this.update(() => []);
  }

  /** Idempotency key for submitting the current basket; stable until the basket changes. */
  idempotencyKey(): string {
    this.key ??= newUuid();
    return this.key;
  }

  private update(change: (lines: readonly BasketLine[]) => readonly BasketLine[]): void {
    this._lines.update(change);
    this.key = null;
  }
}
