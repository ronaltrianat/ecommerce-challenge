import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatButtonToggle, MatButtonToggleGroup } from '@angular/material/button-toggle';
import { MatCard, MatCardContent } from '@angular/material/card';
import { MatIcon } from '@angular/material/icon';
import { MatProgressSpinner } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { RANDOM_ORDER_MAX_ITEMS, RANDOM_ORDER_MIN_ITEMS } from '../../core/config/app.constants';
import { NotificationService } from '../../core/notifications/notification.service';
import { FormErrorComponent } from '../../shared/ui/form-error.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { type ApiProblem, toApiProblem } from '../../shared/util/problem-details';
import { newUuid } from '../../shared/util/uuid';
import { PromotionBannerComponent } from '../promotions/promotion-banner.component';
import { OrdersApi } from './orders-api.service';

@Component({
  selector: 'app-order-random',
  imports: [
    RouterLink,
    MatButton,
    MatButtonToggleGroup,
    MatButtonToggle,
    MatCard,
    MatCardContent,
    MatIcon,
    MatProgressSpinner,
    PageHeaderComponent,
    FormErrorComponent,
    PromotionBannerComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './order-random.component.html',
  styles: `
    .options {
      display: flex;
      flex-wrap: wrap;
      gap: 16px;
      align-items: center;
      margin-top: 16px;
    }
    mat-spinner {
      display: inline-block;
      margin-right: 8px;
    }
    ul {
      margin: 8px 0 0;
      padding-left: 20px;
    }
  `,
})
export class OrderRandomComponent {
  private readonly placement = inject(OrdersApi);
  private readonly notifier = inject(NotificationService);
  private readonly router = inject(Router);

  protected readonly options = Array.from(
    { length: RANDOM_ORDER_MAX_ITEMS - RANDOM_ORDER_MIN_ITEMS + 1 },
    (_, index) => RANDOM_ORDER_MIN_ITEMS + index,
  );
  protected readonly itemCount = signal(3);
  protected readonly submitting = signal(false);
  protected readonly problem = signal<ApiProblem | null>(null);

  /** One key per intent: kept while the user retries the same request, renewed when the request changes. */
  private idempotencyKey = newUuid();

  protected select(count: number): void {
    if (count !== this.itemCount()) {
      this.itemCount.set(count);
      this.idempotencyKey = newUuid();
      this.problem.set(null);
    }
  }

  protected submit(): void {
    if (this.submitting()) {
      return;
    }
    this.problem.set(null);
    this.submitting.set(true);
    this.placement
      .placeRandom(this.itemCount(), this.idempotencyKey)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: ({ order, replayed }) => {
          this.notifier.success(
            replayed
              ? `El pedido #${order.id} ya estaba registrado; no se duplicó.`
              : `Pedido aleatorio #${order.id} creado.`,
          );
          void this.router.navigate(['/pedidos', order.id]);
        },
        error: (error: unknown) => this.problem.set(toApiProblem(error)),
      });
  }
}
