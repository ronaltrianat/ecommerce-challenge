import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export interface BarItem {
  readonly label: string;
  readonly detail: string;
  readonly value: number;
  /** Text shown at the end of the bar (already formatted). */
  readonly display: string;
}

/** Share of the largest value, 0..100; zero or empty data gives 0. */
export function barWidth(value: number, max: number): number {
  return max > 0 ? Math.round((Math.max(0, value) / max) * 100) : 0;
}

/** Ranked list with proportional bars drawn with plain CSS (no chart library). */
@Component({
  selector: 'app-bar-list',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ol class="bars">
      @for (item of rows(); track item.label; let i = $index) {
        <li>
          <div class="head">
            <span class="rank">{{ i + 1 }}</span>
            <span class="label"
              >{{ item.label }} <small class="muted">{{ item.detail }}</small></span
            >
            <strong class="value">{{ item.display }}</strong>
          </div>
          <div class="track" aria-hidden="true">
            <div class="fill" [style.width.%]="item.width"></div>
          </div>
        </li>
      }
    </ol>
  `,
  styles: `
    .bars {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 12px;
    }
    .head {
      display: flex;
      gap: 8px;
      align-items: baseline;
    }
    .rank {
      width: 1.5em;
      color: var(--mat-sys-on-surface-variant);
    }
    .label {
      flex: 1 1 auto;
      overflow-wrap: anywhere;
    }
    .value {
      white-space: nowrap;
      font-variant-numeric: tabular-nums;
    }
    .track {
      height: 8px;
      margin-top: 4px;
      border-radius: 4px;
      background: var(--mat-sys-surface-container-high);
    }
    .fill {
      height: 100%;
      border-radius: 4px;
      background: var(--mat-sys-primary);
      transition: width 200ms ease;
    }
  `,
})
export class BarListComponent {
  readonly items = input.required<readonly BarItem[]>();
  protected readonly rows = computed(() => {
    const items = this.items();
    const max = Math.max(0, ...items.map((item) => item.value));
    return items.map((item) => ({ ...item, width: barWidth(item.value, max) }));
  });
}
