import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatPaginator } from '@angular/material/paginator';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatSortModule } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { debounceTime } from 'rxjs';
import { OrdersService } from '../../api/generated/endpoints';
import { AuthService } from '../../core/auth/auth.service';
import { PAGE_SIZE_OPTIONS, SEARCH_DEBOUNCE_MS } from '../../core/config/app.constants';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { StatusChipComponent } from '../../shared/ui/status-chip.component';
import { formatDateTime, formatMoney } from '../../shared/util/format';
import { createPagedQuery } from '../../shared/util/paged-query';
import { errorText } from '../../shared/util/problem-details';
import { PromotionBannerComponent } from '../promotions/promotion-banner.component';
import { EMPTY_ORDER_FILTERS, type OrderFilters, toListOrdersParams } from './order-query';

@Component({
  selector: 'app-order-list',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatTableModule,
    MatSortModule,
    MatPaginator,
    MatFormField,
    MatLabel,
    MatInput,
    MatSelect,
    MatOption,
    MatButton,
    MatIcon,
    PageHeaderComponent,
    DataStateComponent,
    StatusChipComponent,
    PromotionBannerComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './order-list.component.html',
})
export class OrderListComponent {
  private readonly api = inject(OrdersService);
  protected readonly isAdmin = inject(AuthService).isAdmin;

  protected readonly query = createPagedQuery<OrderFilters>(EMPTY_ORDER_FILTERS);
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;
  protected readonly form = inject(FormBuilder).group({
    status: [null as OrderFilters['status']],
    from: [''],
    to: [''],
    customerId: [null as number | null, Validators.min(1)],
  });

  protected readonly orders = rxResource({
    params: () => this.query.params(),
    stream: ({ params }) => {
      const { page, size, sort, ...filters } = params;
      return this.api.listOrders(toListOrdersParams(filters, { page, size, sort }));
    },
  });
  protected readonly rows = computed(() =>
    this.orders.hasValue() ? this.orders.value().content : [],
  );
  protected readonly total = computed(() =>
    this.orders.hasValue() ? this.orders.value().totalElements : 0,
  );
  protected readonly error = computed(() => errorText(this.orders.error()));
  protected readonly columns = computed(() =>
    this.isAdmin()
      ? ['id', 'createdAt', 'customerId', 'type', 'status', 'subtotal', 'discountTotal', 'total']
      : ['id', 'createdAt', 'type', 'status', 'subtotal', 'discountTotal', 'total'],
  );
  protected readonly formatMoney = formatMoney;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    this.form.valueChanges
      .pipe(debounceTime(SEARCH_DEBOUNCE_MS), takeUntilDestroyed())
      .subscribe(() => {
        if (this.form.valid) {
          const { status, from, to, customerId } = this.form.getRawValue();
          this.query.setFilters({ status, from: from ?? '', to: to ?? '', customerId });
        }
      });
  }

  protected clearFilters(): void {
    this.form.reset({ status: null, from: '', to: '', customerId: null });
  }
}
