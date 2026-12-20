import type { ApiProblem } from '../../shared/util/problem-details';
import { stockShortageMessage } from './stock-shortage';

const lines = [{ productId: 4, name: 'Cafetera de goteo' }];
const problem = (code: string, detail: string): ApiProblem => ({
  status: 409,
  code,
  detail,
  fieldErrors: [],
});

describe('stockShortageMessage', () => {
  it('names the product that is short', () => {
    expect(
      stockShortageMessage(problem('insufficient_stock', 'Not enough stock for product 4.'), lines),
    ).toBe(
      'No hay stock suficiente de "Cafetera de goteo". Reduce la cantidad o quita el producto.',
    );
  });

  it('falls back to the generic message when the product is unknown or the error is another one', () => {
    expect(
      stockShortageMessage(problem('insufficient_stock', 'Not enough stock for product 9.'), lines),
    ).toBeNull();
    expect(stockShortageMessage(problem('sku_taken', 'product 4'), lines)).toBeNull();
    expect(stockShortageMessage(null, lines)).toBeNull();
  });
});
