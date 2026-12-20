import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormField, MatLabel, MatSuffix } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatPaginator } from '@angular/material/paginator';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatSortModule } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { MatTooltip } from '@angular/material/tooltip';
import { debounceTime } from 'rxjs';
import { UsersService } from '../../api/generated/endpoints';
import type { UserResponse } from '../../api/generated/models';
import { AuthService } from '../../core/auth/auth.service';
import { PAGE_SIZE_OPTIONS, SEARCH_DEBOUNCE_MS } from '../../core/config/app.constants';
import { NotificationService } from '../../core/notifications/notification.service';
import { ConfirmService } from '../../shared/ui/confirm.service';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { StatusChipComponent } from '../../shared/ui/status-chip.component';
import { createPagedQuery } from '../../shared/util/paged-query';
import { errorText } from '../../shared/util/problem-details';
import { UserFormDialogComponent } from './user-form-dialog.component';
import { EMPTY_USER_FILTERS, type UserFilters, toSearchUsersParams } from './user-query';

@Component({
  selector: 'app-users',
  imports: [
    ReactiveFormsModule,
    MatTableModule,
    MatSortModule,
    MatPaginator,
    MatFormField,
    MatLabel,
    MatSuffix,
    MatInput,
    MatSelect,
    MatOption,
    MatButton,
    MatIconButton,
    MatIcon,
    MatTooltip,
    PageHeaderComponent,
    DataStateComponent,
    StatusChipComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './users.component.html',
})
export class UsersComponent {
  private readonly api = inject(UsersService);
  private readonly dialog = inject(MatDialog);
  private readonly confirm = inject(ConfirmService);
  private readonly notifier = inject(NotificationService);
  private readonly auth = inject(AuthService);

  protected readonly query = createPagedQuery<UserFilters>(EMPTY_USER_FILTERS);
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;
  protected readonly form = inject(FormBuilder).group({
    q: [''],
    role: [null as UserFilters['role']],
    status: [null as UserFilters['status']],
  });

  protected readonly users = rxResource({
    params: () => this.query.params(),
    stream: ({ params }) => {
      const { page, size, sort, ...filters } = params;
      return this.api.searchUsers(toSearchUsersParams(filters, { page, size, sort }));
    },
  });
  protected readonly rows = computed(() =>
    this.users.hasValue() ? this.users.value().content : [],
  );
  protected readonly total = computed(() =>
    this.users.hasValue() ? this.users.value().totalElements : 0,
  );
  protected readonly error = computed(() => errorText(this.users.error()));
  protected readonly columns = ['email', 'fullName', 'role', 'status', 'actions'];
  private readonly myId = computed(() => Number(this.auth.claims()?.sub));

  constructor() {
    this.form.valueChanges
      .pipe(debounceTime(SEARCH_DEBOUNCE_MS), takeUntilDestroyed())
      .subscribe(() => {
        const { q, role, status } = this.form.getRawValue();
        this.query.setFilters({ q: q ?? '', role, status });
      });
  }

  protected isMe(user: UserResponse): boolean {
    return user.id === this.myId();
  }

  protected openForm(user?: UserResponse): void {
    this.dialog
      .open<UserFormDialogComponent, { user?: UserResponse }, UserResponse>(
        UserFormDialogComponent,
        {
          data: { user },
          width: '520px',
          maxWidth: '95vw',
        },
      )
      .afterClosed()
      .subscribe((saved) => saved && this.users.reload());
  }

  protected toggleStatus(user: UserResponse): void {
    const disable = user.status === 'ACTIVE';
    this.confirm
      .ask({
        title: disable ? 'Deshabilitar usuario' : 'Habilitar usuario',
        message: disable
          ? `${user.email} ya no podrá iniciar sesión. Las sesiones abiertas siguen vigentes hasta que expiren.`
          : `${user.email} podrá iniciar sesión de nuevo.`,
        confirmLabel: disable ? 'Deshabilitar' : 'Habilitar',
        destructive: disable,
      })
      .subscribe((confirmed) => {
        if (confirmed) {
          // A rejected request (e.g. disabling yourself) is explained by the error interceptor's snackbar.
          this.api
            .setUserStatus(user.id, { status: disable ? 'DISABLED' : 'ACTIVE' })
            .subscribe(() => {
              this.notifier.success(disable ? 'Usuario deshabilitado.' : 'Usuario habilitado.');
              this.users.reload();
            });
        }
      });
  }
}
