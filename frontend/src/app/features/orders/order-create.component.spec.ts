import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { buttonByText, host } from '../../../testing/dom';
import { NotificationService } from '../../core/notifications/notification.service';
import { BasketStore } from './basket.store';
import { OrderCreateComponent } from './order-create.component';

const QUOTE = {
  items: [],
  pricing: {
    subtotal: 50,
    discountTotal: 5,
    total: 45,
    effectivePercent: 10,
    promotionId: 1,
    frequentCustomer: false,
    discounts: [],
  },
};
const ORDER = {
  id: 21,
  customerId: 7,
  status: 'PLACED',
  type: 'STANDARD',
  items: [],
  discounts: [],
};

describe('OrderCreateComponent', () => {
  function setup() {
    const notifier = { success: vi.fn(), error: vi.fn(), info: vi.fn() };
    TestBed.configureTestingModule({
      imports: [OrderCreateComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: NotificationService, useValue: notifier },
      ],
    });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const basket = TestBed.inject(BasketStore);
    basket.complete();
    basket.add({ id: 1, sku: 'LAMP-1', name: 'Lámpara', price: 25 }, 2);
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(OrderCreateComponent);
    fixture.detectChanges();
    /** The live quote is debounced; answer it so the fixture can become stable. */
    const settleQuote = async () => {
      await new Promise((resolve) => setTimeout(resolve, 350));
      http.match((r) => r.url === '/api/v1/orders/quote').forEach((quote) => quote.flush(QUOTE));
      await fixture.whenStable();
      fixture.detectChanges();
    };
    return { fixture, root: host(fixture), basket, navigate, notifier, http, settleQuote };
  }

  it('submits the basket with an Idempotency-Key, empties it and opens the order', async () => {
    const { fixture, root, basket, navigate, http, settleQuote } = setup();
    await settleQuote();
    expect(root.textContent).toContain('$ 45,00');
    buttonByText(root, 'Confirmar pedido').click();
    await fixture.whenStable();

    const request = http.expectOne((r) => r.url === '/api/v1/orders' && r.method === 'POST');
    expect(request.request.body).toEqual({ items: [{ productId: 1, quantity: 2 }] });
    expect(request.request.headers.get('Idempotency-Key')).toBeTruthy();
    request.flush(ORDER, { status: 201, statusText: 'Created' });
    await fixture.whenStable();

    expect(basket.isEmpty()).toBe(true);
    expect(navigate).toHaveBeenCalledWith(['/pedidos', 21]);
  });

  it('retries the same basket with the same key, and a changed basket with a new one', async () => {
    const { fixture, root, basket, http, settleQuote } = setup();
    await settleQuote();
    const send = async () => {
      buttonByText(root, 'Confirmar pedido').click();
      await fixture.whenStable();
      return http.expectOne((r) => r.url === '/api/v1/orders' && r.method === 'POST');
    };

    const first = await send();
    const key = first.request.headers.get('Idempotency-Key');
    first.flush(
      { code: 'insufficient_stock', detail: 'x' },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(root.querySelector('[role=alert]')?.textContent).toContain('No hay stock suficiente');

    const retry = await send();
    expect(retry.request.headers.get('Idempotency-Key')).toBe(key);
    retry.flush(
      { code: 'insufficient_stock', detail: 'x' },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();

    basket.setQuantity(1, 1);
    await settleQuote();
    const changed = await send();
    expect(changed.request.headers.get('Idempotency-Key')).not.toBe(key);
    changed.flush(ORDER, { status: 201, statusText: 'Created' });
  });

  it('does not allow a second submit while the first is in flight', async () => {
    const { fixture, root, http, settleQuote } = setup();
    await settleQuote();
    const button = buttonByText(root, 'Confirmar pedido');
    button.click();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(button.disabled).toBe(true);
    button.click();
    await fixture.whenStable();
    const requests = http.match((r) => r.url === '/api/v1/orders' && r.method === 'POST');
    expect(requests).toHaveLength(1);
    requests[0].flush(ORDER, { status: 201, statusText: 'Created' });
  });
});
