import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource, takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import {
  MatAutocomplete,
  MatAutocompleteTrigger,
  MatOption,
  type MatAutocompleteSelectedEvent,
} from '@angular/material/autocomplete';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatFormField, MatHint, MatLabel, MatSuffix } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatProgressSpinner } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { catchError, debounceTime, distinctUntilChanged, finalize, map, of, switchMap } from 'rxjs';
import { CatalogService, OrdersService } from '../../api/generated/endpoints';
import type { ProductResponse } from '../../api/generated/models';
import { localErrors } from '../../core/auth/http-context';
import { MAX_QUANTITY, MIN_QUANTITY, SEARCH_DEBOUNCE_MS } from '../../core/config/app.constants';
import { NotificationService } from '../../core/notifications/notification.service';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { EmptyStateComponent } from '../../shared/ui/empty-state.component';
import { FormErrorComponent } from '../../shared/ui/form-error.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { formatMoney } from '../../shared/util/format';
import { type ApiProblem, errorText, toApiProblem } from '../../shared/util/problem-details';
import { PromotionBannerComponent } from '../promotions/promotion-banner.component';
import { BasketStore, toOrderRequest } from './basket.store';
import { stockShortageMessage } from './stock-shortage';
import { OrderBreakdownComponent } from './order-breakdown.component';
import { OrdersApi } from './orders-api.service';

@Component({
  selector: 'app-order-create',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatTableModule,
    MatAutocomplete,
    MatAutocompleteTrigger,
    MatOption,
    MatFormField,
    MatLabel,
    MatHint,
    MatSuffix,
    MatInput,
    MatButton,
    MatIconButton,
    MatIcon,
    MatProgressSpinner,
    PageHeaderComponent,
    DataStateComponent,
    EmptyStateComponent,
    FormErrorComponent,
    PromotionBannerComponent,
    OrderBreakdownComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './order-create.component.html',
  styleUrl: './order-create.component.scss',
})
export class OrderCreateComponent {
  private readonly catalog = inject(CatalogService);
  private readonly ordersApi = inject(OrdersService);
  private readonly placement = inject(OrdersApi);
  private readonly notifier = inject(NotificationService);
  private readonly router = inject(Router);
  protected readonly basket = inject(BasketStore);

  protected readonly minQuantity = MIN_QUANTITY;
  protected readonly maxQuantity = MAX_QUANTITY;
  protected readonly columns = ['name', 'unitPrice', 'quantity', 'lineSubtotal', 'actions'];
  protected readonly formatMoney = formatMoney;

  protected readonly search = new FormControl('', { nonNullable: true });
  protected readonly suggestions = toSignal(
    this.search.valueChanges.pipe(
      debounceTime(SEARCH_DEBOUNCE_MS),
      map((text) => text.trim()),
      distinctUntilChanged(),
      switchMap((q) =>
        this.catalog.searchProducts({ q: q || undefined, size: 8, sort: ['name,asc'] }).pipe(
          map((page) => page.content),
          catchError(() => of<ProductResponse[]>([])),
        ),
      ),
    ),
    { initialValue: [] as ProductResponse[] },
  );

  /** Live quote, recalculated (debounced) every time the basket changes. */
  private readonly basketForQuote = toSignal(
    toObservable(this.basket.lines).pipe(debounceTime(SEARCH_DEBOUNCE_MS)),
    {
      initialValue: this.basket.lines(),
    },
  );
  protected readonly quote = rxResource({
    params: () =>
      this.basketForQuote().length > 0 ? toOrderRequest(this.basketForQuote()) : undefined,
    stream: ({ params }) => this.ordersApi.quoteOrder(params, { context: localErrors() }),
  });
  protected readonly quoteView = computed(() =>
    this.quote.hasValue() ? this.quote.value() : null,
  );
  protected readonly quoteError = computed(() => errorText(this.quote.error()));

  protected readonly submitting = signal(false);
  protected readonly submitProblem = signal<ApiProblem | null>(null);
  protected readonly submitMessage = computed(() =>
    stockShortageMessage(this.submitProblem(), this.basket.lines()),
  );

  constructor() {
    // Clear a stale submit error as soon as the basket changes.
    toObservable(this.basket.lines)
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.submitProblem.set(null));
  }

  protected productLabel(product: ProductResponse | string | null): string {
    return typeof product === 'string' || product === null ? (product ?? '') : product.name;
  }

  protected pick(event: MatAutocompleteSelectedEvent): void {
    const product = event.option.value as ProductResponse;
    this.basket.add(product, 1);
    this.search.setValue('');
  }

  protected changeQuantity(productId: number, event: Event): void {
    const value = (event.target as HTMLInputElement).valueAsNumber;
    this.basket.setQuantity(productId, value);
  }

  protected submit(): void {
    if (this.basket.isEmpty() || this.submitting()) {
      return;
    }
    this.submitProblem.set(null);
    this.submitting.set(true);
    // Same basket => same key: pressing the button again after a failure is a retry of the same intent.
    this.placement
      .place(toOrderRequest(this.basket.lines()), this.basket.idempotencyKey())
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: ({ order, replayed }) => {
          this.basket.complete();
          this.notifier.success(
            replayed
              ? `El pedido #${order.id} ya estaba registrado; no se duplicó.`
              : `Pedido #${order.id} creado.`,
          );
          void this.router.navigate(['/pedidos', order.id]);
        },
        error: (error: unknown) => this.submitProblem.set(toApiProblem(error)),
      });
  }
}
