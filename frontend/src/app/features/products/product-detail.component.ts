import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCard, MatCardContent } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { RouterLink } from '@angular/router';
import { CatalogService } from '../../api/generated/endpoints';
import type { ProductResponse } from '../../api/generated/models';
import { AuthService } from '../../core/auth/auth.service';
import { MAX_QUANTITY, MIN_QUANTITY } from '../../core/config/app.constants';
import { NotificationService } from '../../core/notifications/notification.service';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { formatDateTime, formatMoney } from '../../shared/util/format';
import { errorText } from '../../shared/util/problem-details';
import { BasketStore } from '../orders/basket.store';
import { ProductFormDialogComponent, type ProductFormData } from './product-form-dialog.component';

@Component({
  selector: 'app-product-detail',
  imports: [
    FormsModule,
    RouterLink,
    MatButton,
    MatCard,
    MatCardContent,
    MatFormField,
    MatLabel,
    MatInput,
    MatIcon,
    PageHeaderComponent,
    DataStateComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './product-detail.component.html',
  styles: `
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
      gap: 16px;
      margin: 0;
    }
    dt {
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-label-medium);
    }
    dd {
      margin: 4px 0 0;
    }
    .description {
      white-space: pre-wrap;
      margin-top: 16px;
    }
    .buy {
      display: flex;
      gap: 12px;
      align-items: baseline;
      margin-top: 16px;
    }
    .buy mat-form-field {
      width: 120px;
    }
  `,
})
export class ProductDetailComponent {
  private readonly api = inject(CatalogService);
  private readonly dialog = inject(MatDialog);
  private readonly basket = inject(BasketStore);
  private readonly notifier = inject(NotificationService);
  protected readonly isAdmin = inject(AuthService).isAdmin;

  /** Route parameter (component input binding). */
  readonly id = input.required<string>();

  protected readonly quantity = signal(1);
  protected readonly minQuantity = MIN_QUANTITY;
  protected readonly maxQuantity = MAX_QUANTITY;
  protected readonly product = rxResource({
    params: () => Number(this.id()),
    stream: ({ params }) => this.api.getProduct(params),
  });
  protected readonly current = computed(() =>
    this.product.hasValue() ? this.product.value() : null,
  );
  protected readonly error = computed(() => errorText(this.product.error()));
  protected readonly formatMoney = formatMoney;
  protected readonly formatDateTime = formatDateTime;

  protected add(product: ProductResponse): void {
    this.basket.add(product, this.quantity());
    this.notifier.success(`"${product.name}" se agregó a tu pedido.`);
  }

  protected edit(product: ProductResponse): void {
    this.api.listCategories().subscribe((categories) =>
      this.dialog
        .open<ProductFormDialogComponent, ProductFormData, ProductResponse>(
          ProductFormDialogComponent,
          {
            data: { product, categories },
            width: '640px',
            maxWidth: '95vw',
          },
        )
        .afterClosed()
        .subscribe((saved) => saved && this.product.reload()),
    );
  }
}
