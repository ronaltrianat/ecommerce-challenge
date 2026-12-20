import type { PromotionTerms } from '../../api/generated/models';
import { formatDateTime, formatPercent } from '../../shared/util/format';

/** One-line description of the promotion terms shown in the shop and order screens. */
export function describePromotion(terms: PromotionTerms | null | undefined): string {
  if (!terms) {
    return 'Sin promoción vigente';
  }
  const bonus =
    terms.frequentBonusPct > 0
      ? `, +${formatPercent(terms.frequentBonusPct)} clientes frecuentes`
      : '';
  return (
    `Promoción vigente: ${formatPercent(terms.basePct)} ` +
    `(${formatPercent(terms.randomPct)} en pedido aleatorio${bonus}) hasta ${formatDateTime(terms.endsAt)}`
  );
}
