import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton, MatIconButton } from '@angular/material/button';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatIcon } from '@angular/material/icon';
import { MatInput } from '@angular/material/input';
import { MatPaginator } from '@angular/material/paginator';
import { MatOption, MatSelect } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { debounceTime } from 'rxjs';
import { AuditService } from '../../api/generated/endpoints';
import type { AuditEntry } from '../../api/generated/models';
import { PAGE_SIZE_OPTIONS, SEARCH_DEBOUNCE_MS } from '../../core/config/app.constants';
import { DataStateComponent } from '../../shared/ui/data-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { formatDateTime } from '../../shared/util/format';
import { createPagedQuery } from '../../shared/util/paged-query';
import { errorText } from '../../shared/util/problem-details';
import { AuditDetailsComponent } from './audit-details.component';
import { AUDIT_ACTIONS, AUDIT_ENTITY_TYPES, auditActionLabel } from './audit-labels';
import { type AuditFilters, EMPTY_AUDIT_FILTERS, toAuditParams } from './audit-query';

@Component({
  selector: 'app-audit',
  imports: [
    ReactiveFormsModule,
    MatTableModule,
    MatPaginator,
    MatFormField,
    MatLabel,
    MatInput,
    MatSelect,
    MatOption,
    MatButton,
    MatIconButton,
    MatIcon,
    PageHeaderComponent,
    DataStateComponent,
    AuditDetailsComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './audit.component.html',
  styleUrl: './audit.component.scss',
})
export class AuditComponent {
  private readonly api = inject(AuditService);

  protected readonly query = createPagedQuery<AuditFilters>(EMPTY_AUDIT_FILTERS, 20);
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;
  protected readonly actions = AUDIT_ACTIONS;
  protected readonly entityTypes = AUDIT_ENTITY_TYPES;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    action: [''],
    entityType: [''],
    entityId: [''],
    actorId: [null as number | null, Validators.min(1)],
    from: [''],
    to: [''],
  });

  protected readonly entries = rxResource({
    params: () => this.query.params(),
    stream: ({ params }) => {
      const { page, size, ...filters } = params;
      return this.api.searchAuditLogs(toAuditParams(filters, { page, size }));
    },
  });
  protected readonly rows = computed(() =>
    this.entries.hasValue() ? this.entries.value().content : [],
  );
  protected readonly total = computed(() =>
    this.entries.hasValue() ? this.entries.value().totalElements : 0,
  );
  protected readonly error = computed(() => errorText(this.entries.error()));
  protected readonly columns = [
    'expand',
    'occurredAt',
    'actorName',
    'action',
    'entityType',
    'entityId',
  ];
  protected readonly expandedId = signal<number | null>(null);
  protected readonly formatDateTime = formatDateTime;
  protected readonly actionLabel = auditActionLabel;

  constructor() {
    this.form.valueChanges
      .pipe(debounceTime(SEARCH_DEBOUNCE_MS), takeUntilDestroyed())
      .subscribe(() => {
        if (this.form.valid) {
          this.expandedId.set(null);
          this.query.setFilters(this.form.getRawValue());
        }
      });
  }

  protected toggle(entry: AuditEntry): void {
    this.expandedId.update((current) => (current === entry.id ? null : entry.id));
  }

  protected clearFilters(): void {
    this.form.reset();
  }
}
