import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { MatButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { MatPaginator } from '@angular/material/paginator';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { InventoryService } from '../../api/generated/endpoints';
import { PAGE_SIZE_OPTIONS } from '../../core/config/app.constants';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { formatDateTime } from '../../shared/util/format';
import { createPagedQuery } from '../../shared/util/paged-query';
import { errorText } from '../../shared/util/problem-details';
import { movementReasonLabel } from './movement-reasons';

@Component({
  selector: 'app-movements',
  imports: [
    RouterLink,
    MatTableModule,
    MatPaginator,
    MatButton,
    MatIcon,
    PageHeaderComponent,
    DataStateComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './movements.component.html',
})
export class MovementsComponent {
  private readonly api = inject(InventoryService);

  /** Route parameter (component input binding). */
  readonly productId = input.required<string>();

  protected readonly query = createPagedQuery({}, 20);
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;

  protected readonly stock = rxResource({
    params: () => Number(this.productId()),
    stream: ({ params }) => this.api.getStock(params),
  });
  protected readonly movements = rxResource({
    params: () => ({
      id: Number(this.productId()),
      page: this.query.page(),
      size: this.query.size(),
    }),
    stream: ({ params }) =>
      this.api.listStockMovements(params.id, { page: params.page, size: params.size }),
  });
  protected readonly product = computed(() => (this.stock.hasValue() ? this.stock.value() : null));
  protected readonly rows = computed(() =>
    this.movements.hasValue() ? this.movements.value().content : [],
  );
  protected readonly total = computed(() =>
    this.movements.hasValue() ? this.movements.value().totalElements : 0,
  );
  protected readonly error = computed(() => errorText(this.movements.error()));
  protected readonly columns = [
    'createdAt',
    'reason',
    'delta',
    'resultingQty',
    'orderId',
    'actorId',
  ];
  protected readonly formatDateTime = formatDateTime;
  protected readonly reasonLabel = movementReasonLabel;
}
