import { TestBed } from '@angular/core/testing';
import { discountLabel } from './discount-labels';
import { OrderBreakdownComponent } from './order-breakdown.component';

describe('discountLabel', () => {
  it('names the known rule codes and passes unknown ones through', () => {
    expect(discountLabel('RANGE_BASE')).toBe('Promoción vigente');
    expect(discountLabel('RANDOM_ORDER')).toBe('Pedido aleatorio');
    expect(discountLabel('FREQUENT_CUSTOMER')).toBe('Cliente frecuente');
    expect(discountLabel('NEW_RULE')).toBe('NEW_RULE');
  });
});

describe('OrderBreakdownComponent', () => {
  /** Rows as "label | value" strings. */
  function render(discounts: { ruleCode: string; percent: number; amount: number }[]): string[] {
    const fixture = TestBed.createComponent(OrderBreakdownComponent);
    fixture.componentRef.setInput('subtotal', 200);
    fixture.componentRef.setInput('discounts', discounts);
    fixture.componentRef.setInput('total', 110);
    fixture.detectChanges();
    return Array.from<HTMLElement>(fixture.nativeElement.querySelectorAll('.row')).map((row) =>
      Array.from(row.querySelectorAll('dt, dd'))
        .map((cell) => cell.textContent?.trim())
        .join(' | '),
    );
  }

  it('shows subtotal, each discount with percent and amount, and the total', () => {
    expect(
      render([
        { ruleCode: 'RANDOM_ORDER', percent: 50, amount: 100 },
        { ruleCode: 'FREQUENT_CUSTOMER', percent: 5, amount: 10 },
      ]),
    ).toEqual([
      'Subtotal | $ 200,00',
      'Pedido aleatorio (50%) | − $ 100,00',
      'Cliente frecuente (5%) | − $ 10,00',
      'Total | $ 110,00',
    ]);
  });

  it('says there are no discounts', () => {
    expect(render([])).toContain('Descuentos | Ninguno');
  });
});
