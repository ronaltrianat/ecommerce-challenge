import { TestBed } from '@angular/core/testing';
import { BasketStore, clampQuantity, toOrderRequest } from './basket.store';

const lamp = { id: 1, sku: 'LAMP-1', name: 'Lámpara', price: 25.5 };
const desk = { id: 2, sku: 'DESK-1', name: 'Escritorio', price: 100 };

describe('BasketStore', () => {
  let basket: BasketStore;
  beforeEach(() => {
    basket = TestBed.inject(BasketStore);
  });

  it('merges repeated products and computes totals', () => {
    basket.add(lamp, 2);
    basket.add(lamp, 1);
    basket.add(desk);
    expect(basket.lines().map((l) => [l.productId, l.quantity])).toEqual([
      [1, 3],
      [2, 1],
    ]);
    expect(basket.itemCount()).toBe(4);
    expect(basket.subtotal()).toBeCloseTo(176.5);
  });

  it('keeps quantities inside the 1..1000 limit of the API', () => {
    expect(clampQuantity(0)).toBe(1);
    expect(clampQuantity(5000)).toBe(1000);
    expect(clampQuantity(2.9)).toBe(2);
    expect(clampQuantity(Number.NaN)).toBe(1);
    basket.add(lamp, 999);
    basket.add(lamp, 10);
    expect(basket.lines()[0].quantity).toBe(1000);
  });

  it('builds the request body from the lines', () => {
    basket.add(lamp, 2);
    expect(toOrderRequest(basket.lines())).toEqual({ items: [{ productId: 1, quantity: 2 }] });
  });

  describe('idempotency key', () => {
    it('is stable while the basket does not change (a retry reuses it)', () => {
      basket.add(lamp);
      const first = basket.idempotencyKey();
      expect(basket.idempotencyKey()).toBe(first);
    });

    it('changes when the basket changes: that is a different intent', () => {
      basket.add(lamp);
      const first = basket.idempotencyKey();
      basket.setQuantity(1, 2);
      const second = basket.idempotencyKey();
      expect(second).not.toBe(first);
      basket.remove(1);
      basket.add(lamp);
      expect(basket.idempotencyKey()).not.toBe(second);
    });

    it('is renewed after the order is placed', () => {
      basket.add(lamp);
      const first = basket.idempotencyKey();
      basket.complete();
      expect(basket.isEmpty()).toBe(true);
      basket.add(lamp);
      expect(basket.idempotencyKey()).not.toBe(first);
    });
  });
});
