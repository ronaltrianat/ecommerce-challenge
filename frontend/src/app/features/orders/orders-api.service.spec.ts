import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import type { OrderView } from '../../api/generated/models';
import { OrdersApi, type PlacedOrder } from './orders-api.service';

const ORDER: OrderView = {
  id: 9,
  customerId: 7,
  status: 'PLACED',
  type: 'STANDARD',
  createdAt: '2026-12-20T10:00:00Z',
  promotionId: 1,
  frequentCustomer: false,
  subtotal: 100,
  discountTotal: 10,
  total: 90,
  items: [],
  discounts: [{ ruleCode: 'RANGE_BASE', percent: 10, amount: 10 }],
  version: 0,
};

describe('OrdersApi', () => {
  let api: OrdersApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(OrdersApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends the Idempotency-Key header and the basket', () => {
    api.place({ items: [{ productId: 1, quantity: 2 }] }, 'key-1').subscribe();
    const request = http.expectOne('/api/v1/orders');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.get('Idempotency-Key')).toBe('key-1');
    expect(request.request.body).toEqual({ items: [{ productId: 1, quantity: 2 }] });
    request.flush(ORDER, { status: 201, statusText: 'Created' });
  });

  it('treats 201 as a new order and 200 as a replay, both successful', () => {
    const results: PlacedOrder[] = [];
    api.place({ items: [] }, 'k').subscribe((r) => results.push(r));
    http.expectOne('/api/v1/orders').flush(ORDER, { status: 201, statusText: 'Created' });
    api.place({ items: [] }, 'k').subscribe((r) => results.push(r));
    http.expectOne('/api/v1/orders').flush(ORDER, { status: 200, statusText: 'OK' });
    expect(results.map((r) => r.replayed)).toEqual([false, true]);
    expect(results[1].order.id).toBe(9);
  });

  it('places random orders with the key and the requested item count', () => {
    api.placeRandom(4, 'key-2').subscribe();
    const request = http.expectOne('/api/v1/orders/random');
    expect(request.request.headers.get('Idempotency-Key')).toBe('key-2');
    expect(request.request.body).toEqual({ itemCount: 4 });
    request.flush(ORDER, { status: 201, statusText: 'Created' });
  });
});
