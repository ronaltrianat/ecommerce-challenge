import { HttpHeaders, type HttpResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, type Observable } from 'rxjs';
import { OrdersService } from '../../api/generated/endpoints';
import type { CreateOrderRequest, OrderView } from '../../api/generated/models';
import { localErrors } from '../../core/auth/http-context';

export interface PlacedOrder {
  readonly order: OrderView;
  /** True when the server answered 200: this idempotency key had already created the order. */
  readonly replayed: boolean;
}

const IDEMPOTENCY_KEY_HEADER = 'Idempotency-Key';

/**
 * Order placement on top of the generated client, which does not model the required `Idempotency-Key`
 * header (orval drops header parameters for the Angular client). Making `key` a mandatory argument keeps the
 * rule enforced by the compiler.
 */
@Injectable({ providedIn: 'root' })
export class OrdersApi {
  private readonly api = inject(OrdersService);

  place(request: CreateOrderRequest, key: string): Observable<PlacedOrder> {
    return this.api
      .placeOrder<OrderView>(request, {
        observe: 'response',
        headers: this.headers(key),
        context: localErrors(),
      })
      .pipe(map(toPlacedOrder));
  }

  placeRandom(itemCount: number, key: string): Observable<PlacedOrder> {
    return this.api
      .placeRandomOrder<OrderView>(
        { itemCount },
        { observe: 'response', headers: this.headers(key), context: localErrors() },
      )
      .pipe(map(toPlacedOrder));
  }

  private headers(key: string): HttpHeaders {
    return new HttpHeaders({ [IDEMPOTENCY_KEY_HEADER]: key });
  }
}

/** 201 = created now, 200 = replay of an earlier identical request; both are successes. */
export function toPlacedOrder(response: HttpResponse<OrderView>): PlacedOrder {
  if (!response.body) {
    throw new Error('El servidor no devolvió el pedido.');
  }
  return { order: response.body, replayed: response.status === 200 };
}
