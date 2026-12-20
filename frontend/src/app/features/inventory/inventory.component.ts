import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormField, MatLabel, MatSuffix } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatPaginator } from '@angular/material/paginator';
import { MatSlideToggle } from '@angular/material/slide-toggle';
import { MatTableModule } from '@angular/material/table';
import { MatTooltip } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { debounceTime } from 'rxjs';
import { InventoryService } from '../../api/generated/endpoints';
import type { ListStockParams, StockRow } from '../../api/generated/models';
import { PAGE_SIZE_OPTIONS, SEARCH_DEBOUNCE_MS } from '../../core/config/app.constants';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { formatDateTime } from '../../shared/util/format';
import { createPagedQuery } from '../../shared/util/paged-query';
import { errorText } from '../../shared/util/problem-details';
import { AdjustStockDialogComponent } from './adjust-stock-dialog.component';
import { isLowStock } from './movement-reasons';

interface StockFilters {
  q: string;
  lowStock: boolean;
  threshold: number;
}

const DEFAULT_THRESHOLD = 5;

@Component({
  selector: 'app-inventory',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatTableModule,
    MatPaginator,
    MatFormField,
    MatLabel,
    MatSuffix,
    MatInput,
    MatSlideToggle,
    MatButton,
    MatIconButton,
    MatIcon,
    MatTooltip,
    PageHeaderComponent,
    DataStateComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './inventory.component.html',
})
export class InventoryComponent {
  private readonly api = inject(InventoryService);
  private readonly dialog = inject(MatDialog);

  protected readonly query = createPagedQuery<StockFilters>(
    { q: '', lowStock: false, threshold: DEFAULT_THRESHOLD },
    20,
  );
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    q: [''],
    lowStock: [false],
    threshold: [DEFAULT_THRESHOLD, [Validators.required, Validators.min(0)]],
  });

  protected readonly stock = rxResource({
    params: () => this.query.params(),
    stream: ({ params }) => {
      const { q, lowStock, threshold, page, size } = params;
      const request: ListStockParams = {
        ...(q.trim() ? { q: q.trim() } : {}),
        lowStock,
        threshold,
        page,
        size,
      };
      return this.api.listStock(request);
    },
  });
  protected readonly rows = computed(() =>
    this.stock.hasValue() ? this.stock.value().content : [],
  );
  protected readonly total = computed(() =>
    this.stock.hasValue() ? this.stock.value().totalElements : 0,
  );
  protected readonly error = computed(() => errorText(this.stock.error()));
  protected readonly columns = ['sku', 'name', 'active', 'quantityOnHand', 'updatedAt', 'actions'];
  protected readonly formatDateTime = formatDateTime;
  protected readonly threshold = computed(() => this.query.filters().threshold);
  protected readonly isLow = isLowStock;

  constructor() {
    this.form.valueChanges
      .pipe(debounceTime(SEARCH_DEBOUNCE_MS), takeUntilDestroyed())
      .subscribe(() => {
        if (this.form.valid) {
          this.query.setFilters(this.form.getRawValue());
        }
      });
  }

  protected adjust(row: StockRow): void {
    this.dialog
      .open<AdjustStockDialogComponent, StockRow, boolean>(AdjustStockDialogComponent, {
        data: row,
        width: '440px',
        maxWidth: '95vw',
      })
      .afterClosed()
      .subscribe((adjusted) => adjusted && this.stock.reload());
  }
}
