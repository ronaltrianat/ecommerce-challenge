import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
  type TestRequest,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { buttonByText, host } from '../../../testing/dom';
import { NotificationService } from '../../core/notifications/notification.service';
import { OrderRandomComponent } from './order-random.component';

const ORDER = { id: 9, customerId: 7, status: 'PLACED', type: 'RANDOM', items: [], discounts: [] };

describe('OrderRandomComponent', () => {
  function setup() {
    const notifier = { success: vi.fn(), error: vi.fn(), info: vi.fn() };
    TestBed.configureTestingModule({
      imports: [OrderRandomComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: NotificationService, useValue: notifier },
      ],
    });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(OrderRandomComponent);
    fixture.detectChanges();
    http
      .expectOne('/api/v1/promotions/active')
      .flush(null, { status: 204, statusText: 'No Content' });

    const root = host(fixture);
    const generate = async (): Promise<TestRequest> => {
      buttonByText(root, 'Generar pedido aleatorio').click();
      await fixture.whenStable();
      return http.expectOne('/api/v1/orders/random');
    };
    const pick = async (n: number) => {
      const toggle = Array.from(root.querySelectorAll('mat-button-toggle button')).find(
        (b) => b.textContent?.trim() === String(n),
      );
      (toggle as HTMLButtonElement).click();
      await fixture.whenStable();
    };
    return { fixture, root, generate, pick, navigate, notifier, http };
  }

  it('sends an Idempotency-Key and goes to the new order on 201', async () => {
    const { generate, navigate, notifier, fixture } = setup();
    const request = await generate();
    expect(request.request.headers.get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/);
    expect(request.request.body).toEqual({ itemCount: 3 });
    request.flush(ORDER, { status: 201, statusText: 'Created' });
    await fixture.whenStable();
    expect(notifier.success).toHaveBeenCalledWith('Pedido aleatorio #9 creado.');
    expect(navigate).toHaveBeenCalledWith(['/pedidos', 9]);
  });

  it('reuses the same key when the user retries after a failure', async () => {
    const { generate, fixture } = setup();
    const first = await generate();
    const key = first.request.headers.get('Idempotency-Key');
    first.flush(
      { code: 'internal_error', detail: 'x' },
      { status: 500, statusText: 'Server Error' },
    );
    await fixture.whenStable();
    fixture.detectChanges();

    const retry = await generate();
    expect(retry.request.headers.get('Idempotency-Key')).toBe(key);
    retry.flush(ORDER, { status: 200, statusText: 'OK' });
  });

  it('uses a new key when the request changes', async () => {
    const { generate, pick, fixture } = setup();
    const first = await generate();
    const key = first.request.headers.get('Idempotency-Key');
    first.flush(
      { code: 'internal_error', detail: 'x' },
      { status: 500, statusText: 'Server Error' },
    );
    await fixture.whenStable();

    await pick(5);
    const second = await generate();
    expect(second.request.body).toEqual({ itemCount: 5 });
    expect(second.request.headers.get('Idempotency-Key')).not.toBe(key);
    second.flush(ORDER, { status: 201, statusText: 'Created' });
  });

  it('treats 200 (replay) as success and says nothing was duplicated', async () => {
    const { generate, notifier, navigate, fixture } = setup();
    (await generate()).flush(ORDER, { status: 200, statusText: 'OK' });
    await fixture.whenStable();
    expect(notifier.success).toHaveBeenCalledWith(
      'El pedido #9 ya estaba registrado; no se duplicó.',
    );
    expect(navigate).toHaveBeenCalledWith(['/pedidos', 9]);
  });

  it('shows the business error and ignores clicks while submitting', async () => {
    const { generate, root, fixture, http } = setup();
    const request = await generate();
    fixture.detectChanges();
    expect(buttonByText(root, 'Generar pedido aleatorio').disabled).toBe(true);
    request.flush(
      { code: 'no_products_available', detail: 'x' },
      { status: 422, statusText: 'Unprocessable' },
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(root.querySelector('[role=alert]')?.textContent).toContain('No hay productos con stock');
    http.verify();
  });
});
