import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatBadge } from '@angular/material/badge';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormField, MatLabel, MatError, MatSuffix } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatPaginator } from '@angular/material/paginator';
import { MatSelect, MatOption } from '@angular/material/select';
import { MatSortModule } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { MatTooltip } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { debounceTime } from 'rxjs';
import { CatalogService } from '../../api/generated/endpoints';
import type { ProductResponse } from '../../api/generated/models';
import { AuthService } from '../../core/auth/auth.service';
import { PAGE_SIZE_OPTIONS, SEARCH_DEBOUNCE_MS } from '../../core/config/app.constants';
import { NotificationService } from '../../core/notifications/notification.service';
import { ConfirmService } from '../../shared/ui/confirm.service';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { formatMoney } from '../../shared/util/format';
import { controlMessage } from '../../shared/util/form-errors';
import { createPagedQuery } from '../../shared/util/paged-query';
import { errorText } from '../../shared/util/problem-details';
import { BasketStore } from '../orders/basket.store';
import { PromotionBannerComponent } from '../promotions/promotion-banner.component';
import { CategoryDialogComponent } from './category-dialog.component';
import { ProductFormDialogComponent, type ProductFormData } from './product-form-dialog.component';
import { EMPTY_PRODUCT_FILTERS, type ProductFilters, toSearchParams } from './product-query';

@Component({
  selector: 'app-product-list',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatTableModule,
    MatSortModule,
    MatPaginator,
    MatFormField,
    MatLabel,
    MatError,
    MatSuffix,
    MatInput,
    MatSelect,
    MatOption,
    MatButton,
    MatIconButton,
    MatIcon,
    MatTooltip,
    MatBadge,
    PageHeaderComponent,
    DataStateComponent,
    PromotionBannerComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './product-list.component.html',
})
export class ProductListComponent {
  private readonly api = inject(CatalogService);
  private readonly dialog = inject(MatDialog);
  private readonly confirm = inject(ConfirmService);
  private readonly notifier = inject(NotificationService);
  protected readonly basket = inject(BasketStore);
  protected readonly isAdmin = inject(AuthService).isAdmin;

  protected readonly query = createPagedQuery<ProductFilters>(EMPTY_PRODUCT_FILTERS);
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;

  protected readonly form = inject(FormBuilder).group({
    q: ['', Validators.maxLength(160)],
    categoryId: [null as number | null],
    minPrice: [null as number | null, Validators.min(0)],
    maxPrice: [null as number | null, Validators.min(0)],
    active: [null as boolean | null],
  });
  protected readonly message = controlMessage;

  protected readonly categories = rxResource({
    stream: () => this.api.listCategories(),
    defaultValue: [],
  });
  protected readonly categoryList = computed(() =>
    this.categories.hasValue() ? this.categories.value() : [],
  );
  protected readonly products = rxResource({
    params: () => this.query.params(),
    stream: ({ params }) => {
      const { page, size, sort, ...filters } = params;
      return this.api.searchProducts(toSearchParams(filters, { page, size, sort }));
    },
  });
  protected readonly rows = computed(() =>
    this.products.hasValue() ? this.products.value().content : [],
  );
  protected readonly total = computed(() =>
    this.products.hasValue() ? this.products.value().totalElements : 0,
  );
  protected readonly error = computed(() => errorText(this.products.error()));
  protected readonly columns = computed(() =>
    this.isAdmin()
      ? ['sku', 'name', 'categoryName', 'price', 'active', 'actions']
      : ['sku', 'name', 'categoryName', 'price', 'actions'],
  );
  protected readonly formatMoney = formatMoney;

  constructor() {
    this.form.valueChanges
      .pipe(debounceTime(SEARCH_DEBOUNCE_MS), takeUntilDestroyed())
      .subscribe(() => {
        if (this.form.valid) {
          const { q, categoryId, minPrice, maxPrice, active } = this.form.getRawValue();
          this.query.setFilters({ q: q ?? '', categoryId, minPrice, maxPrice, active });
        }
      });
  }

  protected clearFilters(): void {
    this.form.reset({ q: '', categoryId: null, minPrice: null, maxPrice: null, active: null });
  }

  protected addToBasket(product: ProductResponse): void {
    this.basket.add(product);
    this.notifier.success(`"${product.name}" se agregó a tu pedido.`);
  }

  protected openForm(product?: ProductResponse): void {
    this.dialog
      .open<ProductFormDialogComponent, ProductFormData, ProductResponse>(
        ProductFormDialogComponent,
        {
          data: { product, categories: this.categoryList() },
          width: '640px',
          maxWidth: '95vw',
        },
      )
      .afterClosed()
      .subscribe((saved) => saved && this.products.reload());
  }

  protected newCategory(): void {
    this.dialog
      .open<CategoryDialogComponent, void, boolean>(CategoryDialogComponent, {
        width: '400px',
        maxWidth: '95vw',
      })
      .afterClosed()
      .subscribe((created) => created && this.categories.reload());
  }

  protected toggleActive(product: ProductResponse): void {
    const activate = !product.active;
    this.confirm
      .ask({
        title: activate ? 'Activar producto' : 'Desactivar producto',
        message: activate
          ? `"${product.name}" volverá a estar disponible para los clientes.`
          : `"${product.name}" dejará de mostrarse a los clientes. Los pedidos existentes se conservan.`,
        confirmLabel: activate ? 'Activar' : 'Desactivar',
        destructive: !activate,
      })
      .subscribe((confirmed) => {
        if (confirmed) {
          this.api.setProductActive(product.id, { active: activate }).subscribe(() => {
            this.notifier.success(activate ? 'Producto activado.' : 'Producto desactivado.');
            this.products.reload();
          });
        }
      });
  }
}
