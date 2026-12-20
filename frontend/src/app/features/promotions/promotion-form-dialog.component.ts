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
import { MatError, MatFormField, MatHint, MatLabel, MatSuffix } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressSpinner } from '@angular/material/progress-spinner';
import { finalize } from 'rxjs';
import { PromotionsService } from '../../api/generated/endpoints';
import type { PromotionRequest, PromotionResponse } from '../../api/generated/models';
import { localErrors } from '../../core/auth/http-context';
import { NotificationService } from '../../core/notifications/notification.service';
import { FormErrorComponent } from '../../shared/ui/form-error.component';
import { isoToLocalDateTime, localDateTimeToIso } from '../../shared/util/dates';
import { applyServerErrors, controlMessage } from '../../shared/util/form-errors';
import { type ApiProblem, toApiProblem } from '../../shared/util/problem-details';
import { endAfterStart, integerOnly } from '../../shared/util/validators';

export interface PromotionFormData {
  /** Present when editing; its `version` travels with the update (optimistic locking). */
  readonly promotion?: PromotionResponse;
}

const percent = [Validators.required, Validators.min(0), Validators.max(100)];

@Component({
  selector: 'app-promotion-form-dialog',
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
    MatSuffix,
    MatInput,
    MatCheckbox,
    MatButton,
    MatProgressSpinner,
    FormErrorComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './promotion-form-dialog.component.html',
})
export class PromotionFormDialogComponent {
  private readonly api = inject(PromotionsService);
  private readonly dialogRef =
    inject<MatDialogRef<PromotionFormDialogComponent, PromotionResponse>>(MatDialogRef);
  private readonly notifier = inject(NotificationService);
  private readonly data = inject<PromotionFormData>(MAT_DIALOG_DATA);

  private version: number | undefined = this.data.promotion?.version;
  private readonly editingId = this.data.promotion?.id;
  protected readonly isEdit = this.editingId !== undefined;

  protected readonly form = inject(FormBuilder).nonNullable.group(
    {
      name: ['', [Validators.required, Validators.maxLength(120)]],
      startsAt: ['', Validators.required],
      endsAt: ['', Validators.required],
      basePct: [10, percent],
      randomPct: [50, percent],
      frequentBonusPct: [5, percent],
      frequentMinOrders: [3, [Validators.required, Validators.min(1), integerOnly]],
      frequentWindowDays: [90, [Validators.required, Validators.min(1), integerOnly]],
      active: [true],
    },
    { validators: endAfterStart('startsAt', 'endsAt') },
  );
  protected readonly submitting = signal(false);
  protected readonly reloading = signal(false);
  protected readonly problem = signal<ApiProblem | null>(null);
  protected readonly message = controlMessage;

  constructor() {
    if (this.data.promotion) {
      this.patch(this.data.promotion);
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
    const request: PromotionRequest = {
      ...raw,
      startsAt: localDateTimeToIso(raw.startsAt),
      endsAt: localDateTimeToIso(raw.endsAt),
      version: this.version,
    };
    const call =
      this.editingId === undefined
        ? this.api.createPromotion(request, { context: localErrors() })
        : this.api.updatePromotion(this.editingId, request, { context: localErrors() });
    call.pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: (saved) => {
        this.notifier.success(this.isEdit ? 'Promoción actualizada.' : 'Promoción creada.');
        this.dialogRef.close(saved);
      },
      error: (error: unknown) => {
        const problem = toApiProblem(error);
        applyServerErrors(this.form, problem.fieldErrors);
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
      .getPromotion(this.editingId)
      .pipe(finalize(() => this.reloading.set(false)))
      .subscribe((current) => {
        this.patch(current);
        this.problem.set(null);
        this.notifier.info('Se cargó la versión más reciente de la promoción.');
      });
  }

  private patch(promotion: PromotionResponse): void {
    this.version = promotion.version;
    this.form.patchValue({
      ...promotion,
      startsAt: isoToLocalDateTime(promotion.startsAt),
      endsAt: isoToLocalDateTime(promotion.endsAt),
    });
  }
}
