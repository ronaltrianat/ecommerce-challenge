import { TestBed } from '@angular/core/testing';
import { BarListComponent, barWidth } from './bar-list.component';

describe('barWidth', () => {
  it('scales to the largest value', () => {
    expect(barWidth(5, 10)).toBe(50);
    expect(barWidth(10, 10)).toBe(100);
  });

  it('is zero for empty data', () => {
    expect(barWidth(0, 0)).toBe(0);
    expect(barWidth(-3, 10)).toBe(0);
  });
});

describe('BarListComponent', () => {
  it('renders one proportional bar per item', async () => {
    const fixture = TestBed.createComponent(BarListComponent);
    fixture.componentRef.setInput('items', [
      { label: 'Lámpara', detail: 'LAMP-1', value: 10, display: '10 u.' },
      { label: 'Silla', detail: 'CHAIR-1', value: 5, display: '5 u.' },
    ]);
    await fixture.whenStable();
    const fills = Array.from<HTMLElement>(fixture.nativeElement.querySelectorAll('.fill'));
    expect(fills.map((f) => f.style.width)).toEqual(['100%', '50%']);
    expect(fixture.nativeElement.textContent).toContain('Lámpara');
  });
});
