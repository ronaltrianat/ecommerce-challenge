import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { buildDetailsView } from './audit-details';

/** Readable rendering of an audit entry's `details` (before/after comparison or field list). */
@Component({
  selector: 'app-audit-details',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let v = view();
    @switch (v.kind) {
      @case ('empty') {
        <p class="muted">Sin detalles adicionales.</p>
      }
      @case ('diff') {
        <table class="details" aria-label="Cambios">
          <thead>
            <tr>
              <th scope="col">Campo</th>
              <th scope="col">Antes</th>
              <th scope="col">Después</th>
            </tr>
          </thead>
          <tbody>
            @for (row of v.rows; track row.field) {
              <tr [class.changed]="row.changed">
                <th scope="row">{{ row.field }}</th>
                <td>{{ row.before }}</td>
                <td>
                  {{ row.after }}
                  @if (row.changed) {
                    <span class="chip warn">cambió</span>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
      @case ('fields') {
        <table class="details" aria-label="Detalles">
          <tbody>
            @for (row of v.rows; track row.field) {
              <tr>
                <th scope="row">{{ row.field }}</th>
                <td>{{ row.value }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    }
  `,
  styles: `
    .details {
      border-collapse: collapse;
      font: var(--mat-sys-body-small);
    }
    th,
    td {
      padding: 4px 16px 4px 0;
      text-align: left;
      vertical-align: top;
      overflow-wrap: anywhere;
    }
    th {
      font-weight: 600;
    }
    tr.changed td {
      background: #fff8e1;
    }
    p {
      margin: 0;
    }
  `,
})
export class AuditDetailsComponent {
  readonly details = input<unknown>(null);
  protected readonly view = computed(() => buildDetailsView(this.details()));
}
