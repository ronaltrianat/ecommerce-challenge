import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';
import { type ApiProblem, problemMessage } from '../util/problem-details';

/** Inline alert for a failed submit; offers "Recargar" when somebody else changed the record meanwhile. */
@Component({
  selector: 'app-form-error',
  imports: [MatButton, MatIcon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (problem(); as p) {
      <div class="alert" role="alert">
        <mat-icon aria-hidden="true">error_outline</mat-icon>
        <span class="text">{{ text() }}</span>
        @if (p.code === 'concurrent_modification') {
          <button mat-stroked-button type="button" (click)="reload.emit()">Recargar</button>
        }
      </div>
    }
  `,
  styles: `
    .alert {
      display: flex;
      align-items: center;
      gap: 12px;
      padding: 8px 12px;
      margin-bottom: 12px;
      border-radius: var(--mat-sys-corner-small);
      background: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
    }
    .text {
      flex: 1 1 auto;
    }
  `,
})
export class FormErrorComponent {
  readonly problem = input<ApiProblem | null>(null);
  /** Replaces the default text for the problem (e.g. a message that names the product involved). */
  readonly message = input<string | null>(null);
  readonly reload = output<void>();
  protected readonly text = computed(() => {
    const problem = this.problem();
    return this.message() ?? (problem ? problemMessage(problem) : '');
  });
}
