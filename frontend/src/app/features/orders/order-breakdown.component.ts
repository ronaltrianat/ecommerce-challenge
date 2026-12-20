import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { formatMoney, formatPercent } from '../../shared/util/format';
import { discountLabel } from './discount-labels';

export interface BreakdownDiscount {
  readonly ruleCode: string;
  readonly percent: number;
  readonly amount: number;
}

/** Subtotal, every applied discount, and the total of an order or a quote. */
@Component({
  selector: 'app-order-breakdown',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dl class="breakdown" aria-label="Resumen del pedido">
      <div class="row">
        <dt>Subtotal</dt>
        <dd>{{ money(subtotal()) }}</dd>
      </div>
      @for (discount of discounts(); track discount.ruleCode) {
        <div class="row discount">
          <dt>{{ label(discount.ruleCode) }} ({{ percent(discount.percent) }})</dt>
          <dd>− {{ money(discount.amount) }}</dd>
        </div>
      } @empty {
        <div class="row discount">
          <dt>Descuentos</dt>
          <dd>Ninguno</dd>
        </div>
      }
      <div class="row total">
        <dt>Total</dt>
        <dd>{{ money(total()) }}</dd>
      </div>
    </dl>
  `,
  styles: `
    .breakdown {
      margin: 0;
      display: flex;
      flex-direction: column;
      gap: 6px;
      min-width: 260px;
    }
    .row {
      display: flex;
      justify-content: space-between;
      gap: 24px;
    }
    dt,
    dd {
      margin: 0;
    }
    dd {
      font-variant-numeric: tabular-nums;
    }
    .discount {
      color: #1b5e20;
    }
    .total {
      border-top: 1px solid var(--mat-sys-outline-variant);
      padding-top: 8px;
      font: var(--mat-sys-title-medium);
    }
  `,
})
export class OrderBreakdownComponent {
  readonly subtotal = input.required<number>();
  readonly discounts = input.required<readonly BreakdownDiscount[]>();
  readonly total = input.required<number>();

  protected readonly money = formatMoney;
  protected readonly percent = formatPercent;
  protected readonly label = discountLabel;
}
