import type { ApiProblem } from '../../shared/util/problem-details';

/**
 * The 409 `insufficient_stock` detail names the product by id ("Not enough stock for product 4."). When that
 * product is in the basket, say which one in the user's words; otherwise return null (generic message).
 */
export function stockShortageMessage(
  problem: ApiProblem | null,
  lines: readonly { readonly productId: number; readonly name: string }[],
): string | null {
  if (problem?.code !== 'insufficient_stock') {
    return null;
  }
  const id = /product (\d+)/i.exec(problem.detail)?.[1];
  const line = id === undefined ? undefined : lines.find((l) => l.productId === Number(id));
  return line
    ? `No hay stock suficiente de "${line.name}". Reduce la cantidad o quita el producto.`
    : null;
}
