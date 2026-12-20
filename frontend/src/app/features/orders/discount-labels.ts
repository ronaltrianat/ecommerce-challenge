const LABELS: Readonly<Record<string, string>> = {
  RANGE_BASE: 'Promoción vigente',
  RANDOM_ORDER: 'Pedido aleatorio',
  FREQUENT_CUSTOMER: 'Cliente frecuente',
};

/** Spanish name of a discount rule code returned by the API (unknown codes are shown as they come). */
export function discountLabel(ruleCode: string): string {
  return LABELS[ruleCode] ?? ruleCode;
}
