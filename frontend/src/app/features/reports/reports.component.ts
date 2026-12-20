import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCard, MatCardContent, MatCardHeader, MatCardTitle } from '@angular/material/card';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatPaginator, type PageEvent } from '@angular/material/paginator';
import { MatTableModule } from '@angular/material/table';
import { ReportsService } from '../../api/generated/endpoints';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { endOfDayIso, startOfDayIso } from '../../shared/util/dates';
import { formatMoney } from '../../shared/util/format';
import { errorText } from '../../shared/util/problem-details';
import { BarListComponent, type BarItem } from './bar-list.component';

const TOP_LIMIT = 5;
const STOCK_PAGE_SIZE = 10;

@Component({
  selector: 'app-reports',
  imports: [
    ReactiveFormsModule,
    MatTableModule,
    MatPaginator,
    MatCard,
    MatCardHeader,
    MatCardTitle,
    MatCardContent,
    MatFormField,
    MatLabel,
    MatInput,
    MatButton,
    PageHeaderComponent,
    DataStateComponent,
    BarListComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './reports.component.html',
  styles: `
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(340px, 1fr));
      gap: 16px;
    }
    mat-card-header {
      padding-bottom: 12px;
    }
  `,
})
export class ReportsComponent {
  private readonly api = inject(ReportsService);

  protected readonly form = inject(FormBuilder).nonNullable.group({ from: [''], to: [''] });
  /** Applied period: changing the inputs does not reload until "Aplicar". */
  private readonly period = signal<{ from?: string; to?: string }>({});

  protected readonly activeProducts = rxResource({ stream: () => this.api.getActiveProducts() });
  protected readonly topProducts = rxResource({
    params: () => this.period(),
    stream: ({ params }) => this.api.getTopProducts({ limit: TOP_LIMIT, ...params }),
  });
  protected readonly topCustomers = rxResource({
    params: () => this.period(),
    stream: ({ params }) => this.api.getTopCustomers({ limit: TOP_LIMIT, ...params }),
  });

  protected readonly stockPage = signal(0);
  protected readonly stockPageSize = STOCK_PAGE_SIZE;
  private readonly allActive = computed(() =>
    this.activeProducts.hasValue() ? this.activeProducts.value() : [],
  );
  protected readonly activeCount = computed(() => this.allActive().length);
  protected readonly activeRows = computed(() => {
    const start = this.stockPage() * STOCK_PAGE_SIZE;
    return this.allActive().slice(start, start + STOCK_PAGE_SIZE);
  });
  protected readonly productBars = computed<BarItem[]>(() =>
    (this.topProducts.hasValue() ? this.topProducts.value() : []).map((p) => ({
      label: p.name,
      detail: p.sku,
      value: p.unitsSold,
      display: `${p.unitsSold} u. · ${formatMoney(p.grossRevenue)}`,
    })),
  );
  protected readonly customerBars = computed<BarItem[]>(() =>
    (this.topCustomers.hasValue() ? this.topCustomers.value() : []).map((c) => ({
      label: c.fullName,
      detail: c.email,
      value: c.orders,
      display: `${c.orders} pedidos · ${formatMoney(c.totalSpent)}`,
    })),
  );
  protected readonly activeError = computed(() => errorText(this.activeProducts.error()));
  protected readonly productsError = computed(() => errorText(this.topProducts.error()));
  protected readonly customersError = computed(() => errorText(this.topCustomers.error()));
  protected readonly columns = ['sku', 'name', 'price', 'stock'];
  protected readonly formatMoney = formatMoney;

  protected apply(): void {
    const { from, to } = this.form.getRawValue();
    this.period.set({ from: startOfDayIso(from), to: endOfDayIso(to) });
  }

  protected clear(): void {
    this.form.reset();
    this.period.set({});
  }

  protected onStockPage(event: PageEvent): void {
    this.stockPage.set(event.pageIndex);
  }
}
