import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatProgressBar } from '@angular/material/progress-bar';
import { EmptyStateComponent } from './empty-state.component';

/**
 * Wraps a data view with its loading, error and empty states. The projected content is shown only when
 * there is data to show; while data is (re)loading a progress bar is displayed above it.
 */
@Component({
  selector: 'app-data-state',
  imports: [MatProgressBar, MatButton, EmptyStateComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="progress">
      @if (loading()) {
        <mat-progress-bar mode="indeterminate" aria-label="Cargando" />
      }
    </div>
    @if (error()) {
      <app-empty-state
        icon="error_outline"
        tone="error"
        title="No se pudo cargar la información"
        [message]="error()"
      >
        <button mat-stroked-button type="button" (click)="retry.emit()">Reintentar</button>
      </app-empty-state>
    } @else if (empty()) {
      @if (!loading()) {
        <app-empty-state [icon]="emptyIcon()" [title]="emptyTitle()" [message]="emptyMessage()">
          <ng-content select="[empty-action]" />
        </app-empty-state>
      }
    } @else {
      <ng-content />
    }
  `,
  styles: `
    .progress {
      height: 4px;
    }
  `,
})
export class DataStateComponent {
  readonly loading = input(false);
  /** User-facing error text, or null/undefined when there is no error. */
  readonly error = input<string | null | undefined>(null);
  /** True when there is nothing to show (also while the very first load is in flight). */
  readonly empty = input(false);
  readonly emptyTitle = input('Sin resultados');
  readonly emptyMessage = input<string>();
  readonly emptyIcon = input('inbox');
  readonly retry = output<void>();
}
