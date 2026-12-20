import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButton } from '@angular/material/button';
import { MatCard, MatCardContent } from '@angular/material/card';
import { MatIcon } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { OrdersService } from '../../api/generated/endpoints';
import type { OrderView } from '../../api/generated/models';
import { AuthService } from '../../core/auth/auth.service';
import { NotificationService } from '../../core/notifications/notification.service';
import { ConfirmService } from '../../shared/ui/confirm.service';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { StatusChipComponent } from '../../shared/ui/status-chip.component';
import { formatDateTime, formatMoney } from '../../shared/util/format';
import { errorText } from '../../shared/util/problem-details';
import { OrderBreakdownComponent } from './order-breakdown.component';

@Component({
  selector: 'app-order-detail',
  imports: [
    RouterLink,
    MatTableModule,
    MatButton,
    MatIcon,
    MatCard,
    MatCardContent,
    PageHeaderComponent,
    DataStateComponent,
    StatusChipComponent,
    OrderBreakdownComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './order-detail.component.html',
  styleUrl: './order-detail.component.scss',
})
export class OrderDetailComponent {
  private readonly api = inject(OrdersService);
  private readonly confirm = inject(ConfirmService);
  private readonly notifier = inject(NotificationService);
  protected readonly isAdmin = inject(AuthService).isAdmin;

  /** Route parameter (component input binding). */
  readonly id = input.required<string>();

  protected readonly cancelling = signal(false);

  protected readonly orderResource = rxResource({
    params: () => Number(this.id()),
    stream: ({ params }) => this.api.getOrder(params),
  });
  protected readonly order = computed(() =>
    this.orderResource.hasValue() ? this.orderResource.value() : null,
  );
  protected readonly error = computed(() => errorText(this.orderResource.error()));
  protected readonly columns = ['sku', 'name', 'unitPrice', 'quantity', 'lineSubtotal'];
  protected readonly formatMoney = formatMoney;
  protected readonly formatDateTime = formatDateTime;

  protected cancel(order: OrderView): void {
    this.confirm
      .ask({
        title: `Cancelar pedido #${order.id}`,
        message: 'Se devolverá el stock de los productos. Esta acción no se puede deshacer.',
        confirmLabel: 'Cancelar pedido',
        cancelLabel: 'Volver',
        destructive: true,
      })
      .subscribe((confirmed) => {
        if (!confirmed) {
          return;
        }
        this.cancelling.set(true);
        this.api
          .cancelOrder(order.id)
          .pipe(finalize(() => this.cancelling.set(false)))
          .subscribe((cancelled) => {
            this.orderResource.set(cancelled);
            this.notifier.success(`Pedido #${cancelled.id} cancelado. El stock fue devuelto.`);
          });
      });
  }
}
