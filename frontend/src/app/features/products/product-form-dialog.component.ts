import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCheckbox } from '@angular/material/checkbox';
import {
  MAT_DIALOG_DATA,
  MatDialogActions,
  MatDialogClose,
  MatDialogContent,
  MatDialogRef,
  MatDialogTitle,
} from '@angular/material/dialog';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressSpinner } from '@angular/material/progress-spinner';
import { MatOption, MatSelect } from '@angular/material/select';
import { finalize } from 'rxjs';
import { CatalogService } from '../../api/generated/endpoints';
import type {
  CategoryResponse,
  CreateProductRequest,
  ProductResponse,
  UpdateProductRequest,
} from '../../api/generated/models';
import { localErrors } from '../../core/auth/http-context';
import { NotificationService } from '../../core/notifications/notification.service';
import { FormErrorComponent } from '../../shared/ui/form-error.component';
import { applyServerErrors, controlMessage } from '../../shared/util/form-errors';
import { type ApiProblem, toApiProblem } from '../../shared/util/problem-details';
import { integerOnly, maxDecimals } from '../../shared/util/validators';

export interface ProductFormData {
  /** Present when editing; its `version` travels with the update (optimistic locking). */
  readonly product?: ProductResponse;
  readonly categories: readonly CategoryResponse[];
}

@Component({
  selector: 'app-product-form-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogTitle,
    MatDialogContent,
    MatDialogActions,
    MatDialogClose,
    MatFormField,
    MatLabel,
    MatError,
    MatHint,
    MatInput,
    MatSelect,
    MatOption,
    MatCheckbox,
    MatButton,
    MatProgressSpinner,
    FormErrorComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './product-form-dialog.component.html',
})
export class ProductFormDialogComponent {
  private readonly api = inject(CatalogService);
  private readonly dialogRef =
    inject<MatDialogRef<ProductFormDialogComponent, ProductResponse>>(MatDialogRef);
  private readonly notifier = inject(NotificationService);
  private readonly data = inject<ProductFormData>(MAT_DIALOG_DATA);

  private version: number | undefined = this.data.product?.version;
  private readonly editingId = this.data.product?.id;
  protected readonly isEdit = this.editingId !== undefined;
  protected readonly categories = this.data.categories;

  protected readonly form = inject(FormBuilder).group({
    sku: [
      { value: '', disabled: this.isEdit },
      [Validators.required, Validators.maxLength(40), Validators.pattern(/^[A-Za-z0-9._-]+$/)],
    ],
    name: ['', [Validators.required, Validators.maxLength(160)]],
    description: ['', Validators.maxLength(2000)],
    categoryId: [null as number | null],
    price: [
      null as number | null,
      [Validators.required, Validators.min(0), Validators.max(9_999_999_999.99), maxDecimals(2)],
    ],
    active: [true],
    initialStock: [0, [Validators.min(0), integerOnly]],
  });
  protected readonly submitting = signal(false);
  protected readonly reloading = signal(false);
  protected readonly problem = signal<ApiProblem | null>(null);
  protected readonly message = controlMessage;

  constructor() {
    if (this.data.product) {
      this.patch(this.data.product);
    }
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.problem.set(null);
    this.submitting.set(true);
    const raw = this.form.getRawValue();
    const common = {
      name: raw.name?.trim() ?? '',
      description: raw.description?.trim() || undefined,
      categoryId: raw.categoryId ?? undefined,
      price: Number(raw.price),
    };
    const context = { context: localErrors() };
    const call =
      this.editingId === undefined
        ? this.api.createProduct(
            {
              ...common,
              sku: raw.sku?.trim() ?? '',
              active: raw.active ?? true,
              initialStock: Number(raw.initialStock ?? 0),
            } satisfies CreateProductRequest,
            context,
          )
        : this.api.updateProduct(
            this.editingId,
            { ...common, version: this.version ?? 0 } satisfies UpdateProductRequest,
            context,
          );
    call.pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: (saved) => {
        this.notifier.success(this.isEdit ? 'Producto actualizado.' : 'Producto creado.');
        this.dialogRef.close(saved);
      },
      error: (error: unknown) => {
        const problem = toApiProblem(error);
        applyServerErrors(this.form, problem.fieldErrors);
        if (problem.code === 'sku_taken') {
          this.form.controls.sku.setErrors({ server: 'Ya existe un producto con ese SKU.' });
          this.form.controls.sku.markAsTouched();
        }
        this.problem.set(problem);
      },
    });
  }

  /** After a concurrent modification: load the current server version and keep editing from it. */
  protected reload(): void {
    if (this.editingId === undefined) {
      return;
    }
    this.reloading.set(true);
    this.api
      .getProduct(this.editingId)
      .pipe(finalize(() => this.reloading.set(false)))
      .subscribe((current) => {
        this.patch(current);
        this.problem.set(null);
        this.notifier.info('Se cargó la versión más reciente del producto.');
      });
  }

  private patch(product: ProductResponse): void {
    this.version = product.version;
    this.form.patchValue({
      sku: product.sku,
      name: product.name,
      description: product.description ?? '',
      categoryId: product.categoryId,
      price: product.price,
      active: product.active,
    });
  }
}
