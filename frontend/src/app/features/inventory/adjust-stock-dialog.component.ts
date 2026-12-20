import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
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
import { finalize, startWith } from 'rxjs';
import { InventoryService } from '../../api/generated/endpoints';
import type { StockRow } from '../../api/generated/models';
import { localErrors } from '../../core/auth/http-context';
import { NotificationService } from '../../core/notifications/notification.service';
import { FormErrorComponent } from '../../shared/ui/form-error.component';
import { applyServerErrors, controlMessage } from '../../shared/util/form-errors';
import { type ApiProblem, toApiProblem } from '../../shared/util/problem-details';
import { integerOnly, notZero } from '../../shared/util/validators';

@Component({
  selector: 'app-adjust-stock-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogTitle,
    MatDialogContent,
    MatDialogActions,
    MatDialogClose,
    MatFormField,
    MatLabel,
    MatHint,
    MatError,
    MatInput,
    MatButton,
    FormErrorComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>Ajustar stock</h2>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <mat-dialog-content>
        <p>
          <strong>{{ row.name }}</strong> ({{ row.sku }})<br />
          Existencias actuales: <strong>{{ row.quantityOnHand }}</strong>
        </p>
        <app-form-error [problem]="problem()" />
        <mat-form-field appearance="outline" class="field" subscriptSizing="dynamic">
          <mat-label>Unidades a sumar (+) o restar (−)</mat-label>
          <input matInput type="number" step="1" formControlName="delta" />
          @if (resulting() >= 0) {
            <mat-hint>Quedarán {{ resulting() }} unidades</mat-hint>
          }
          <mat-error>{{ message(form.controls.delta) }}</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline" class="field">
          <mat-label>Motivo (opcional)</mat-label>
          <input matInput formControlName="note" maxlength="200" />
          <mat-error>{{ message(form.controls.note) }}</mat-error>
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancelar</button>
        <button mat-flat-button type="submit" [disabled]="submitting()">Aplicar ajuste</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .field {
      width: 100%;
      margin-bottom: 8px;
    }
  `,
})
export class AdjustStockDialogComponent {
  private readonly api = inject(InventoryService);
  private readonly dialogRef =
    inject<MatDialogRef<AdjustStockDialogComponent, boolean>>(MatDialogRef);
  private readonly notifier = inject(NotificationService);
  protected readonly row = inject<StockRow>(MAT_DIALOG_DATA);

  protected readonly form = inject(FormBuilder).group({
    delta: [
      null as number | null,
      [
        Validators.required,
        Validators.min(-1_000_000),
        Validators.max(1_000_000),
        integerOnly,
        notZero,
      ],
    ],
    note: ['', Validators.maxLength(200)],
  });
  protected readonly submitting = signal(false);
  protected readonly problem = signal<ApiProblem | null>(null);
  protected readonly message = controlMessage;

  private readonly delta = toSignal(this.form.controls.delta.valueChanges.pipe(startWith(null)), {
    initialValue: null,
  });
  protected readonly resulting = computed(
    () => this.row.quantityOnHand + Number(this.delta() ?? 0),
  );

  constructor() {
    // The server rejects adjustments that would go negative; flag it before sending.
    this.form.controls.delta.addValidators((control) =>
      this.row.quantityOnHand + Number(control.value ?? 0) < 0
        ? { min: { min: -this.row.quantityOnHand } }
        : null,
    );
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.problem.set(null);
    this.submitting.set(true);
    const { delta, note } = this.form.getRawValue();
    this.api
      .adjustStock(
        this.row.productId,
        { delta: Number(delta), note: note?.trim() || undefined },
        { context: localErrors() },
      )
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (stock) => {
          this.notifier.success(`Stock actualizado: ${stock.quantityOnHand} unidades.`);
          this.dialogRef.close(true);
        },
        error: (error: unknown) => {
          const problem = toApiProblem(error);
          applyServerErrors(this.form, problem.fieldErrors);
          this.problem.set(problem);
        },
      });
  }
}
