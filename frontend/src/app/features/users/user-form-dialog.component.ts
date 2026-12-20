import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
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
import { MatOption, MatSelect } from '@angular/material/select';
import { finalize } from 'rxjs';
import { UsersService } from '../../api/generated/endpoints';
import type { UserResponse, UserResponseRole } from '../../api/generated/models';
import { localErrors } from '../../core/auth/http-context';
import { NotificationService } from '../../core/notifications/notification.service';
import { FormErrorComponent } from '../../shared/ui/form-error.component';
import { applyServerErrors, controlMessage } from '../../shared/util/form-errors';
import { type ApiProblem, toApiProblem } from '../../shared/util/problem-details';

@Component({
  selector: 'app-user-form-dialog',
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
    MatSelect,
    MatOption,
    MatButton,
    FormErrorComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './user-form-dialog.component.html',
})
export class UserFormDialogComponent {
  private readonly api = inject(UsersService);
  private readonly dialogRef =
    inject<MatDialogRef<UserFormDialogComponent, UserResponse>>(MatDialogRef);
  private readonly notifier = inject(NotificationService);
  private readonly data = inject<{ user?: UserResponse }>(MAT_DIALOG_DATA);

  private readonly editingId = this.data.user?.id;
  protected readonly isEdit = this.editingId !== undefined;

  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: [
      { value: this.data.user?.email ?? '', disabled: this.isEdit },
      [Validators.required, Validators.email, Validators.maxLength(254)],
    ],
    password: [
      { value: '', disabled: this.isEdit },
      [Validators.required, Validators.minLength(8), Validators.maxLength(72)],
    ],
    fullName: [this.data.user?.fullName ?? '', [Validators.required, Validators.maxLength(120)]],
    role: [(this.data.user?.role ?? 'CUSTOMER') as UserResponseRole, Validators.required],
  });
  protected readonly submitting = signal(false);
  protected readonly problem = signal<ApiProblem | null>(null);
  protected readonly message = controlMessage;

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.problem.set(null);
    this.submitting.set(true);
    const raw = this.form.getRawValue();
    const options = { context: localErrors() };
    const call =
      this.editingId === undefined
        ? this.api.createUser(
            {
              email: raw.email.trim(),
              password: raw.password,
              fullName: raw.fullName.trim(),
              role: raw.role,
            },
            options,
          )
        : this.api.updateUser(
            this.editingId,
            { fullName: raw.fullName.trim(), role: raw.role },
            options,
          );
    call.pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: (saved) => {
        this.notifier.success(this.isEdit ? 'Usuario actualizado.' : 'Usuario creado.');
        this.dialogRef.close(saved);
      },
      error: (error: unknown) => {
        const problem = toApiProblem(error);
        applyServerErrors(this.form, problem.fieldErrors);
        if (problem.code === 'email_taken') {
          this.form.controls.email.setErrors({ server: 'Ya existe una cuenta con ese correo.' });
          this.form.controls.email.markAsTouched();
        }
        this.problem.set(problem);
      },
    });
  }
}
